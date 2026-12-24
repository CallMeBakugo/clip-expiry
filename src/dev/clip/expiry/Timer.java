package dev.clip.expiry;

import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

final class Timer {
    static final String TICK = "dev.clip.expiry.TICK";
    static final long MINUTE = 60_000L;
    final SharedPreferences prefs;
    private final Context context;
    private final AlarmManager alarms;

    Timer(Context context) {
        this.context = context;
        prefs = context.getSharedPreferences("timer", Context.MODE_PRIVATE);
        alarms = context.getSystemService(AlarmManager.class);
    }

    int minutes() { return prefs.getInt("minutes", 30); }
    boolean enabled() { return prefs.getBoolean("enabled", false); }
    long due() { return prefs.getLong("due", 0); }
    boolean permitted() {
        return Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms();
    }

    private int bootCount() {
        try {
            return Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        } catch (SecurityException unavailable) {
            return -1;
        }
    }

    private PendingIntent tick() {
        Intent intent = new Intent(context, TimerReceiver.class).setAction(TICK);
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    void configure(boolean enabled, int minutes) {
        long due = enabled ? SystemClock.elapsedRealtime() + minutes * MINUTE : 0;
        prefs.edit().putBoolean("enabled", enabled).putInt("minutes", minutes)
            .putLong("due", due).putInt("boot", enabled ? bootCount() : -1).apply();
        if (enabled) schedule(due);
        else alarms.cancel(tick());
    }

    private void schedule(long at) {
        if (permitted()) {
            try {
                // Non-wakeup alarms let a sleeping phone stay asleep.
                alarms.setExact(AlarmManager.ELAPSED_REALTIME, at, tick());
            } catch (SecurityException revokedDuringScheduling) {
                // The system sends a permission-state broadcast when access is granted again.
            }
        }
    }

    void reconcile(boolean bootBroadcast) {
        if (!enabled()) return;
        long now = SystemClock.elapsedRealtime();
        long deadline = due();
        // Android 15+ also sends BOOT_COMPLETED after a force-stop on the same boot.
        int boot = bootCount();
        int savedBoot = prefs.getInt("boot", -1);
        boolean restarted = boot >= 0 && savedBoot >= 0 ? boot != savedBoot : bootBroadcast;
        // Bound legacy deadlines even when we missed the boot broadcast.
        if (restarted || deadline == 0 || deadline > now + minutes() * MINUTE) {
            configure(true, minutes());
            return;
        }
        if (savedBoot < 0 && boot >= 0) prefs.edit().putInt("boot", boot).apply();
        if (!permitted()) return;
        if (deadline > now) {
            schedule(deadline);
        } else {
            KeyguardManager lock = context.getSystemService(KeyguardManager.class);
            PowerManager power = context.getSystemService(PowerManager.class);
            if (power.isInteractive() && !lock.isKeyguardLocked() && !lock.isDeviceLocked()
                    && clear()) {
                configure(true, minutes());
            } else {
                // Keep the original deadline so a missed clear stays overdue.
                schedule(now + MINUTE);
            }
        }
    }

    boolean clear() {
        try {
            context.getSystemService(ClipboardManager.class).clearPrimaryClip();
        } catch (SecurityException denied) {
            return false;
        }
        prefs.edit().putLong("last", System.currentTimeMillis()).apply();
        return true;
    }
}
