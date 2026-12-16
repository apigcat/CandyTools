package com.candy.tools;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * 双向滑块：没有圆钮，只有两端各一个图标。
 * 左侧图标可向右拖到最右端，右侧图标可向左拖到最左端；
 * 拖过中点即触发对应动作，图标滑到对端后自动淡出。
 */
public class SwapBar extends View {

    /** 图标类型。 */
    public static final int ICON_SNOW = 0;
    public static final int ICON_SUN = 1;
    public static final int ICON_INSTALL = 2;
    public static final int ICON_UNINSTALL = 3;
    /** 权限页：剪贴板（允许 / 禁止）。 */
    public static final int ICON_CLIPBOARD = 6;
    /** 权限页：解锁（允许 > 开到 > 关闭）。 */
    public static final int ICON_LOCK_OPEN = 7;
    /** 权限页：上锁（禁止）。 */
    public static final int ICON_LOCK_CLOSED = 8;
    /** 权限页：网络信号（允许）。 */
    public static final int ICON_WIFI = 9;
    /** 权限页：断网（禁止）。 */
    public static final int ICON_WIFI_OFF = 10;

    /** 触发动作的拖动比例：过中点即判定。 */
    private static final float TRIGGER = 0.5f;

    public interface OnCommit {
        void onCommit(boolean left);
    }

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    private boolean busy;

    private int leftIcon = ICON_SNOW;
    private int rightIcon = ICON_SUN;
    private int leftColor = 0xFF22C55E;
    private int rightColor = 0xFFEF4444;
    private String busyText;
    private OnCommit onCommit;

    /** 左侧图标的状态：0 = 在最左，1 = 到最右。 */
    private float leftP;
    private float leftDownX;
    private float leftBaseP;
    private boolean leftDrag;

    /** 右侧图标的状态：0 = 在最右，1 = 到最左。 */
    private float rightP;
    private float rightDownX;
    private float rightBaseP;
    private boolean rightDrag;

    private float leftAlpha = 1f;
    private float rightAlpha = 1f;
    private ValueAnimator active;

    public SwapBar(Context c) {
        super(c);
        fillPaint.setStyle(Paint.Style.FILL);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1));
        trailPaint.setStyle(Paint.Style.FILL);
        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setOnCommit(OnCommit c) {
        onCommit = c;
    }

    public void setSides(int leftIcon, int leftColor, int rightIcon, int rightColor) {
        this.leftIcon = leftIcon;
        this.leftColor = leftColor;
        this.rightIcon = rightIcon;
        this.rightColor = rightColor;
        reset();
    }

    public void setBusy(boolean b, String text) {
        busy = b;
        busyText = text;
        if (!b) {
            reset();
        }
        invalidate();
    }

    /** 回到初始状态：两侧图标都在起点、完全显示。 */
    private void reset() {
        cancelAnim();
        leftP = 0f;
        rightP = 0f;
        leftAlpha = 1f;
        rightAlpha = 1f;
        leftDrag = false;
        rightDrag = false;
    }

    /**
     * 松手后无条件把滑块还原。动作没真正执行（比如没勾选应用）时必须调用，
     * 否则图标会停在半路或被拖到对端后消失，用户没法再次滑动。
     */
    public void releaseBar() {
        reset();
        invalidate();
    }

    private void cancelAnim() {
        if (active != null) {
            active.cancel();
            active = null;
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(resolveSize((int) dp(320), w), resolveSize((int) dp(52), h));
    }

    /** 图标半径：铺满整个高度，不留上下边距。 */
    private float iconRadius() {
        return Math.max(dp(6), getHeight() / 2f);
    }

    /** 图标圆心距左右两端的留白。 */
    private float edge() {
        return iconRadius();
    }

    /** 图标从起点（一端）到生效点（中间）的距离：各走半程。 */
    private float travel() {
        return Math.max(dp(1), getWidth() / 2f - edge());
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (busy) {
            return true;
        }
        float x = e.getX();
        float half = getWidth() / 2f;
        float travel = travel();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (leftP >= 1f || rightP >= 1f) {
                    return true;
                }
                if (x < half) {
                    leftDrag = true;
                    leftDownX = x;
                    leftBaseP = leftP;
                } else {
                    rightDrag = true;
                    rightDownX = x;
                    rightBaseP = rightP;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (leftDrag) {
                    leftP = clamp(leftBaseP + (x - leftDownX) / travel, 0f, 1f);
                    leftAlpha = 1f;
                    invalidate();
                } else if (rightDrag) {
                    rightP = clamp(rightBaseP + (rightDownX - x) / travel, 0f, 1f);
                    rightAlpha = 1f;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                release();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (leftDrag) {
                    leftDrag = false;
                    animate(false, 0f, 1f);
                }
                if (rightDrag) {
                    rightDrag = false;
                    animate(true, 0f, 1f);
                }
                return true;
            default:
                return true;
        }
    }

    /** 松手判定：过中点即生效并淡出，否则退回起点。 */
    private void release() {
        if (leftDrag) {
            leftDrag = false;
            if (leftP >= TRIGGER) {
                float from = leftP;
                animate(false, 1f, 0f);
                // 绿色在左、往中间拖：解除类动作（解冻 / 安装 / 允许），宿主拿 true。
                commit(true, from);
            } else {
                animate(false, 0f, 1f);
            }
        } else if (rightDrag) {
            rightDrag = false;
            if (rightP >= TRIGGER) {
                float from = rightP;
                animate(true, 1f, 0f);
                // 红色在右、往中间拖：生效类动作（冰冻 / 卸载 / 禁止），宿主拿 false。
                commit(false, from);
            } else {
                animate(true, 0f, 1f);
            }
        }
    }

    /**
     * 通知宿主执行动作，然后兜底把滑块还原。
     *
     * <p>宿主无论执行成功、跳过还是因为没勾选直接 return，都必须回到初始状态，
     * 否则图标停在半路，{@link #onTouchEvent} 的 ACTION_DOWN 会被挡掉，表现为滑块卡死。
     * 先把进度推到 1 再还原，保证「滑到顶」的视觉不会缺一帧。
     */
    private void commit(boolean right, float from) {
        if (onCommit != null) {
            onCommit.onCommit(right);
        }
        final boolean wasRight = right;
        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!busy) {
                    // 真正开始执行时宿主会 setBusy(true)，那时不还原，由执行结束后 setBusy(false) 收尾。
                    reset();
                    invalidate();
                }
            }
        }, (long) (Math.abs(1f - from) * 130 + 70) + 40);
    }

    /**
     * 把某一侧的进度与不透明度同时推到目标值，一个动画同时刷新，
     * 不再逐帧新建对象，避免拖动卡顿。
     *
     * @param right  true = 右侧图标，false = 左侧图标
     * @param target 目标进度：1 = 对端，0 = 起点
     * @param alpha  目标不透明度
     */
    private void animate(final boolean right, final float target, final float alpha) {
        cancelAnim();
        final float fromP = right ? rightP : leftP;
        final float fromA = right ? rightAlpha : leftAlpha;
        if (Math.abs(target - fromP) < 0.001f && Math.abs(alpha - fromA) < 0.001f) {
            return;
        }
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration((long) (Math.abs(target - fromP) * 130 + 70));
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                float t = (Float) anim.getAnimatedValue();
                float p = fromP + (target - fromP) * t;
                float al = fromA + (alpha - fromA) * t;
                if (right) {
                    rightP = p;
                    rightAlpha = al;
                } else {
                    leftP = p;
                    leftAlpha = al;
                }
                invalidate();
            }
        });
        active = a;
        a.start();
    }

    private float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float rad = h / 2f;
        float cy = h / 2f;

        rect.set(0, 0, w, h);
        fillPaint.setColor(getResources().getColor(R.color.card));
        canvas.drawRoundRect(rect, rad, rad, fillPaint);
        strokePaint.setColor(getResources().getColor(R.color.stroke));
        canvas.drawRoundRect(rect, rad, rad, strokePaint);

        if (busy && busyText != null) {
            textPaint.setColor(getResources().getColor(R.color.neon));
            textPaint.setTextSize(dp(12));
            textPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            canvas.drawText(busyText, w / 2f, cy + dp(4), textPaint);
            return;
        }

        float e = edge();
        float r = iconRadius();
        float t = travel();

        // 左侧图标（绿）从最左往中间滑；右侧图标（红）从最右往中间滑。
        float lx = e + leftP * t;
        float rx = w - e - rightP * t;

        // 拖动时在身后留一条铺满高度的彩色轨迹。
        if (leftP > 0.01f) {
            trailPaint.setColor(0x3322C55E);
            rect.set(0, 0, lx, h);
            canvas.drawRoundRect(rect, rad, rad, trailPaint);
        }
        if (rightP > 0.01f) {
            trailPaint.setColor(0x33EF4444);
            rect.set(rx, 0, w, h);
            canvas.drawRoundRect(rect, rad, rad, trailPaint);
        }

        if (leftAlpha > 0.01f) {
            iconPaint.setAlpha((int) (255 * leftAlpha));
            drawIcon(canvas, leftIcon, lx, cy, r, leftColor);
        }
        if (rightAlpha > 0.01f) {
            iconPaint.setAlpha((int) (255 * rightAlpha));
            drawIcon(canvas, rightIcon, rx, cy, r, rightColor);
        }
        iconPaint.setAlpha(255);
    }

    private void drawIcon(Canvas c, int type, float cx, float cy, float r, int color) {
        iconPaint.setColor(color);
        iconPaint.setStyle(Paint.Style.STROKE);
        // 铺满高度后半径更大，线宽按比例放大但封顶，避免糊成一团。
        float w = Math.max(dp(1.6f), Math.min(dp(3f), r * 0.14f));
        iconPaint.setStrokeWidth(w);
        // 画布缩放后，线宽会跟着放大，下面按 1 / SCALE 还原。
        final float SCALE = 0.82f;
        float ir = r * SCALE;
        c.save();
        c.translate(cx, cy);
        c.scale(SCALE, SCALE);
        iconPaint.setStrokeWidth(w / SCALE);
        drawIconAt(c, type, 0f, 0f, ir);
        c.restore();
    }

    private void drawIconAt(Canvas c, int type, float cx, float cy, float r) {
        switch (type) {
            case ICON_SNOW:
                drawSnow(c, cx, cy, r);
                break;
            case ICON_SUN:
                drawSun(c, cx, cy, r);
                break;
            case ICON_INSTALL:
                drawInstall(c, cx, cy, r);
                break;
            case ICON_CLIPBOARD:
                drawClipboard(c, cx, cy, r);
                break;
            case ICON_LOCK_OPEN:
                drawLock(c, cx, cy, r, true);
                break;
            case ICON_LOCK_CLOSED:
                drawLock(c, cx, cy, r, false);
                break;
            case ICON_WIFI:
                drawWifi(c, cx, cy, r, true);
                break;
            case ICON_WIFI_OFF:
                drawWifi(c, cx, cy, r, false);
                break;
            case ICON_UNINSTALL:
                drawTrash(c, cx, cy, r);
                break;
            default:
                drawTrash(c, cx, cy, r);
                break;
        }
    }

    /** 剪贴板：夹板 + 顶部夹子 + 两条内容线。 */
    private void drawClipboard(Canvas c, float cx, float cy, float r) {
        RectF board = new RectF(cx - r * 0.66f, cy - r * 0.78f,
                cx + r * 0.66f, cy + r * 0.84f);
        c.drawRoundRect(board, r * 0.16f, r * 0.16f, iconPaint);
        // 顶部夹子
        RectF clip = new RectF(cx - r * 0.30f, cy - r * 0.96f,
                cx + r * 0.30f, cy - r * 0.58f);
        c.drawRoundRect(clip, r * 0.12f, r * 0.12f, iconPaint);
        // 内容线
        c.drawLine(cx - r * 0.38f, cy - r * 0.20f, cx + r * 0.38f, cy - r * 0.20f, iconPaint);
        c.drawLine(cx - r * 0.38f, cy + r * 0.14f, cx + r * 0.38f, cy + r * 0.14f, iconPaint);
        c.drawLine(cx - r * 0.38f, cy + r * 0.48f, cx + r * 0.06f, cy + r * 0.48f, iconPaint);
    }

    /** 锁：锁体 + 锁梁，open 时梁向左上掀开。 */
    private void drawLock(Canvas c, float cx, float cy, float r, boolean open) {
        RectF body = new RectF(cx - r * 0.62f, cy - r * 0.06f,
                cx + r * 0.62f, cy + r * 0.88f);
        c.drawRoundRect(body, r * 0.14f, r * 0.14f, iconPaint);

        Path shackle = new Path();
        float top = cy - r * 0.58f;
        float sw = r * 0.62f;
        if (open) {
            // 掀开的梁：右腿仍插在锁体里，左腿向上抬起。
            shackle.moveTo(cx + sw, cy - r * 0.06f);
            shackle.lineTo(cx + sw, top + r * 0.16f);
            shackle.lineTo(cx - sw * 0.55f, top);
            shackle.lineTo(cx - sw * 0.72f, top - r * 0.16f);
        } else {
            // 闭合的梁：倒 U，两腿都插进锁体。
            shackle.moveTo(cx - sw, cy - r * 0.06f);
            shackle.lineTo(cx - sw, top + r * 0.30f);
            shackle.quadTo(cx, top - r * 0.38f, cx + sw, top + r * 0.30f);
            shackle.lineTo(cx + sw, cy - r * 0.06f);
        }
        c.drawPath(shackle, iconPaint);

        // 锁孔
        iconPaint.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy + r * 0.34f, r * 0.13f, iconPaint);
        iconPaint.setStyle(Paint.Style.STROKE);
    }

    /** 网络：三段向上张开的弧 + 圆点；off 时叠一道斜杠。 */
    private void drawWifi(Canvas c, float cx, float cy, float r, boolean on) {
        float baseY = cy + r * 0.58f;
        for (int i = 1; i <= 3; i++) {
            float rr = r * 0.44f * i;
            RectF arc = new RectF(cx - rr, baseY - rr, cx + rr, baseY + rr);
            // 从 225° 起顺时针 90°，即朝上的那段弧。
            c.drawArc(arc, 225f, 90f, false, iconPaint);
        }
        iconPaint.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, baseY - r * 0.04f, r * 0.14f, iconPaint);
        iconPaint.setStyle(Paint.Style.STROKE);
        if (!on) {
            c.drawLine(cx - r * 0.84f, cy - r * 0.84f,
                    cx + r * 0.84f, cy + r * 0.84f, iconPaint);
        }
    }

    /** 六轴雪花：主轴 + 中部两处分叉。 */
    private void drawSnow(Canvas c, float cx, float cy, float r) {
        for (int i = 0; i < 3; i++) {
            double rad = Math.toRadians(i * 60);
            float dx = (float) Math.cos(rad) * r;
            float dy = (float) Math.sin(rad) * r;
            c.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, iconPaint);
            for (int end = -1; end <= 1; end += 2) {
                float bx = cx + dx * 0.60f * end;
                float by = cy + dy * 0.60f * end;
                for (int s = -1; s <= 1; s += 2) {
                    double br = Math.toRadians(i * 60 + s * 42);
                    float tx = (float) Math.cos(br) * r * 0.32f;
                    float ty = (float) Math.sin(br) * r * 0.32f;
                    c.drawLine(bx, by, bx + tx * end, by + ty * end, iconPaint);
                }
            }
        }
    }

    /** 太阳：实心圆 + 八道光芒。 */
    private void drawSun(Canvas c, float cx, float cy, float r) {
        iconPaint.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, r * 0.42f, iconPaint);
        iconPaint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(i * 45);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            c.drawLine(cx + cos * r * 0.64f, cy + sin * r * 0.64f,
                    cx + cos * r * 1.02f, cy + sin * r * 1.02f, iconPaint);
        }
    }

    /** 安装：向下箭头 + 托盘，箭头头部实心三角。 */
    private void drawInstall(Canvas c, float cx, float cy, float r) {
        float mid = cy + r * 0.10f;
        float top = cy - r * 0.78f;
        float tip = mid + r * 0.34f;
        c.drawLine(cx, top, cx, mid, iconPaint);
        path.reset();
        path.moveTo(cx - r * 0.40f, mid);
        path.lineTo(cx + r * 0.40f, mid);
        path.lineTo(cx, tip);
        path.close();
        iconPaint.setStyle(Paint.Style.FILL);
        c.drawPath(path, iconPaint);
        iconPaint.setStyle(Paint.Style.STROKE);
        c.drawLine(cx - r * 0.66f, cy + r * 0.84f, cx + r * 0.66f, cy + r * 0.84f, iconPaint);
    }

    /** 垃圾箱：盖子 + 提手 + 桶身 + 两条竖线。 */
    private void drawTrash(Canvas c, float cx, float cy, float r) {
        float sw = iconPaint.getStrokeWidth();
        float top = cy - r * 0.72f;
        c.drawLine(cx - r * 0.80f, top, cx + r * 0.80f, top, iconPaint);
        c.drawLine(cx - r * 0.26f, top, cx - r * 0.26f, cy - r * 0.94f, iconPaint);
        c.drawLine(cx + r * 0.26f, top, cx + r * 0.26f, cy - r * 0.94f, iconPaint);
        c.drawLine(cx - r * 0.26f, cy - r * 0.94f, cx + r * 0.26f, cy - r * 0.94f, iconPaint);

        path.reset();
        path.moveTo(cx - r * 0.62f, top + r * 0.10f);
        path.lineTo(cx - r * 0.50f, cy + r * 0.92f);
        path.lineTo(cx + r * 0.50f, cy + r * 0.92f);
        path.lineTo(cx + r * 0.62f, top + r * 0.10f);
        c.drawPath(path, iconPaint);

        iconPaint.setStrokeWidth(sw * 0.82f);
        c.drawLine(cx - r * 0.22f, cy - r * 0.40f, cx - r * 0.18f, cy + r * 0.58f, iconPaint);
        c.drawLine(cx + r * 0.22f, cy - r * 0.40f, cx + r * 0.18f, cy + r * 0.58f, iconPaint);
        iconPaint.setStrokeWidth(sw);
    }
}
