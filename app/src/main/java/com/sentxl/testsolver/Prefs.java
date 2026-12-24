package com.sentxl.testsolver;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    public static final String KEY = "api_key";
    public static final String MODEL = "model";
    public static final String MODE = "mode";          // auto | text | shot
    public static final String QUICK = "quick";        // без размышлений, быстрее
    public static final String BANNER = "banner";      // показывать плашку с ответом
    public static final String HIGHLIGHT = "highlight";// обводка правильного варианта
    public static final String BOTTOM = "bottom";      // плашка снизу
    public static final String OPACITY = "opacity";    // прозрачность кнопки, %

    public static final String LANG = "lang";            // "" = как в системе, "ru", "en"
    public static final String STAT_COUNT = "stat_count"; // сколько ответов получено
    public static final String STAT_MS = "stat_ms";       // суммарное время ответов
    public static final String AUTO_FILL = "auto_fill";   // вписывать ответы в поля и выбирать в списках
    public static final String AUTO_CLICK = "auto_click"; // самому отмечать правильные варианты
    public static final String AUTO_DRAG = "auto_drag";   // самому перетаскивать пары
    public static final String AUTO_NEXT = "auto_next";  // сразу решать следующий вопрос
    public static final String ACCURATE_MODEL = "gemini-flash-latest"; // для долгого нажатия

    public static final String DEFAULT_MODEL = "gemini-flash-lite-latest";

    private Prefs() {
    }

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences("test_solver", Context.MODE_PRIVATE);
    }
}
