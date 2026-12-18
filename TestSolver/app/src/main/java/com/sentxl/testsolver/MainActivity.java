package com.sentxl.testsolver;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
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

public class MainActivity extends Activity {

    private static final int BG = 0xFF0F1115;
    private static final int CARD = 0xFF181B22;
    private static final int ACCENT = 0xFF2563EB;
    private static final int TEXT = 0xFFF3F4F6;
    private static final int MUTED = 0xFF9CA3AF;

    private EditText keyEt, modelEt;
    private RadioGroup modeRg;
    private CheckBox quickCb, bannerCb, hlCb, bottomCb;
    private SeekBar opacitySb;
    private TextView statusTv, testTv;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        scroll.addView(root);
        setContentView(scroll);

        SharedPreferences p = Prefs.get(this);

        TextView title = text("Test Solver", 28, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);
        TextView sub = text("Кнопка слева на экране: нажал и получил ответ на тест", 14, MUTED);
        sub.setPadding(0, dp(4), 0, dp(18));
        root.addView(sub);

        // --- Статус службы
        LinearLayout c0 = card();
        statusTv = text("", 15, TEXT);
        c0.addView(statusTv);
        c0.addView(button("Включить кнопку", true, v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        TextView hint = text("Открой «Специальные возможности», найди Test Solver и включи. "
                + "Если переключатель серый (Android 13+): Настройки → Приложения → Test Solver → "
                + "⋮ в углу → «Разрешить ограниченные настройки», потом снова включи.", 13, MUTED);
        hint.setPadding(0, dp(10), 0, 0);
        c0.addView(hint);
        c0.addView(button("Открыть настройки приложения", false, v -> {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        }));
        root.addView(c0);

        // --- Ключ и модель
        LinearLayout c1 = card();
        c1.addView(label("Ключ Gemini API"));
        keyEt = input(p.getString(Prefs.KEY, ""), "AIza...");
        keyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        c1.addView(keyEt);
        c1.addView(button("Получить бесплатный ключ", false, v ->
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://aistudio.google.com/apikey")))));

        c1.addView(label("Модель"));
        modelEt = input(p.getString(Prefs.MODEL, Prefs.DEFAULT_MODEL), Prefs.DEFAULT_MODEL);
        c1.addView(modelEt);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button b1 = button("Flash", false, v -> modelEt.setText("gemini-flash-latest"));
        Button b2 = button("Flash-Lite (быстрее)", false, v -> modelEt.setText("gemini-flash-lite-latest"));
        row.addView(b1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View gap = new View(this);
        row.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));
        row.addView(b2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c1.addView(row);

        c1.addView(button("Проверить ключ и скорость", true, v -> testKey()));
        testTv = text("", 13, MUTED);
        testTv.setPadding(0, dp(6), 0, 0);
        c1.addView(testTv);
        root.addView(c1);

        // --- Режим
        LinearLayout c2 = card();
        c2.addView(label("Как читать вопрос"));
        modeRg = new RadioGroup(this);
        modeRg.addView(radio(1, "Авто: текст, а если его нет, скриншот"));
        modeRg.addView(radio(2, "Только текст (быстрее всего)"));
        modeRg.addView(radio(3, "Только скриншот (для картинок, Android 11+)"));
        String mode = p.getString(Prefs.MODE, "auto");
        modeRg.check("text".equals(mode) ? 2 : "shot".equals(mode) ? 3 : 1);
        c2.addView(modeRg);

        quickCb = check("Быстрый режим (без размышлений модели)", p.getBoolean(Prefs.QUICK, true));
        hlCb = check("Обводить правильный вариант", p.getBoolean(Prefs.HIGHLIGHT, true));
        bannerCb = check("Показывать ответ текстом", p.getBoolean(Prefs.BANNER, true));
        bottomCb = check("Плашка с ответом снизу экрана", p.getBoolean(Prefs.BOTTOM, false));
        c2.addView(quickCb);
        c2.addView(hlCb);
        c2.addView(bannerCb);
        c2.addView(bottomCb);

        c2.addView(label("Прозрачность кнопки"));
        opacitySb = new SeekBar(this);
        opacitySb.setMax(85);
        opacitySb.setProgress(p.getInt(Prefs.OPACITY, 75) - 15);
        opacitySb.setProgressTintList(ColorStateList.valueOf(ACCENT));
        opacitySb.setThumbTintList(ColorStateList.valueOf(ACCENT));
        c2.addView(opacitySb);
        TextView opHint = text("Прозрачность применится после перезапуска кнопки.", 12, MUTED);
        c2.addView(opHint);
        root.addView(c2);

        root.addView(button("Сохранить", true, v -> {
            save();
            testTv.setText("Сохранено");
        }));

        // --- Как пользоваться
        LinearLayout c3 = card();
        c3.addView(label("Как пользоваться"));
        c3.addView(text("1. Открой тест.\n"
                + "2. Нажми синюю кнопку слева. Пока думает, она жёлтая.\n"
                + "3. Правильный вариант обводится зелёной рамкой, сверху плашка с ответом.\n"
                + "4. Тап по плашке или долгое нажатие на кнопку убирает подсказки.\n"
                + "5. Кнопку можно перетаскивать.", 14, TEXT));
        root.addView(c3);

        TextView credit = text("Sen_txl (Darkhash47)", 12, MUTED);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(18), 0, 0);
        root.addView(credit);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean on = isServiceOn();
        statusTv.setText(on ? "● Кнопка включена" : "○ Кнопка выключена");
        statusTv.setTextColor(on ? 0xFF22C55E : 0xFFF87171);
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    private void save() {
        int id = modeRg.getCheckedRadioButtonId();
        Prefs.get(this).edit()
                .putString(Prefs.KEY, keyEt.getText().toString().trim())
                .putString(Prefs.MODEL, modelEt.getText().toString().trim().isEmpty()
                        ? Prefs.DEFAULT_MODEL : modelEt.getText().toString().trim())
                .putString(Prefs.MODE, id == 2 ? "text" : id == 3 ? "shot" : "auto")
                .putBoolean(Prefs.QUICK, quickCb.isChecked())
                .putBoolean(Prefs.HIGHLIGHT, hlCb.isChecked())
                .putBoolean(Prefs.BANNER, bannerCb.isChecked())
                .putBoolean(Prefs.BOTTOM, bottomCb.isChecked())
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

    private TextView label(String s) {
        TextView t = text(s, 13, MUTED);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(10), 0, dp(6));
        return t;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(14), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(16));
        l.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        l.setLayoutParams(lp);
        return l;
    }

    private EditText input(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF6B7280);
        e.setTextSize(15);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0F1115);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), 0xFF2A2F3A);
        e.setBackground(bg);
        return e;
    }

    private Button button(String s, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(primary ? Color.WHITE : TEXT);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? ACCENT : 0xFF232733);
        bg.setCornerRadius(dp(12));
        b.setBackground(bg);
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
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
