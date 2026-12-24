package com.sentxl.testsolver;

import android.animation.LayoutTransition;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Главный экран. Три вкладки: Главная, Настройки, Гайд.
 * Стиль: чёрный фон с синим свечением, крупный жирный шрифт, подписи в [ скобках ], стеклянные карточки.
 */
public class MainActivity extends Activity {

    private static final int BG = 0xFF050507;
    private static final int BLUE = 0xFF2340FF;
    private static final int BLUE_LIGHT = 0xFF6F8BFF;
    private static final int TEXT = 0xFFF5F5F7;
    private static final int MUTED = 0xFF8C8C96;
    private static final int GREEN = 0xFF34D399;
    private static final int RED = 0xFFF87171;
    private static final String REPO = "https://github.com/Darkhash47/TestSolver";

    private Typeface display, medium, mono;
    private SharedPreferences prefs;

    private Visuals.GlowView glow;
    private Visuals.CubeView cube;
    private FrameLayout content;
    private final ScrollView[] pages = new ScrollView[3];
    private final TextView[] nav = new TextView[3];
    private int tab = 0;

    // главная
    private TextView statusTv, statusHint, statAvg, statCount, checkRes;
    private View statusDot;
    private ObjectAnimator pulse;
    private EditText keyEt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = Prefs.get(this);
        I18n.init(this);
        migrate();

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }

        Typeface black = Typeface.create("sans-serif-black", Typeface.NORMAL);
        display = black != null ? black : Typeface.DEFAULT_BOLD;
        medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        mono = Typeface.MONOSPACE;

        FrameLayout root = new FrameLayout(this);
        glow = new Visuals.GlowView(this);
        root.addView(glow, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(header());
        column.addView(navBar());
        content = new FrameLayout(this);
        column.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        int start = getIntent().getIntExtra("tab", 0);
        if (savedInstanceState != null) start = savedInstanceState.getInt("tab", start);
        showTab(start, false);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        glow.start();
        if (cube != null) cube.start();
        refreshStatus();
        refreshStats();
    }

    @Override
    protected void onPause() {
        super.onPause();
        glow.stop();
        if (cube != null) cube.stop();
        if (keyEt != null) prefs.edit().putString(Prefs.KEY, keyEt.getText().toString().trim()).apply();
    }

    /** Один раз переводим старую настройку модели на быструю. */
    private void migrate() {
        if (prefs.getBoolean("migrated_lite", false)) return;
        SharedPreferences.Editor ed = prefs.edit().putBoolean("migrated_lite", true);
        if ("gemini-flash-latest".equals(prefs.getString(Prefs.MODEL, ""))) ed.putString(Prefs.MODEL, Prefs.DEFAULT_MODEL);
        ed.apply();
    }

    // ================================================================ header and navigation

    private View header() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(20), dp(18), dp(20), dp(6));

        TextView logo = new TextView(this);
        logo.setText("✓");
        logo.setTextColor(Color.WHITE);
        logo.setTextSize(15);
        logo.setTypeface(display);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable lb = new GradientDrawable();
        lb.setColor(BLUE);
        lb.setCornerRadius(dp(7));
        logo.setBackground(lb);
        h.addView(logo, new LinearLayout.LayoutParams(dp(30), dp(30)));

        TextView brand = tv("TEST\nSOLVER", 10, TEXT, medium);
        brand.setLetterSpacing(0.12f);
        brand.setLineSpacing(0, 0.95f);
        brand.setPadding(dp(10), 0, 0, 0);
        h.addView(brand, new LinearLayout.LayoutParams(0, -2, 1f));

        // переключатель языка RU / EN
        h.addView(langItem("RU", "ru"));
        TextView slash = tv(" / ", 12, MUTED, medium);
        h.addView(slash);
        h.addView(langItem("EN", "en"));
        return h;
    }

    private TextView langItem(String label, String code) {
        TextView t = tv(label, 12, I18n.lang().equals(code) ? TEXT : MUTED, medium);
        t.setLetterSpacing(0.1f);
        t.setPadding(dp(4), dp(8), dp(4), dp(8));
        t.setOnClickListener(v -> setLanguage(code));
        return t;
    }

    private void setLanguage(String code) {
        if (I18n.lang().equals(code)) return;
        prefs.edit().putString(Prefs.LANG, code).apply();
        Intent i = new Intent(this, MainActivity.class).putExtra("tab", tab);
        finish();
        startActivity(i);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private View navBar() {
        LinearLayout n = new LinearLayout(this);
        n.setOrientation(LinearLayout.HORIZONTAL);
        n.setPadding(dp(20), dp(6), dp(20), dp(10));
        String[] keys = {"tab_home", "tab_settings", "tab_guide"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = tv(I18n.t(keys[i]), 12, MUTED, medium);
            t.setLetterSpacing(0.08f);
            t.setPadding(0, dp(10), dp(18), dp(10));
            t.setOnClickListener(v -> showTab(idx, true));
            nav[i] = t;
            n.addView(t);
        }
        return n;
    }

    private void showTab(int idx, boolean animate) {
        String[] keys = {"tab_home", "tab_settings", "tab_guide"};
        for (int i = 0; i < 3; i++) {
            boolean on = i == idx;
            nav[i].setText((on ? "↳ " : "") + I18n.t(keys[i]));
            nav[i].setTextColor(on ? TEXT : MUTED);
        }
        final ScrollView old = pages[tab];
        tab = idx;
        if (pages[idx] == null) {
            pages[idx] = new ScrollView(this);
            pages[idx].setVerticalScrollBarEnabled(false);
            pages[idx].setOverScrollMode(View.OVER_SCROLL_NEVER);
            pages[idx].addView(idx == 0 ? buildHome() : idx == 1 ? buildSettings() : buildGuide());
            content.addView(pages[idx], new FrameLayout.LayoutParams(-1, -1));
        }
        ScrollView page = pages[idx];
        if (old != null && old != page) {
            old.animate().alpha(0f).setDuration(140).withEndAction(() -> old.setVisibility(View.GONE)).start();
        }
        page.setVisibility(View.VISIBLE);
        page.setAlpha(1f);
        if (old != page || !animate) reveal((ViewGroup) page.getChildAt(0));
        if (idx == 0) {
            refreshStatus();
            refreshStats();
        }
    }

    /** Блоки страницы по очереди выплывают снизу. */
    private void reveal(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(dp(22));
            v.animate().alpha(1f).translationY(0f).setStartDelay(60L + i * 45L).setDuration(460)
                    .setInterpolator(new DecelerateInterpolator(2f)).start();
        }
    }

    // ================================================================ home

    private View buildHome() {
        LinearLayout p = page();

        TextView title = displayText("TEST\nSOLVER", 0.93f);
        p.addView(title);

        LinearLayout tags = new LinearLayout(this);
        tags.setPadding(0, dp(10), 0, 0);
        tags.addView(bracket(I18n.t("tag_ai")), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView t2 = bracket(I18n.t("tag_overlay"));
        t2.setGravity(Gravity.CENTER);
        tags.addView(t2, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView t3 = bracket(I18n.t("tag_open"));
        t3.setGravity(Gravity.END);
        tags.addView(t3, new LinearLayout.LayoutParams(0, -2, 1f));
        p.addView(tags);

        // подзаголовок и карточка со статистикой, как в референсе
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(34), 0, 0);
        TextView sub = tv(I18n.t("hero_sub"), 17, TEXT, medium);
        sub.setLineSpacing(0, 1.05f);
        sub.setPadding(0, 0, dp(14), 0);
        row.addView(sub, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout stat = glass();
        stat.setPadding(dp(14), dp(12), dp(14), dp(14));
        statAvg = tv("--", 34, TEXT, display);
        statAvg.setIncludeFontPadding(false);
        stat.addView(statAvg);
        TextView avgLabel = tv(I18n.t("stat_avg"), 11, TEXT, medium);
        avgLabel.setPadding(0, dp(14), 0, 0);
        stat.addView(avgLabel);
        row.addView(stat, new LinearLayout.LayoutParams(dp(150), -2));
        p.addView(row);

        // «3D-клавиша» по центру
        cube = new Visuals.CubeView(this);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(120), dp(120));
        cl.gravity = Gravity.CENTER_HORIZONTAL;
        cl.topMargin = dp(18);
        p.addView(cube, cl);
        cube.start();

        statCount = tv("", 13, MUTED, mono);
        statCount.setGravity(Gravity.CENTER);
        p.addView(statCount);

        // статус службы
        p.addView(section(I18n.t("sec_status")));
        LinearLayout s = glass();
        LinearLayout sr = new LinearLayout(this);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        statusDot = new View(this);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(GREEN);
        statusDot.setBackground(dot);
        sr.addView(statusDot, new LinearLayout.LayoutParams(dp(10), dp(10)));
        statusTv = tv("", 20, TEXT, display);
        statusTv.setPadding(dp(12), 0, 0, 0);
        sr.addView(statusTv);
        s.addView(sr);
        statusHint = tv("", 14, MUTED, null);
        statusHint.setPadding(0, dp(8), 0, 0);
        s.addView(statusHint);
        s.addView(button(I18n.t("btn_accessibility"), true,
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        LinearLayout two = new LinearLayout(this);
        two.addView(button(I18n.t("btn_show"), false, v -> toggleBubble(true)), weight(true));
        two.addView(button(I18n.t("btn_hide"), false, v -> toggleBubble(false)), weight(false));
        s.addView(two);
        p.addView(s);

        // ключ
        p.addView(section(I18n.t("sec_key")));
        LinearLayout k = glass();
        keyEt = input(prefs.getString(Prefs.KEY, ""), I18n.t("key_hint"));
        keyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyEt.addTextChangedListener(saver(Prefs.KEY));
        k.addView(keyEt);
        k.addView(button(I18n.t("btn_get_key"), false, v -> open("https://aistudio.google.com/apikey")));
        k.addView(button(I18n.t("btn_check"), true, v -> testKey()));
        checkRes = tv("", 13, MUTED, mono);
        checkRes.setPadding(0, dp(10), 0, 0);
        k.addView(checkRes);
        p.addView(k);

        // как пользоваться
        p.addView(section(I18n.t("sec_quick")));
        LinearLayout q = glass();
        String[] qs = {"quick_tap", "quick_long", "quick_fill", "quick_drag", "quick_auto"};
        for (int i = 0; i < qs.length; i++) {
            TextView line = tv("↳  " + I18n.t(qs[i]), 15, TEXT, null);
            line.setPadding(0, i == 0 ? 0 : dp(10), 0, 0);
            q.addView(line);
        }
        p.addView(q);

        p.addView(footer());
        return p;
    }

    private void refreshStatus() {
        if (statusTv == null) return;
        boolean on = isServiceOn();
        statusTv.setText(I18n.t(on ? "status_on" : "status_off"));
        statusHint.setText(I18n.t(on ? "status_on_hint" : "status_off_hint"));
        ((GradientDrawable) statusDot.getBackground()).setColor(on ? GREEN : RED);
        if (pulse == null) {
            pulse = ObjectAnimator.ofFloat(statusDot, "alpha", 1f, 0.25f);
            pulse.setDuration(900);
            pulse.setRepeatMode(ValueAnimator.REVERSE);
            pulse.setRepeatCount(ValueAnimator.INFINITE);
            pulse.start();
        }
    }

    private void refreshStats() {
        if (statAvg == null) return;
        int n = prefs.getInt(Prefs.STAT_COUNT, 0);
        long ms = prefs.getLong(Prefs.STAT_MS, 0);
        statAvg.setText(n == 0 ? "--" : String.format(java.util.Locale.US, "%.1f%s", ms / 1000.0 / n,
                I18n.en() ? "s" : "с"));
        statCount.setText(n == 0 ? "" : "[ " + I18n.t("stat_count") + ": " + n + " ]");
    }

    private void toggleBubble(boolean show) {
        if (!SolverService.setBubbleVisibleFromApp(show)) {
            Toast.makeText(this, I18n.t("toast_enable_first"), Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, I18n.t(show ? "toast_shown" : "toast_hidden"), Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isServiceOn() {
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(getPackageName() + "/");
    }

    private void testKey() {
        final String key = keyEt.getText().toString().trim();
        prefs.edit().putString(Prefs.KEY, key).apply();
        if (key.isEmpty()) {
            checkRes.setText(I18n.t("check_empty"));
            checkRes.setTextColor(RED);
            return;
        }
        final String model = prefs.getString(Prefs.MODEL, Prefs.DEFAULT_MODEL);
        final boolean quick = prefs.getBoolean(Prefs.QUICK, true);
        checkRes.setText(I18n.t("check_wait"));
        checkRes.setTextColor(MUTED);
        new Thread(() -> {
            long t0 = System.currentTimeMillis();
            String msg;
            boolean ok = false;
            try {
                String r = GeminiClient.ask(key, model, quick, "JSON only.", I18n.t("check_q"), null);
                long ms = System.currentTimeMillis() - t0;
                msg = I18n.f("check_ok", ms, GeminiClient.extractJson(r).optString("answer"));
                ok = true;
            } catch (Exception e) {
                msg = I18n.t("error") + e.getMessage();
            }
            final String m = msg;
            final boolean good = ok;
            runOnUiThread(() -> {
                checkRes.setText(m);
                checkRes.setTextColor(good ? GREEN : RED);
                checkRes.setAlpha(0f);
                checkRes.animate().alpha(1f).setDuration(300).start();
            });
        }).start();
    }

    // ================================================================ settings

    private TextView modelDesc, modeDesc, opacityVal;
    private EditText modelEt;

    private View buildSettings() {
        LinearLayout p = page();
        p.addView(displayText(I18n.t("set_title"), 0.93f));
        TextView auto = bracket(I18n.t("saved_auto"));
        auto.setPadding(0, dp(10), 0, 0);
        p.addView(auto);

        // модель
        p.addView(section(I18n.t("sec_model")));
        LinearLayout m = glass();
        String cur = prefs.getString(Prefs.MODEL, Prefs.DEFAULT_MODEL);
        modelDesc = tv("", 14, MUTED, null);
        modelEt = input(cur, Prefs.DEFAULT_MODEL);
        final TextView[] mc = new TextView[2];
        LinearLayout seg = segRow();
        mc[0] = chip(I18n.t("model_lite"));
        mc[1] = chip(I18n.t("model_flash"));
        seg.addView(mc[0], weight(true));
        seg.addView(mc[1], weight(false));
        View.OnClickListener pick = v -> {
            boolean lite = v == mc[0];
            String val = lite ? "gemini-flash-lite-latest" : "gemini-flash-latest";
            modelEt.setText(val);
            setChips(mc, lite ? 0 : 1);
            modelDesc.setText(I18n.t(lite ? "model_lite_d" : "model_flash_d"));
        };
        mc[0].setOnClickListener(pick);
        mc[1].setOnClickListener(pick);
        boolean lite = cur.contains("lite");
        setChips(mc, lite ? 0 : 1);
        modelDesc.setText(I18n.t(lite ? "model_lite_d" : "model_flash_d"));
        m.addView(seg);
        modelDesc.setPadding(0, dp(12), 0, dp(14));
        m.addView(modelDesc);
        m.addView(bracket(I18n.t("model_custom")));
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2);
        ml.topMargin = dp(8);
        m.addView(modelEt, ml);
        modelEt.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable e) {
                String v = e.toString().trim();
                prefs.edit().putString(Prefs.MODEL, v.isEmpty() ? Prefs.DEFAULT_MODEL : v).apply();
            }
        });
        p.addView(m);

        // режим чтения
        p.addView(section(I18n.t("sec_mode")));
        LinearLayout md = glass();
        final String[] modes = {"auto", "text", "shot"};
        final String[] names = {"mode_auto", "mode_text", "mode_shot"};
        final TextView[] chips = new TextView[3];
        LinearLayout seg2 = segRow();
        modeDesc = tv("", 14, MUTED, null);
        modeDesc.setPadding(0, dp(12), 0, 0);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            chips[i] = chip(I18n.t(names[i]));
            chips[i].setOnClickListener(v -> {
                prefs.edit().putString(Prefs.MODE, modes[idx]).apply();
                setChips(chips, idx);
                modeDesc.setText(I18n.t(names[idx] + "_d"));
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            if (i > 0) lp.leftMargin = dp(8);
            seg2.addView(chips[i], lp);
        }
        String mode = prefs.getString(Prefs.MODE, "auto");
        int mi = "text".equals(mode) ? 1 : "shot".equals(mode) ? 2 : 0;
        setChips(chips, mi);
        modeDesc.setText(I18n.t(names[mi] + "_d"));
        md.addView(seg2);
        md.addView(modeDesc);
        p.addView(md);

        // ответы
        p.addView(section(I18n.t("sec_answers")));
        LinearLayout a = glass();
        a.setPadding(dp(18), dp(4), dp(18), dp(4));
        a.addView(toggle("opt_quick", Prefs.QUICK, true, false));
        a.addView(toggle("opt_hl", Prefs.HIGHLIGHT, true, true));
        a.addView(toggle("opt_banner", Prefs.BANNER, true, true));
        a.addView(toggle("opt_bottom", Prefs.BOTTOM, false, true));
        a.addView(toggle("opt_auto", Prefs.AUTO_NEXT, false, true));
        p.addView(a);

        // автозаполнение
        p.addView(section(I18n.t("sec_auto")));
        LinearLayout af = glass();
        af.setPadding(dp(18), dp(4), dp(18), dp(4));
        af.addView(toggle("opt_fill", Prefs.AUTO_FILL, true, false));
        af.addView(toggle("opt_click", Prefs.AUTO_CLICK, false, true));
        af.addView(toggle("opt_drag", Prefs.AUTO_DRAG, false, true));
        TextView an = tv(I18n.t("auto_note"), 12, MUTED, null);
        an.setPadding(0, dp(2), 0, dp(14));
        af.addView(an);
        p.addView(af);

        // кнопка
        p.addView(section(I18n.t("sec_button")));
        LinearLayout b = glass();
        LinearLayout or = new LinearLayout(this);
        or.addView(tv(I18n.t("opacity"), 15, TEXT, medium), new LinearLayout.LayoutParams(0, -2, 1f));
        int op = prefs.getInt(Prefs.OPACITY, 75);
        opacityVal = tv(op + "%", 15, BLUE_LIGHT, mono);
        or.addView(opacityVal);
        b.addView(or);
        SeekBar sb = new SeekBar(this);
        sb.setMax(85);
        sb.setProgress(op - 15);
        sb.setProgressTintList(ColorStateList.valueOf(BLUE));
        sb.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(0x55FFFFFF));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                opacityVal.setText((v + 15) + "%");
                if (fromUser) prefs.edit().putInt(Prefs.OPACITY, v + 15).apply();
            }

            public void onStartTrackingTouch(SeekBar s) {
            }

            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = dp(12);
        b.addView(sb, sl);
        p.addView(b);

        // язык
        p.addView(section(I18n.t("sec_lang")));
        LinearLayout l = glass();
        LinearLayout seg3 = segRow();
        final TextView[] lc = {chip("РУССКИЙ"), chip("ENGLISH")};
        seg3.addView(lc[0], weight(true));
        seg3.addView(lc[1], weight(false));
        setChips(lc, I18n.en() ? 1 : 0);
        lc[0].setOnClickListener(v -> setLanguage("ru"));
        lc[1].setOnClickListener(v -> setLanguage("en"));
        l.addView(seg3);
        p.addView(l);

        p.addView(footer());
        return p;
    }

    private View toggle(String key, String pref, boolean def, boolean divider) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(14), 0, dp(14));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(tv(I18n.t(key), 15, TEXT, medium));
        TextView d = tv(I18n.t(key + "_d"), 13, MUTED, null);
        d.setPadding(0, dp(3), 0, 0);
        texts.addView(d);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(pref, def));
        int[][] states = {new int[]{android.R.attr.state_checked}, new int[]{}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{Color.WHITE, 0xFFB0B0B8}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{BLUE, 0x55FFFFFF}));
        sw.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean(pref, on).apply());
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());

        if (!divider) return row;
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        View line = new View(this);
        line.setBackgroundColor(0x1FFFFFFF);
        wrap.addView(line, new LinearLayout.LayoutParams(-1, 1));
        wrap.addView(row);
        return wrap;
    }

    // ================================================================ guide

    private View buildGuide() {
        LinearLayout p = page();
        p.addView(displayText(I18n.t("guide_title"), 0.93f));
        TextView intro = tv(I18n.t("guide_intro"), 16, TEXT, null);
        intro.setLineSpacing(0, 1.2f);
        intro.setPadding(0, dp(16), 0, 0);
        p.addView(intro);

        // как работает: большие цифры 01-04
        p.addView(section(I18n.t("sec_how")));
        String[][] how = {{"how1", "how1d"}, {"how2", "how2d"}, {"how3", "how3d"}, {"how4", "how4d"}};
        LinearLayout hw = glass();
        for (int i = 0; i < how.length; i++) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, i == 0 ? 0 : dp(16), 0, 0);
            TextView num = tv(String.format(java.util.Locale.US, "%02d", i + 1), 30, BLUE_LIGHT, display);
            num.setIncludeFontPadding(false);
            r.addView(num, new LinearLayout.LayoutParams(dp(64), -2));
            LinearLayout tx = new LinearLayout(this);
            tx.setOrientation(LinearLayout.VERTICAL);
            tx.addView(tv(I18n.t(how[i][0]).toUpperCase(), 15, TEXT, medium));
            tx.addView(tv(I18n.t(how[i][1]), 14, MUTED, null));
            r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
            hw.addView(r);
        }
        p.addView(hw);

        // настройка по шагам, у некоторых шагов есть кнопка
        p.addView(section(I18n.t("sec_setup")));
        String[][] steps = {{"setup1", "setup1d"}, {"setup2", "setup2d"}, {"setup3", "setup3d"},
                {"setup4", "setup4d"}, {"setup5", "setup5d"}};
        for (int i = 0; i < steps.length; i++) {
            LinearLayout st = glass();
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) lp.topMargin = dp(10);
            st.setLayoutParams(lp);
            LinearLayout head = new LinearLayout(this);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView n = tv(String.valueOf(i + 1), 13, Color.WHITE, display);
            n.setGravity(Gravity.CENTER);
            GradientDrawable nb = new GradientDrawable();
            nb.setShape(GradientDrawable.OVAL);
            nb.setColor(BLUE);
            n.setBackground(nb);
            head.addView(n, new LinearLayout.LayoutParams(dp(26), dp(26)));
            TextView tt = tv(I18n.t(steps[i][0]), 16, TEXT, medium);
            tt.setPadding(dp(12), 0, 0, 0);
            head.addView(tt, new LinearLayout.LayoutParams(0, -2, 1f));
            st.addView(head);
            TextView dd = tv(I18n.t(steps[i][1]), 14, MUTED, null);
            dd.setPadding(dp(38), dp(6), 0, 0);
            dd.setLineSpacing(0, 1.15f);
            st.addView(dd);
            View.OnClickListener act = null;
            if (i == 0) act = v -> open("https://aistudio.google.com/apikey");
            if (i == 1) act = v -> showTab(0, true);
            if (i == 2) act = v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            if (i == 3) act = v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
            if (act != null) {
                TextView go = button(I18n.t("go"), false, act);
                ((LinearLayout.LayoutParams) go.getLayoutParams()).leftMargin = dp(38);
                st.addView(go);
            }
            p.addView(st);
        }

        // управление
        p.addView(section(I18n.t("sec_controls")));
        LinearLayout c = glass();
        String[][] ctl = {{"c_tap", "c_tap_d"}, {"c_long", "c_long_d"}, {"c_drag", "c_drag_d"},
                {"c_trash", "c_trash_d"}, {"c_card", "c_card_d"}, {"c_match", "c_match_d"}};
        for (int i = 0; i < ctl.length; i++) {
            LinearLayout r = new LinearLayout(this);
            r.setPadding(0, i == 0 ? 0 : dp(12), 0, 0);
            r.addView(tv(I18n.t(ctl[i][0]), 14, TEXT, medium), new LinearLayout.LayoutParams(0, -2, 1f));
            TextView d = tv(I18n.t(ctl[i][1]), 14, MUTED, null);
            r.addView(d, new LinearLayout.LayoutParams(0, -2, 1.3f));
            c.addView(r);
        }
        p.addView(c);

        // какие задания умеет решать
        p.addView(section(I18n.t("sec_types")));
        LinearLayout ty = glass();
        for (int i = 1; i <= 10; i++) {
            LinearLayout r = new LinearLayout(this);
            r.setPadding(0, i == 1 ? 0 : dp(12), 0, 0);
            r.addView(tv("↳ " + I18n.t("ty" + i), 14, TEXT, medium), new LinearLayout.LayoutParams(0, -2, 1.1f));
            r.addView(tv(I18n.t("ty" + i + "d"), 14, MUTED, null), new LinearLayout.LayoutParams(0, -2, 1f));
            ty.addView(r);
        }
        p.addView(ty);

        // проблемы: раскрывающиеся пункты
        p.addView(section(I18n.t("sec_trouble")));
        LinearLayout tr = glass();
        tr.setPadding(dp(18), dp(4), dp(18), dp(4));
        LayoutTransition lt = new LayoutTransition();
        lt.enableTransitionType(LayoutTransition.CHANGING);
        tr.setLayoutTransition(lt);
        for (int i = 1; i <= 7; i++) tr.addView(accordion(I18n.t("t" + i), I18n.t("t" + i + "d"), i > 1));
        p.addView(tr);

        // о приложении
        p.addView(section(I18n.t("sec_about")));
        LinearLayout ab = glass();
        TextView at = tv(I18n.t("about_text"), 14, TEXT, null);
        at.setLineSpacing(0, 1.2f);
        ab.addView(at);
        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        TextView meta = tv(I18n.t("version") + " " + ver + "\n" + I18n.t("author") + ": Sen_txl (Darkhash47)",
                13, MUTED, mono);
        meta.setPadding(0, dp(12), 0, 0);
        meta.setLineSpacing(0, 1.3f);
        ab.addView(meta);
        ab.addView(button(I18n.t("btn_github"), true, v -> open(REPO)));
        p.addView(ab);

        p.addView(footer());
        return p;
    }

    private View accordion(String title, String body, boolean divider) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LayoutTransition lt = new LayoutTransition();
        lt.enableTransitionType(LayoutTransition.CHANGING);
        box.setLayoutTransition(lt);
        if (divider) {
            View line = new View(this);
            line.setBackgroundColor(0x1FFFFFFF);
            box.addView(line, new LinearLayout.LayoutParams(-1, 1));
        }
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, dp(14), 0, dp(14));
        head.addView(tv(title, 15, TEXT, medium), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView plus = tv("+", 22, BLUE_LIGHT, medium);
        head.addView(plus);
        box.addView(head);
        TextView b = tv(body, 14, MUTED, null);
        b.setLineSpacing(0, 1.2f);
        b.setPadding(0, 0, dp(24), dp(14));
        b.setVisibility(View.GONE);
        box.addView(b);
        head.setOnClickListener(v -> {
            boolean open = b.getVisibility() != View.VISIBLE;
            b.setVisibility(open ? View.VISIBLE : View.GONE);
            plus.animate().rotation(open ? 45f : 0f).setDuration(220).start();
        });
        return box;
    }

    // ================================================================ building blocks

    private LinearLayout page() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(20), dp(8), dp(20), dp(48));
        return p;
    }

    private View footer() {
        TextView f = tv("[ SEN_TXL · DARKHASH47 ]", 11, MUTED, mono);
        f.setGravity(Gravity.CENTER);
        f.setPadding(0, dp(40), 0, 0);
        f.setLetterSpacing(0.1f);
        return f;
    }

    /** Огромный жирный заголовок, размер подбирается под ширину экрана. */
    private TextView displayText(String text, float lineSpacing) {
        TextView t = tv(text, 10, TEXT, display);
        t.setLetterSpacing(-0.04f);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, lineSpacing);
        float avail = getResources().getDisplayMetrics().widthPixels - dp(40);
        Paint pnt = new Paint();
        pnt.setTypeface(display);
        pnt.setLetterSpacing(-0.04f);
        pnt.setTextSize(100f);
        float widest = 1;
        for (String line : text.split("\n")) widest = Math.max(widest, pnt.measureText(line));
        float px = Math.min(100f * avail / widest * 0.98f, dp(120));
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        return t;
    }

    private TextView bracket(String s) {
        TextView t = tv("[  " + s + "  ]", 11, MUTED, mono);
        t.setLetterSpacing(0.04f);
        t.setSingleLine(true);
        return t;
    }

    private View section(String s) {
        TextView t = bracket(s);
        t.setPadding(0, dp(36), 0, dp(12));
        return t;
    }

    private LinearLayout glass() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x22FFFFFF, 0x0DFFFFFF});
        bg.setCornerRadius(dp(4));
        bg.setStroke(1, 0x33FFFFFF);
        l.setBackground(bg);
        return l;
    }

    private TextView tv(String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (tf != null) t.setTypeface(tf);
        return t;
    }

    private TextView button(String s, boolean primary, View.OnClickListener l) {
        TextView b = tv("↳   " + s, 13, Color.WHITE, medium);
        b.setLetterSpacing(0.06f);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(16), 0, dp(16), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(3));
        if (primary) bg.setColor(BLUE);
        else {
            bg.setColor(0x00000000);
            bg.setStroke(dp(1), 0x66FFFFFF);
        }
        b.setBackground(bg);
        b.setOnClickListener(l);
        pressable(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.topMargin = dp(12);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout.LayoutParams weight(boolean first) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        lp.topMargin = dp(12);
        if (!first) lp.leftMargin = dp(10);
        return lp;
    }

    private LinearLayout segRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private TextView chip(String s) {
        TextView c = tv(s, 12, TEXT, medium);
        c.setLetterSpacing(0.08f);
        c.setGravity(Gravity.CENTER);
        c.setSingleLine(true);
        pressable(c);
        return c;
    }

    private void setChips(TextView[] chips, int sel) {
        for (int i = 0; i < chips.length; i++) {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(3));
            if (i == sel) {
                bg.setColor(BLUE);
                chips[i].setTextColor(Color.WHITE);
            } else {
                bg.setColor(0x00000000);
                bg.setStroke(dp(1), 0x40FFFFFF);
                chips[i].setTextColor(MUTED);
            }
            chips[i].setBackground(bg);
            if (chips[i].getLayoutParams() == null) {
                chips[i].setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1f));
            } else {
                chips[i].getLayoutParams().height = dp(44);
            }
        }
        if (sel >= 0 && sel < chips.length) {
            chips[sel].setScaleX(0.94f);
            chips[sel].setScaleY(0.94f);
            chips[sel].animate().scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(2.5f)).start();
        }
    }

    private EditText input(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF5C5C66);
        e.setTextSize(15);
        e.setTypeface(mono);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x66000000);
        bg.setCornerRadius(dp(3));
        bg.setStroke(dp(1), 0x40FFFFFF);
        e.setBackground(bg);
        e.setOnFocusChangeListener((v, f) -> bg.setStroke(dp(1), f ? BLUE_LIGHT : 0x40FFFFFF));
        return e;
    }

    private TextWatcher saver(String pref) {
        return new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable e) {
                prefs.edit().putString(pref, e.toString().trim()).apply();
            }
        };
    }

    /** Кнопка чуть сжимается под пальцем. */
    private void pressable(View v) {
        v.setOnTouchListener((view, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP
                    || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
            return false;
        });
    }

    private void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
