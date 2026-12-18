package com.sentxl.testsolver;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Минимальный клиент Gemini API без сторонних библиотек. */
public final class GeminiClient {

    private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";

    public static class HttpError extends Exception {
        public final int code;

        public HttpError(int code, String msg) {
            super(msg);
            this.code = code;
        }
    }

    private GeminiClient() {
    }

    /**
     * Отправляет запрос. Если модель не найдена, пробует запасные модели.
     * Если быстрый режим не поддерживается моделью, повторяет без него.
     */
    public static String ask(String key, String model, boolean quick, String system,
                             String user, String imageB64) throws Exception {
        List<String> models = new ArrayList<>();
        String m0 = cleanModel(model);
        if (!m0.isEmpty()) models.add(m0);
        String[] backups = {"gemini-flash-lite-latest", "gemini-flash-latest",
                "gemini-2.5-flash-lite", "gemini-2.5-flash"};
        for (String b : backups) if (!models.contains(b)) models.add(b);

        Exception last = null;
        for (String m : models) {
            try {
                return callQuick(key, m, quick, system, user, imageB64);
            } catch (HttpError e) {
                // 404: модели нет, 429: лимит, 5xx: модель перегружена. Пробуем следующую.
                if (e.code == 404 || e.code == 429 || e.code >= 500) {
                    last = e;
                    continue;
                }
                throw e;
            } catch (java.net.SocketTimeoutException e) {
                last = new Exception("сервер долго не отвечает (" + m + ")");
            }
        }
        if (last instanceof HttpError && ((HttpError) last).code == 429) {
            throw new Exception("Лимит бесплатного ключа исчерпан, подожди минуту");
        }
        if (last instanceof HttpError && ((HttpError) last).code >= 500) {
            throw new Exception("Все модели Gemini сейчас перегружены, попробуй через минуту");
        }
        throw last != null ? last : new Exception("Нет доступной модели");
    }

    /**
     * Режим "размышлений": 0 = thinkingBudget 0 (Gemini 2.x), 1 = thinkingLevel minimal (Gemini 3.x),
     * 2 = без настройки. Какой режим принимает модель, запоминаем, чтобы не тратить время на 400.
     */
    private static final Map<String, Integer> THINK_MODE = new ConcurrentHashMap<>();

    private static String callQuick(String key, String m, boolean quick, String system,
                                    String user, String imageB64) throws Exception {
        if (!quick) return call(key, m, 2, system, user, imageB64);
        Integer cached = THINK_MODE.get(m);
        int mode = cached != null ? cached : 0;
        while (true) {
            try {
                String r = call(key, m, mode, system, user, imageB64);
                THINK_MODE.put(m, mode);
                return r;
            } catch (HttpError e) {
                if (e.code == 400 && mode < 2) {
                    mode++;
                    continue;
                }
                throw e;
            }
        }
    }

    private static volatile long lastWarm = 0;

    /**
     * Заранее открывает TLS-соединение с Google, чтобы настоящий запрос не ждал рукопожатия.
     * Соединение потом переиспользуется (keep-alive).
     */
    public static void warmUp(final String key) {
        if (key == null || key.trim().isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - lastWarm < 40000) return;
        lastWarm = now;
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(BASE + "?pageSize=1").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("x-goog-api-key", key.trim());
                int code = c.getResponseCode();
                InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
                if (is != null) readAll(is);
            } catch (Exception ignored) {
                lastWarm = 0;
            }
        }).start();
    }

    private static String cleanModel(String m) {
        if (m == null) return "";
        m = m.trim();
        if (m.startsWith("models/")) m = m.substring(7);
        return m;
    }

    private static String call(String key, String model, int thinkMode, String system,
                               String user, String imageB64) throws Exception {
        JSONObject body = new JSONObject();

        JSONObject sys = new JSONObject();
        sys.put("parts", new JSONArray().put(new JSONObject().put("text", system)));
        body.put("systemInstruction", sys);

        JSONArray parts = new JSONArray();
        parts.put(new JSONObject().put("text", user));
        if (imageB64 != null) {
            JSONObject inline = new JSONObject();
            inline.put("mimeType", "image/jpeg");
            inline.put("data", imageB64);
            parts.put(new JSONObject().put("inlineData", inline));
        }
        JSONObject content = new JSONObject();
        content.put("role", "user");
        content.put("parts", parts);
        body.put("contents", new JSONArray().put(content));

        JSONObject gen = new JSONObject();
        gen.put("temperature", 0);
        gen.put("responseMimeType", "application/json");
        if (thinkMode == 0) {
            gen.put("maxOutputTokens", 400);
            gen.put("thinkingConfig", new JSONObject().put("thinkingBudget", 0));
        } else if (thinkMode == 1) {
            gen.put("maxOutputTokens", 600);
            gen.put("thinkingConfig", new JSONObject().put("thinkingLevel", "minimal"));
        }
        body.put("generationConfig", gen);

        HttpURLConnection c = (HttpURLConnection) new URL(BASE + model + ":generateContent").openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        c.setRequestProperty("x-goog-api-key", key.trim());

        byte[] out = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = c.getOutputStream()) {
            os.write(out);
        }

        int code = c.getResponseCode();
        InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
        String resp = is == null ? "" : readAll(is);

        if (code >= 400) {
            String msg = resp;
            try {
                msg = new JSONObject(resp).getJSONObject("error").optString("message", resp);
            } catch (Exception ignored) {
            }
            if (msg.length() > 300) msg = msg.substring(0, 300);
            throw new HttpError(code, "HTTP " + code + ": " + msg);
        }

        JSONObject r = new JSONObject(resp);
        JSONArray cands = r.optJSONArray("candidates");
        if (cands == null || cands.length() == 0) {
            JSONObject fb = r.optJSONObject("promptFeedback");
            String reason = fb != null ? fb.optString("blockReason", "") : "";
            throw new Exception("Пустой ответ модели " + reason);
        }
        JSONObject cont = cands.getJSONObject(0).optJSONObject("content");
        if (cont == null) throw new Exception("Модель не дала ответ");
        JSONArray ps = cont.optJSONArray("parts");
        StringBuilder sb = new StringBuilder();
        if (ps != null) {
            for (int i = 0; i < ps.length(); i++) {
                JSONObject p = ps.getJSONObject(i);
                if (p.optBoolean("thought", false)) continue;
                sb.append(p.optString("text", ""));
            }
        }
        return sb.toString();
    }

    private static String readAll(InputStream is) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        return bo.toString("UTF-8");
    }

    /** Достаёт JSON-объект из текста, даже если модель обернула его в ```json. */
    public static JSONObject extractJson(String text) throws Exception {
        int a = text.indexOf('{');
        int b = text.lastIndexOf('}');
        if (a < 0 || b <= a) throw new Exception("Неожиданный ответ: " + shorten(text));
        return new JSONObject(text.substring(a, b + 1));
    }

    private static String shorten(String s) {
        return s.length() > 150 ? s.substring(0, 150) + "…" : s;
    }
}
