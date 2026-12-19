package com.sentxl.testsolver;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/** Простой экран настроек: без карточек и украшений, только нужное. */
public class MainActivity extends Activity {

    private static final int BG = 0xFF121212;
    private static final int LINE = 0xFF2A2A2A;
    private static final int TEXT = 0xFFEDEDED;
    private static final int MUTED = 0xFF8E8E8E;
    private static final int ACCENT = 0xFF3B82F6;

    private EditText keyEt, modelEt;
    private RadioGroup modeRg;
    private CheckBox quickCb, bannerCb, hlCb, bottomCb, autoNextCb;
    private SeekBar opacitySb;
    private TextView statusTv, testTv;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(32));
        scroll.addView(root);
        setContentView(scroll);

        SharedPreferences p = Prefs.get(this);
        // Один раз переводим старую настройку на быструю модель.
        if (!p.getBoolean("migrated_lite", false)) {
            SharedPreferences.Editor ed = p.edit().putBoolean("migrated_lite", true);
            if ("gemini-flash-latest".equals(p.getString(Prefs.MODEL, ""))) {
                ed.putString(Prefs.MODEL, Prefs.DEFAULT_MODEL);
            }
            ed.apply();
        }

        TextView title = text("Test Solver", 24, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        // --- Кнопка
        section("Кнопка");
        statusTv = text("", 15, TEXT);
        root.addView(statusTv);
        root.addView(button("Открыть спецвозможности", true, v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        LinearLayout row0 = row();
        row0.addView(button("Показать", false, v -> toggleBubble(true)), weight());
        row0.addView(gap());
        row0.addView(button("Скрыть", false, v -> toggleBubble(false)), weight());
        root.addView(row0);
        root.addView(hint("Нажатие: быстрый ответ. Долгое нажатие: точный ответ (дольше, но умнее).\n"
                + "Подсказки убираются сами, когда вопрос меняется или ты прокручиваешь.\n"
                + "Скрыть кнопку: перетащи вниз на ✕. Вернуть: уведомление или «Показать» здесь."));

        // --- Ключ
        section("Gemini");
        keyEt = input(p.getString(Prefs.KEY, ""), "API ключ");
        keyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(keyEt);
        root.addView(link("Получить ключ: aistudio.google.com/apikey",
                "https://aistudio.google.com/apikey"));

        modelEt = input(p.getString(Prefs.MODEL, Prefs.DEFAULT_MODEL), Prefs.DEFAULT_MODEL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(12);
        root.addView(modelEt, mlp);
        LinearLayout row = row();
        row.addView(button("Lite (быстрее)", false, v -> modelEt.setText("gemini-flash-lite-latest")), weight());
        row.addView(gap());
        row.addView(button("Flash (точнее)", false, v -> modelEt.setText("gemini-flash-latest")), weight());
        root.addView(row);

        root.addView(button("Проверить ключ", true, v -> testKey()));
        testTv = hint("");
        root.addView(testTv);

        // --- Режим
        section("Режим");
        modeRg = new RadioGroup(this);
        modeRg.addView(radio(1, "Авто (текст, если нет, скриншот)"));
        modeRg.addView(radio(2, "Только текст, быстрее всего"));
        modeRg.addView(radio(3, "Только скриншот, Android 11+"));
        String mode = p.getString(Prefs.MODE, "auto");
        modeRg.check("text".equals(mode) ? 2 : "shot".equals(mode) ? 3 : 1);
        root.addView(modeRg);

        quickCb = check("Быстрый ответ (без размышлений модели)", p.getBoolean(Prefs.QUICK, true));
        hlCb = check("Обводить правильный вариант", p.getBoolean(Prefs.HIGHLIGHT, true));
        bannerCb = check("Показывать ответ текстом", p.getBoolean(Prefs.BANNER, true));
        bottomCb = check("Ответ внизу экрана", p.getBoolean(Prefs.BOTTOM, false));
        root.addView(quickCb);
        root.addView(hlCb);
        root.addView(bannerCb);
        root.addView(bottomCb);
        autoNextCb = check("Сразу решать следующий вопрос", p.getBoolean(Prefs.AUTO_NEXT, false));
        root.addView(autoNextCb);
        root.addView(hint("Когда вопрос сменится, ответ появится сам, без нажатия. Тратит больше запросов."));

        section("Прозрачность кнопки");
        opacitySb = new SeekBar(this);
        opacitySb.setMax(85);
        opacitySb.setProgress(p.getInt(Prefs.OPACITY, 75) - 15);
        opacitySb.setProgressTintList(ColorStateList.valueOf(ACCENT));
        opacitySb.setThumbTintList(ColorStateList.valueOf(ACCENT));
        opacitySb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int v, boolean fromUser) {
                if (fromUser) Prefs.get(MainActivity.this).edit().putInt(Prefs.OPACITY, v + 15).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
            }
        });
        root.addView(opacitySb);
        root.addView(hint("Меняется сразу, кнопку видно поверх этого экрана."));

        root.addView(button("Сохранить", true, v -> {
            save();
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show();
        }));

        // --- Помощь
        section("Если не работает");
        root.addView(text(
                "Серый переключатель: Настройки → Приложения → Test Solver → ⋮ → Разрешить ограниченные настройки.\n\n"
                        + "Ошибка 503: модель перегружена, приложение само попробует другую. Можно выбрать Lite.\n\n"
                        + "Ошибка 429: лимит бесплатного ключа, подожди минуту.\n\n"
                        + "Timeout: выключи VPN и частный DNS, разреши приложению фоновые данные и батарею без ограничений.",
                13, MUTED));

        TextView credit = hint("Sen_txl (Darkhash47)");
        credit.setPadding(0, dp(28), 0, 0);
        root.addView(credit);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean on = isServiceOn();
        statusTv.setText(on ? "Включена" : "Выключена. Включи Test Solver в спецвозможностях.");
        statusTv.setTextColor(on ? 0xFF4ADE80 : 0xFFF87171);
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    private void toggleBubble(boolean show) {
        if (!SolverService.setBubbleVisibleFromApp(show)) {
            Toast.makeText(this, "Сначала включи Test Solver в спецвозможностях", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, show ? "Кнопка показана" : "Кнопка скрыта", Toast.LENGTH_SHORT).show();
        }
    }

    private void save() {
        int id = modeRg.getCheckedRadioButtonId();
        String model = modelEt.getText().toString().trim();
        Prefs.get(this).edit()
                .putString(Prefs.KEY, keyEt.getText().toString().trim())
                .putString(Prefs.MODEL, model.isEmpty() ? Prefs.DEFAULT_MODEL : model)
                .putString(Prefs.MODE, id == 2 ? "text" : id == 3 ? "shot" : "auto")
                .putBoolean(Prefs.QUICK, quickCb.isChecked())
                .putBoolean(Prefs.HIGHLIGHT, hlCb.isChecked())
                .putBoolean(Prefs.BANNER, bannerCb.isChecked())
                .putBoolean(Prefs.BOTTOM, bottomCb.isChecked())
                .putBoolean(Prefs.AUTO_NEXT, autoNextCb.isChecked())
                .putInt(Prefs.OPACITY, opacitySb.getProgress() + 15)
                .apply();
    }

    private boolean isServiceOn() {
        String s = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(getPackageName() + "/");
    }

    private void testKey() {
        save();
        final String key = keyEt.getText().toString().trim();
        if (key.isEmpty()) {
            testTv.setText("Сначала вставь ключ");
            return;
        }
        final String model = modelEt.getText().toString().trim();
        final boolean quick = quickCb.isChecked();
        testTv.setText("Проверяю…");
        new Thread(() -> {
            long t0 = System.currentTimeMillis();
            String msg;
            try {
                String r = GeminiClient.ask(key, model, quick,
                        "Отвечай только JSON.",
                        "Столица Украины? а) Львов б) Киев в) Одесса. Верни {\"answer\":\"...\"}", null);
                long ms = System.currentTimeMillis() - t0;
                msg = "Работает, " + ms + " мс. Ответ: " + GeminiClient.extractJson(r).optString("answer");
            } catch (Exception e) {
                msg = "Ошибка: " + e.getMessage();
            }
            final String m = msg;
            runOnUiThread(() -> testTv.setText(m));
        }).start();
    }

    // ---------------------------------------------------------------- UI helpers

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private TextView hint(String s) {
        TextView t = text(s, 13, MUTED);
        t.setPadding(0, dp(8), 0, 0);
        return t;
    }

    private void section(String s) {
        View line = new View(this);
        line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = dp(22);
        root.addView(line, lp);
        TextView t = text(s.toUpperCase(), 12, MUTED);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0.06f);
        t.setPadding(0, dp(14), 0, dp(8));
        root.addView(t);
    }

    private TextView link(String s, String url) {
        TextView t = text(s, 13, ACCENT);
        t.setPadding(0, dp(8), 0, 0);
        t.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
        return t;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lp.topMargin = dp(10);
        return lp;
    }

    private View gap() {
        View g = new View(this);
        g.setLayoutParams(new LinearLayout.LayoutParams(dp(10), 1));
        return g;
    }

    private EditText input(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF5E5E5E);
        e.setTextSize(15);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1B);
        bg.setCornerRadius(dp(6));
        bg.setStroke(dp(1), LINE);
        e.setBackground(bg);
        return e;
    }

    private Button button(String s, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(primary ? 0xFFFFFFFF : TEXT);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(6));
        if (primary) {
            bg.setColor(ACCENT);
        } else {
            bg.setColor(0x00000000);
            bg.setStroke(dp(1), 0xFF3A3A3A);
        }
        b.setBackground(bg);
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    private RadioButton radio(int id, String s) {
        RadioButton r = new RadioButton(this);
        r.setId(id);
        r.setText(s);
        r.setTextColor(TEXT);
        r.setTextSize(14);
        r.setButtonTintList(ColorStateList.valueOf(ACCENT));
        return r;
    }

    private CheckBox check(String s, boolean v) {
        CheckBox c = new CheckBox(this);
        c.setText(s);
        c.setChecked(v);
        c.setTextColor(TEXT);
        c.setTextSize(14);
        c.setButtonTintList(ColorStateList.valueOf(ACCENT));
        return c;
    }
}
