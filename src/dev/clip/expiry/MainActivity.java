package dev.clip.expiry;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public final class MainActivity extends Activity {
    private enum ThemeChoice {
        HACKERMAN("hackerman", "Hackerman", R.style.AppTheme),
        GREEN("green", "Green", R.style.GreenTheme),
        CATPPUCCIN("catppuccin", "Catppuccin", R.style.CatppuccinTheme);

        final String key, label;
        final int style;

        ThemeChoice(String key, String label, int style) {
            this.key = key;
            this.label = label;
            this.style = style;
        }

        static ThemeChoice load(SharedPreferences prefs) {
            String key = prefs.getString("theme", null);
            for (ThemeChoice choice : values()) {
                if (choice.key.equals(key)) return choice;
            }
            return HACKERMAN;
        }
    }

    private Timer timer;
    private int ink, muted, surface, accent, onAccent;
    private LinearLayout body, card;
    private TextView last, next;
    private Button access;
    private Switch toggle;
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (prefs, key) -> refresh();

    @Override public void onCreate(Bundle state) {
        timer = new Timer(this);
        ThemeChoice theme = ThemeChoice.load(timer.prefs);
        setTheme(theme.style);
        super.onCreate(state);
        render(theme);
    }

    private void render(ThemeChoice theme) {
        TypedArray palette = obtainStyledAttributes(R.styleable.Palette);
        ink = palette.getColor(R.styleable.Palette_ink, 0);
        muted = palette.getColor(R.styleable.Palette_muted, 0);
        int page = palette.getColor(R.styleable.Palette_android_windowBackground, 0);
        surface = palette.getColor(R.styleable.Palette_surface, 0);
        accent = palette.getColor(R.styleable.Palette_buttonAccent, 0);
        onAccent = palette.getColor(R.styleable.Palette_onAccent, 0);
        boolean light = palette.getBoolean(R.styleable.Palette_android_windowLightStatusBar, false);
        palette.recycle();

        // Update the existing window too when switching to or from daytime Green.
        getWindow().setBackgroundDrawable(new ColorDrawable(page));
        View decor = getWindow().getDecorView();
        int bars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        decor.setSystemUiVisibility((decor.getSystemUiVisibility() & ~bars) | (light ? bars : 0));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(page);
        scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        // Lay out consistently under the system bars on older Android releases too.
        scroll.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(30), dp(22), dp(24));
        scroll.addView(body);
        setContentView(scroll);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(header);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.icon);
        header.addView(logo, dp(52), dp(52));
        header.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1));
        Button selector = new Button(this, null, android.R.attr.borderlessButtonStyle);
        selector.setAllCaps(false);
        selector.setText("Theme: " + theme.label);
        selector.setTextColor(accent);
        selector.setOnClickListener(view -> showThemes(view, theme));
        header.addView(selector);
        TextView title = label(body, "Clip Expiry", 34, ink, 14);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        section();
        heading("System clipboard");
        last = label(card, "", 15, muted, 6);
        Button clear = button(card, "Clear clipboard now");
        clear.setOnClickListener(view -> {
            boolean ok = timer.clear();
            refresh();
            Toast.makeText(this, ok ? "Clipboard cleared" : "Android denied clipboard access",
                    Toast.LENGTH_SHORT).show();
        });

        section();
        toggle = new Switch(this);
        toggle.setText("Automatic clearing");
        toggle.setTextColor(ink);
        toggle.setTextSize(20);
        toggle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        toggle.setMinHeight(dp(48));
        toggle.setChecked(timer.enabled());
        card.addView(toggle);
        label(card, "Clear every", 15, muted, 12);
        RadioGroup options = new RadioGroup(this);
        options.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(options);
        for (int minutes : new int[] {30, 60, 120}) {
            RadioButton choice = new RadioButton(this);
            choice.setId(View.generateViewId());
            choice.setTag(minutes);
            choice.setText(minutes + " min");
            choice.setTextSize(14);
            choice.setMinHeight(dp(48));
            options.addView(choice, new RadioGroup.LayoutParams(0, -2, 1));
            if (minutes == timer.minutes()) options.check(choice.getId());
        }
        options.setOnCheckedChangeListener((group, id) -> {
            RadioButton chosen = group.findViewById(id);
            timer.configure(timer.enabled(), (Integer) chosen.getTag());
        });
        next = label(card, "", 15, ink, 12);
        access = button(card, "Allow precise timing");
        access.setOnClickListener(v -> requestTiming());
        label(card, "Clears while your phone is awake and unlocked. An overdue clear runs after you unlock.", 14, muted, 12);
        toggle.setOnCheckedChangeListener((view, enabled) -> {
            timer.configure(enabled, timer.minutes());
            refresh();
            if (enabled && !timer.permitted()) requestTiming();
        });
        refresh();
    }

    private void showThemes(View anchor, ThemeChoice current) {
        PopupMenu menu = new PopupMenu(this, anchor);
        for (ThemeChoice choice : ThemeChoice.values()) {
            menu.getMenu().add(choice.label).setOnMenuItemClickListener(item -> {
                if (choice != current) {
                    timer.prefs.edit().putString("theme", choice.key).apply();
                    setTheme(choice.style);
                    render(choice);
                }
                return true;
            });
        }
        menu.show();
    }

    private void requestTiming() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + getPackageName())));
        } catch (ActivityNotFoundException missing) {
            Toast.makeText(this, "Open Alarms & reminders in Android settings.", Toast.LENGTH_LONG).show();
        }
    }

    private void refresh() {
        long stamp = timer.prefs.getLong("last", 0);
        last.setText(stamp == 0 ? "No clears yet" : "Last cleared " + dateTime(stamp));
        boolean needsAccess = timer.enabled() && !timer.permitted();
        access.setVisibility(needsAccess ? View.VISIBLE : View.GONE);
        String status = "Timer off";
        if (needsAccess) status = "Timer paused. Allow alarms & reminders to start clearing.";
        else if (timer.enabled()) {
            long delay = timer.due() - SystemClock.elapsedRealtime();
            status = delay <= 0 ? "Clear due when unlocked" : "Next clear " + dateTime(System.currentTimeMillis() + delay);
        }
        next.setText(status);
    }

    private String dateTime(long stamp) {
        return DateUtils.formatDateTime(this, stamp, DateUtils.FORMAT_SHOW_TIME
                | (DateUtils.isToday(stamp) ? 0 : DateUtils.FORMAT_SHOW_DATE));
    }

    @Override protected void onResume() {
        super.onResume();
        timer.prefs.registerOnSharedPreferenceChangeListener(changes);
        timer.reconcile(false);
        refresh();
    }
    @Override protected void onPause() {
        timer.prefs.unregisterOnSharedPreferenceChangeListener(changes);
        super.onPause();
    }

    private void section() {
        card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(18));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(surface);
        shape.setCornerRadius(dp(20));
        card.setBackground(shape);
        add(body, card, 18);
    }
    private void heading(String title) {
        label(card, title, 20, ink, 0).setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }
    private TextView label(LinearLayout parent, String value, int sp, int color, int margin) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(sp);
        text.setTextColor(color);
        add(parent, text, margin);
        return text;
    }
    private Button button(LinearLayout parent, String value) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(value);
        b.setTextColor(onAccent);
        b.setTextSize(16);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(50));
        b.setBackgroundTintList(ColorStateList.valueOf(accent));
        add(parent, b, 12);
        return b;
    }
    private void add(LinearLayout parent, View view, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(margin);
        parent.addView(view, lp);
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
