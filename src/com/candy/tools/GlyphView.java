package com.candy.tools;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** 轻量图标 View：同一套描边图标，供卡片和行首使用。 */
public class GlyphView extends View {

    public static final int G_SAVE = 0;
    public static final int G_OPEN = 1;
    public static final int G_SNOW = 2;
    public static final int G_SUN = 3;
    public static final int G_DOWN = 4;
    public static final int G_UP = 5;
    public static final int G_SHIELD = 6;
    public static final int G_CHECK = 7;
    public static final int G_MINUS = 8;
    public static final int G_TRASH = 9;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int glyph = G_SAVE;
    private int color = 0xFF6750A4;

    public GlyphView(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    public GlyphView set(int g, int c) {
        glyph = g;
        color = c;
        invalidate();
        return this;
    }

    @Override
    protected void onMeasure(int w, int h) {
        float d = getResources().getDisplayMetrics().density;
        setMeasuredDimension(resolveSize((int) (22 * d), w), resolveSize((int) (22 * d), h));
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f - d;
        p.setColor(color);
        p.setStrokeWidth(Math.max(d * 1.3f, r * 0.15f));
        draw(c, glyph, cx, cy, r);
    }

    public static void draw(Canvas c, int glyph, float cx, float cy, float r, Paint p) {
        switch (glyph) {
            case G_SAVE:
                save(c, cx, cy, r, p);
                break;
            case G_OPEN:
                open(c, cx, cy, r, p);
                break;
            case G_SNOW:
                snow(c, cx, cy, r, p);
                break;
            case G_SUN:
                sun(c, cx, cy, r, p);
                break;
            case G_DOWN:
                install(c, cx, cy, r, p);
                break;
            case G_UP:
                uninstall(c, cx, cy, r, p);
                break;
            case G_SHIELD:
                shield(c, cx, cy, r, p);
                break;
            case G_MINUS:
                minus(c, cx, cy, r, p);
                break;
            case G_TRASH:
                trash(c, cx, cy, r, p);
                break;
            default:
                check(c, cx, cy, r, p);
                break;
        }
    }

    private void draw(Canvas c, int g, float cx, float cy, float r) {
        // 与静态入口共用一份绘制逻辑，避免两处 switch 不同步。
        draw(c, g, cx, cy, r, p);
    }

    /** 软盘 / 保存：外框 + 上沿开口 + 下方标签条。 */
    private static void save(Canvas c, float cx, float cy, float r, Paint p) {
        float l = cx - r * 0.82f;
        float rt = cx + r * 0.82f;
        float t = cy - r * 0.82f;
        float b = cy + r * 0.82f;
        Path path = new Path();
        path.moveTo(l, t);
        path.lineTo(rt - r * 0.40f, t);
        path.lineTo(rt, t + r * 0.40f);
        path.lineTo(rt, b);
        path.lineTo(l, b);
        path.close();
        c.drawPath(path, p);
        c.drawRect(l + r * 0.22f, t, rt - r * 0.44f, cy - r * 0.10f, p);
        c.drawRect(l + r * 0.18f, cy + r * 0.24f, rt - r * 0.18f, b - r * 0.06f, p);
    }

    /** 文件夹 + 向上箭头。 */
    private static void open(Canvas c, float cx, float cy, float r, Paint p) {
        float l = cx - r * 0.86f;
        float rt = cx + r * 0.86f;
        float t = cy - r * 0.60f;
        float b = cy + r * 0.72f;
        Path path = new Path();
        path.moveTo(l, b);
        path.lineTo(l, t);
        path.lineTo(cx - r * 0.18f, t);
        path.lineTo(cx + r * 0.02f, t + r * 0.24f);
        path.lineTo(rt, t + r * 0.24f);
        path.lineTo(rt, b);
        path.close();
        c.drawPath(path, p);
    }

    private static void snow(Canvas c, float cx, float cy, float r, Paint p) {
        for (int i = 0; i < 3; i++) {
            double rad = Math.toRadians(i * 60);
            float dx = (float) Math.cos(rad) * r * 0.92f;
            float dy = (float) Math.sin(rad) * r * 0.92f;
            c.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, p);
        }
    }

    private static void sun(Canvas c, float cx, float cy, float r, Paint p) {
        Paint.Style old = p.getStyle();
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, r * 0.40f, p);
        p.setStyle(old);
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(i * 45);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            c.drawLine(cx + cos * r * 0.62f, cy + sin * r * 0.62f,
                    cx + cos * r * 0.95f, cy + sin * r * 0.95f, p);
        }
    }

    /** 安装：向下箭头 + 底部托盘（托盘两端上翘）。 */
    private static void install(Canvas c, float cx, float cy, float r, Paint p) {
        float top = cy - r * 0.74f;
        float tip = cy + r * 0.18f;
        c.drawLine(cx, top, cx, tip, p);
        float hw = r * 0.44f;
        c.drawLine(cx - hw, tip - hw, cx, tip, p);
        c.drawLine(cx + hw, tip - hw, cx, tip, p);
        float by = cy + r * 0.78f;
        c.drawLine(cx - r * 0.82f, by, cx + r * 0.82f, by, p);
        c.drawLine(cx - r * 0.82f, by, cx - r * 0.82f, by - r * 0.24f, p);
        c.drawLine(cx + r * 0.82f, by, cx + r * 0.82f, by - r * 0.24f, p);
    }

    /** 卸载：顶部托盘 + 向上箭头。 */
    private static void uninstall(Canvas c, float cx, float cy, float r, Paint p) {
        float bot = cy + r * 0.74f;
        float tip = cy - r * 0.18f;
        c.drawLine(cx, bot, cx, tip, p);
        float hw = r * 0.44f;
        c.drawLine(cx - hw, tip + hw, cx, tip, p);
        c.drawLine(cx + hw, tip + hw, cx, tip, p);
        float by = cy - r * 0.78f;
        c.drawLine(cx - r * 0.82f, by, cx + r * 0.82f, by, p);
        c.drawLine(cx - r * 0.82f, by, cx - r * 0.82f, by + r * 0.24f, p);
        c.drawLine(cx + r * 0.82f, by, cx + r * 0.82f, by + r * 0.24f, p);
    }

    private static void shield(Canvas c, float cx, float cy, float r, Paint p) {
        Path path = new Path();
        path.moveTo(cx, cy - r * 0.86f);
        path.lineTo(cx + r * 0.74f, cy - r * 0.52f);
        path.lineTo(cx + r * 0.74f, cy + r * 0.10f);
        path.quadTo(cx + r * 0.74f, cy + r * 0.70f, cx, cy + r * 0.90f);
        path.quadTo(cx - r * 0.74f, cy + r * 0.70f, cx - r * 0.74f, cy + r * 0.10f);
        path.lineTo(cx - r * 0.74f, cy - r * 0.52f);
        path.close();
        c.drawPath(path, p);
    }

    /** 圆圈横杠：三星/原生「移除」图标。 */
    private static void minus(Canvas c, float cx, float cy, float r, Paint p) {
        c.drawCircle(cx, cy, r * 0.88f, p);
        c.drawLine(cx - r * 0.44f, cy, cx + r * 0.44f, cy, p);
    }

    /** 垃圾箱：盖子 + 提手 + 桶身 + 两条竖线。 */
    private static void trash(Canvas c, float cx, float cy, float r, Paint p) {
        float top = cy - r * 0.66f;
        c.drawLine(cx - r * 0.70f, top, cx + r * 0.70f, top, p);
        c.drawLine(cx - r * 0.24f, top, cx - r * 0.24f, cy - r * 0.88f, p);
        c.drawLine(cx + r * 0.24f, top, cx + r * 0.24f, cy - r * 0.88f, p);
        c.drawLine(cx - r * 0.24f, cy - r * 0.88f, cx + r * 0.24f, cy - r * 0.88f, p);
        Path body = new Path();
        body.moveTo(cx - r * 0.58f, top);
        body.lineTo(cx - r * 0.44f, cy + r * 0.90f);
        body.lineTo(cx + r * 0.44f, cy + r * 0.90f);
        body.lineTo(cx + r * 0.58f, top);
        c.drawPath(body, p);
        c.drawLine(cx - r * 0.20f, cy - r * 0.34f, cx - r * 0.16f, cy + r * 0.56f, p);
        c.drawLine(cx + r * 0.20f, cy - r * 0.34f, cx + r * 0.16f, cy + r * 0.56f, p);
    }

    private static void check(Canvas c, float cx, float cy, float r, Paint p) {
        c.drawLine(cx - r * 0.62f, cy + r * 0.06f, cx - r * 0.16f, cy + r * 0.52f, p);
        c.drawLine(cx - r * 0.16f, cy + r * 0.52f, cx + r * 0.66f, cy - r * 0.44f, p);
    }
}
