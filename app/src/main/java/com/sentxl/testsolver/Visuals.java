package com.sentxl.testsolver;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Декоративные элементы экрана: светящийся фон и «3D-клавиша» с логотипом. */
final class Visuals {

    private Visuals() {
    }

    /**
     * Медленно плавающие размытые синие пятна на чёрном фоне.
     * Рисуются радиальными градиентами, поэтому выглядят размытыми без тяжёлого blur.
     */
    static final class GlowView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ValueAnimator anim;
        private float t = 0f;

        GlowView(Context c) {
            super(c);
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(26000);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                t = (float) a.getAnimatedValue();
                invalidate();
            });
        }

        void start() {
            if (!anim.isStarted()) anim.start();
            else anim.resume();
        }

        void stop() {
            anim.pause();
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            c.drawColor(0xFF050507);
            double a = t * Math.PI * 2;
            blob(c, w * (0.72f + 0.10f * (float) Math.sin(a)), h * (0.10f + 0.05f * (float) Math.cos(a)),
                    w * 0.95f, 0xC02340FF);
            blob(c, w * (0.15f + 0.08f * (float) Math.cos(a * 1.3)), h * (0.42f + 0.06f * (float) Math.sin(a)),
                    w * 0.70f, 0x701A2FD6);
            blob(c, w * (0.60f + 0.12f * (float) Math.sin(a * 0.7 + 1)), h * (0.88f + 0.04f * (float) Math.cos(a)),
                    w * 0.85f, 0x803A55FF);
            // лёгкий серый «туман», как на референсе
            blob(c, w * 0.95f, h * (0.30f + 0.05f * (float) Math.sin(a * 0.5)), w * 0.55f, 0x26C8CCD8);
        }

        private void blob(Canvas c, float cx, float cy, float r, int color) {
            paint.setShader(new RadialGradient(cx, cy, r, new int[]{color, color & 0x40FFFFFF, 0x00000000},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r, paint);
        }
    }

    /** Синяя «клавиша» с галочкой, которая мягко покачивается в воздухе. */
    static final class CubeView extends View {
        private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint side = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path check = new Path();
        private final ValueAnimator anim;
        private float t = 0f;

        CubeView(Context c) {
            super(c);
            icon.setStyle(Paint.Style.STROKE);
            icon.setColor(Color.WHITE);
            icon.setStrokeCap(Paint.Cap.ROUND);
            icon.setStrokeJoin(Paint.Join.ROUND);
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(5200);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                t = (float) a.getAnimatedValue();
                double ang = t * Math.PI * 2;
                setTranslationY((float) Math.sin(ang) * getHeight() * 0.06f);
                setRotation(-8f + (float) Math.sin(ang + 0.8) * 4f);
                invalidate();
            });
        }

        void start() {
            if (!anim.isStarted()) anim.start();
            else anim.resume();
        }

        void stop() {
            anim.pause();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h) * 0.72f;
            float l = (w - s) / 2f, top = (h - s) / 2f - h * 0.04f;
            float r = s * 0.2f;

            // тень под клавишей
            float sy = top + s + h * 0.10f;
            shadow.setShader(new RadialGradient(w / 2f, sy, s * 0.6f, 0x66000000, 0x00000000, Shader.TileMode.CLAMP));
            c.drawOval(new RectF(w / 2f - s * 0.6f, sy - s * 0.12f, w / 2f + s * 0.6f, sy + s * 0.12f), shadow);

            // боковина (толщина клавиши)
            side.setColor(0xFF0E1FA8);
            c.drawRoundRect(new RectF(l, top + s * 0.10f, l + s, top + s + s * 0.10f), r, r, side);

            // верх клавиши
            body.setShader(new LinearGradient(l, top, l + s, top + s, 0xFF4E6BFF, 0xFF1A33E6, Shader.TileMode.CLAMP));
            RectF face = new RectF(l, top, l + s, top + s);
            c.drawRoundRect(face, r, r, body);

            // блик
            shine.setShader(new LinearGradient(l, top, l, top + s * 0.5f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(l + s * 0.06f, top + s * 0.05f, l + s * 0.94f, top + s * 0.5f), r * 0.8f, r * 0.8f, shine);

            // галочка
            icon.setStrokeWidth(s * 0.09f);
            check.reset();
            check.moveTo(l + s * 0.30f, top + s * 0.52f);
            check.lineTo(l + s * 0.45f, top + s * 0.66f);
            check.lineTo(l + s * 0.72f, top + s * 0.36f);
            c.drawPath(check, icon);
        }
    }
}
