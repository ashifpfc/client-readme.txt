package com.ashif.pendant;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.util.AttributeSet;
import android.view.Choreographer;
import android.view.View;

import java.io.File;

/**
 * Draws the hanging pendant: a short thread from the pivot point and a badge
 * underneath it, either a text pill or a cropped picture.
 *
 * The badge swings like a real pendulum. Side-to-side phone movement is read
 * from the accelerometer and fed into a damped pendulum equation, so the badge
 * leans, overshoots and settles instead of snapping to a new position.
 */
public class PendantView extends View implements SensorEventListener, Choreographer.FrameCallback {

    /** Hard limit on the swing so the badge can never leave its window. */
    private static final float MAX_SWING_DEG = 30f;
    private static final float GRAVITY = 9.81f;

    private final Paint stringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cameraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect textBounds = new Rect();
    private final Matrix shaderMatrix = new Matrix();

    private float density = 3f;

    // Settings, refreshed by reload()
    private int mode = Prefs.MODE_TEXT;
    private String label = "";
    private int imgShape = Prefs.SHAPE_CIRCLE;
    private boolean showBorder = true;
    private int swayMode = Prefs.SWAY_MOTION;
    private float sensitivity = 1f;
    private float scale = 1f;
    private float stringLenDp = 14f;
    private float stringLenPx = 0f;
    private float badgeW = 0f;
    private float badgeH = 0f;

    private Bitmap bitmap;
    private BitmapShader shader;

    // Pendulum state
    private float angleRad = 0f;
    private float velRad = 0f;
    private float targetRad = 0f;
    private float filteredAx = 0f;
    private float idleTime = 0f;
    private long lastFrameNanos = 0L;

    private boolean previewMode = false;
    private boolean paused = false;
    private boolean loopRunning = false;
    private SensorManager sensorManager;
    private Sensor accelerometer;

    public PendantView(Context context) {
        super(context);
        init();
    }

    public PendantView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        stringPaint.setStyle(Paint.Style.STROKE);
        stringPaint.setStrokeCap(Paint.Cap.ROUND);
        borderPaint.setStyle(Paint.Style.STROKE);
        textPaint.setTextAlign(Paint.Align.LEFT);
        cameraPaint.setColor(0xFF05070A);
        sensorManager = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        reload();
    }

    public void setPreviewMode(boolean preview) {
        this.previewMode = preview;
        requestLayout();
        invalidate();
    }

    private float dp(float v) {
        return v * density;
    }

    /** Re-reads every setting and the picture from disk, then re-measures. */
    public void reload() {
        Context c = getContext();
        mode = Prefs.mode(c);
        label = Prefs.name(c).trim();
        imgShape = Prefs.imgShape(c);
        showBorder = Prefs.border(c);
        swayMode = Prefs.sway(c);
        sensitivity = Prefs.sensitivity(c) / 100f;
        scale = Prefs.scalePercent(c) / 100f;
        stringLenDp = Prefs.stringLen(c);

        stringPaint.setColor(Prefs.stringColor(c));
        stringPaint.setStrokeWidth(Math.max(1f, dp(0.9f) * scale));
        knotPaint.setColor(Prefs.stringColor(c));

        int pill = Prefs.pillColor(c);
        int alpha = Prefs.pillAlpha(c);
        pillPaint.setColor(Color.argb(alpha,
                Color.red(pill), Color.green(pill), Color.blue(pill)));

        shadowPaint.setColor(Color.argb(Math.min(70, alpha / 3), 0, 0, 0));
        borderPaint.setColor(0x4DFFFFFF);
        borderPaint.setStrokeWidth(Math.max(1f, dp(0.8f) * scale));

        textPaint.setColor(Prefs.textColor(c));
        textPaint.setTypeface(typefaceFor(Prefs.font(c)));
        textPaint.setTextSize(dp(Prefs.textSize(c)) * scale);

        loadBitmap();
        requestLayout();
        invalidate();
        syncLoopState();
    }

    private static Typeface typefaceFor(int index) {
        switch (index) {
            case 0:
                return Typeface.create("sans-serif", Typeface.NORMAL);
            case 1:
                return Typeface.create("sans-serif", Typeface.BOLD);
            case 2:
                return Typeface.create("sans-serif-medium", Typeface.NORMAL);
            case 3:
                return Typeface.create("sans-serif-light", Typeface.NORMAL);
            case 4:
                return Typeface.create("sans-serif-condensed", Typeface.BOLD);
            case 5:
                return Typeface.create("serif", Typeface.NORMAL);
            case 6:
                return Typeface.create("serif", Typeface.BOLD);
            case 7:
                return Typeface.create("monospace", Typeface.BOLD);
            case 8:
                return Typeface.create("casual", Typeface.NORMAL);
            case 9:
                return Typeface.create("sans-serif", Typeface.BOLD_ITALIC);
            default:
                return Typeface.create("sans-serif", Typeface.BOLD);
        }
    }

    private void loadBitmap() {
        Bitmap old = bitmap;
        bitmap = null;
        shader = null;
        imagePaint.setShader(null);
        File f = new File(getContext().getFilesDir(), Prefs.IMAGE_FILE);
        if (f.exists()) {
            try {
                Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (b != null) {
                    bitmap = b;
                    shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                    imagePaint.setShader(shader);
                }
            } catch (Throwable ignored) {
                // A damaged file simply means no picture; the text badge is used instead.
            }
        }
        if (old != null && old != bitmap) {
            old.recycle();
        }
    }

    private boolean usingImage() {
        return mode == Prefs.MODE_IMAGE && bitmap != null;
    }

    private void measureContent() {
        stringLenPx = dp(stringLenDp) * scale;
        if (usingImage()) {
            badgeH = dp(Prefs.imgSize(getContext())) * scale;
            badgeW = imgShape == Prefs.SHAPE_PILL ? badgeH * 1.75f : badgeH;
        } else {
            String t = label.isEmpty() ? "Your Name" : label;
            textPaint.getTextBounds(t, 0, t.length(), textBounds);
            float padH = dp(9f) * scale;
            float padV = dp(4.5f) * scale;
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            badgeW = textPaint.measureText(t) + padH * 2f;
            badgeH = Math.max(dp(16f) * scale, (fm.descent - fm.ascent) + padV * 2f);
        }
    }

    private float pivotTop() {
        // In the settings preview a small dark circle stands in for the camera,
        // so the pivot sits a little lower to leave room for it.
        return previewMode ? dp(15f) : 0f;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        measureContent();
        float swingRoom = (stringLenPx + badgeH)
                * (float) Math.sin(Math.toRadians(MAX_SWING_DEG));
        float pad = dp(3f) * scale;
        int w = (int) Math.ceil(badgeW + swingRoom * 2f + pad * 2f);
        int h = (int) Math.ceil(pivotTop() + stringLenPx + badgeH + dp(3f) * scale + pad);
        setMeasuredDimension(Math.max(w, (int) dp(24f)), Math.max(h, (int) dp(18f)));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float pivotY = pivotTop();

        if (previewMode) {
            canvas.drawCircle(cx, dp(6.5f), dp(5.5f), cameraPaint);
        }

        float deg = (float) Math.toDegrees(angleRad);
        canvas.save();
        canvas.rotate(deg, cx, pivotY);

        // Thread
        canvas.drawLine(cx, pivotY, cx, pivotY + stringLenPx, stringPaint);
        // Tiny knot where the thread meets the camera edge
        canvas.drawCircle(cx, pivotY, Math.max(1f, dp(1.3f) * scale), knotPaint);

        float top = pivotY + stringLenPx;
        float left = cx - badgeW / 2f;
        float right = cx + badgeW / 2f;
        float bottom = top + badgeH;
        // Both the circle crop and the pill use a fully rounded end.
        float radius = badgeH / 2f;

        // Soft drop under the badge for a little depth
        float drop = dp(1.4f) * scale;
        canvas.drawRoundRect(left, top + drop, right, bottom + drop, radius, radius, shadowPaint);

        if (usingImage()) {
            float sc = Math.max(badgeW / bitmap.getWidth(), badgeH / bitmap.getHeight());
            shaderMatrix.reset();
            shaderMatrix.setScale(sc, sc);
            shaderMatrix.postTranslate(
                    cx - bitmap.getWidth() * sc / 2f,
                    top + badgeH / 2f - bitmap.getHeight() * sc / 2f);
            if (shader != null) {
                shader.setLocalMatrix(shaderMatrix);
            }
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, imagePaint);
        } else {
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, pillPaint);
            String t = label.isEmpty() ? "Your Name" : label;
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = top + badgeH / 2f - (fm.ascent + fm.descent) / 2f;
            float textX = cx - textPaint.measureText(t) / 2f;
            canvas.drawText(t, textX, baseline, textPaint);
        }

        if (showBorder) {
            float inset = borderPaint.getStrokeWidth() / 2f;
            canvas.drawRoundRect(left + inset, top + inset, right - inset, bottom - inset,
                    radius, radius, borderPaint);
        }

        canvas.restore();
    }

    // ------------------------------------------------------------------
    // Movement
    // ------------------------------------------------------------------

    public void setPaused(boolean p) {
        paused = p;
        syncLoopState();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncLoopState();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopLoop();
        super.onDetachedFromWindow();
    }

    private void syncLoopState() {
        boolean wanted = isAttachedToWindow() && !paused && swayMode != Prefs.SWAY_OFF;
        if (wanted) {
            startLoop();
        } else {
            stopLoop();
            if (swayMode == Prefs.SWAY_OFF) {
                angleRad = 0f;
                velRad = 0f;
                invalidate();
            }
        }
    }

    private void startLoop() {
        if (loopRunning) {
            return;
        }
        loopRunning = true;
        lastFrameNanos = 0L;
        if (swayMode == Prefs.SWAY_MOTION && sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void stopLoop() {
        if (!loopRunning) {
            return;
        }
        loopRunning = false;
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!loopRunning) {
            return;
        }
        float dt;
        if (lastFrameNanos == 0L) {
            dt = 1f / 60f;
        } else {
            dt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f;
        }
        lastFrameNanos = frameTimeNanos;
        if (dt > 0.05f) {
            dt = 0.05f;
        }
        if (dt < 0f) {
            dt = 0f;
        }

        float before = angleRad;
        step(dt);
        if (Math.abs(angleRad - before) > 0.00015f) {
            invalidate();
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void step(float dt) {
        idleTime += dt;

        if (swayMode == Prefs.SWAY_IDLE) {
            // A slow, even sway with no sensor involved.
            float amp = (float) Math.toRadians(3.2f * sensitivity);
            angleRad = amp * (float) Math.sin(2.0 * Math.PI * idleTime / 4.2);
            velRad = 0f;
            return;
        }

        // Natural frequency: a longer thread swings more slowly, the way a real one does.
        float lengthMetres = 0.085f + stringLenDp * 0.0042f;
        float w0 = (float) Math.sqrt(GRAVITY / lengthMetres);
        float zeta = 0.11f;

        // A whisper of life so it is never perfectly frozen.
        float breath = (float) Math.toRadians(0.45f) * (float) Math.sin(2.0 * Math.PI * idleTime / 5.6);
        float target = targetRad + breath;

        int steps = 2;
        float h = dt / steps;
        for (int i = 0; i < steps; i++) {
            float acc = (float) (-w0 * w0 * Math.sin(angleRad - target)) - 2f * zeta * w0 * velRad;
            velRad += acc * h;
            angleRad += velRad * h;
        }

        float limit = (float) Math.toRadians(MAX_SWING_DEG);
        if (angleRad > limit) {
            angleRad = limit;
            velRad = -Math.abs(velRad) * 0.35f;
        } else if (angleRad < -limit) {
            angleRad = -limit;
            velRad = Math.abs(velRad) * 0.35f;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) {
            return;
        }
        // A light filter: steady tilt gets through, and so does a quick shake.
        filteredAx += 0.25f * (event.values[0] - filteredAx);
        float ratio = filteredAx / GRAVITY;
        if (ratio > 1f) {
            ratio = 1f;
        } else if (ratio < -1f) {
            ratio = -1f;
        }
        float t = (float) Math.asin(ratio) * sensitivity;
        float limit = (float) Math.toRadians(25f);
        if (t > limit) {
            t = limit;
        } else if (t < -limit) {
            t = -limit;
        }
        targetRad = t;
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not needed.
    }

    /** True when this phone can actually drive the motion mode. */
    public boolean hasMotionSensor() {
        return accelerometer != null;
    }
}
