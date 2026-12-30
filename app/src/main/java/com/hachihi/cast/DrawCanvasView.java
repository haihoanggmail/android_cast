package com.hachihi.cast;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** Smooth two-way drawing surface rendering normalized strokes synced through DrawStore. */
final class DrawCanvasView extends View {
    interface OnStrokeChangeListener {
        void onStrokesChanged(int count);
    }

    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint erasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final List<Float> activePoints = new ArrayList<>();

    private String currentColor = "#EF4444";
    private float currentWidth = 0.008f;
    private boolean eraserMode;
    private boolean drawing;
    private int boardColor = Color.WHITE;
    private boolean showDrawBorder;
    private int drawBorderColor = Color.parseColor("#2563EB");
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long lastVersion = -1;
    private List<DrawStore.Stroke> cachedStrokes = new ArrayList<>();
    private OnStrokeChangeListener listener;

    DrawCanvasView(Context context) {
        super(context);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        erasePaint.setStyle(Paint.Style.STROKE);
        erasePaint.setStrokeCap(Paint.Cap.ROUND);
        erasePaint.setStrokeJoin(Paint.Join.ROUND);
        erasePaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));

        borderPaint.setStyle(Paint.Style.STROKE);
        float density = context.getResources().getDisplayMetrics().density;
        borderPaint.setStrokeWidth(Math.max(3f, 3.5f * density));

        setFocusable(false);
        setClickable(true);
    }

    void setOnStrokeChangeListener(OnStrokeChangeListener l) {
        this.listener = l;
    }

    void setBoardColor(int color) {
        this.boardColor = color;
        invalidate();
    }

    void setShowDrawBorder(boolean show, int color) {
        this.showDrawBorder = show;
        this.drawBorderColor = color;
        invalidate();
    }

    void setBrush(String color, float widthNorm, boolean eraser) {
        this.currentColor = color;
        this.currentWidth = widthNorm;
        this.eraserMode = eraser;
    }

    boolean refreshIfNeeded() {
        long ver = DrawStore.SHARED.version();
        if (ver == lastVersion) return false;
        DrawStore.Snapshot snap = DrawStore.SHARED.snapshot();
        lastVersion = snap.version;
        cachedStrokes = snap.strokes;
        if (listener != null) listener.onStrokesChanged(cachedStrokes.size());
        invalidate();
        return true;
    }

    void forceRefresh() {
        lastVersion = -1;
        refreshIfNeeded();
    }

    private void drawPoints(Canvas canvas, float[] pts, int w, int h,
                            String colorHex, float widthNorm, boolean eraser) {
        if (pts == null || pts.length < 2) return;
        float shortSide = Math.max(1f, Math.min(w, h));
        Paint p = eraser ? erasePaint : strokePaint;
        p.setStrokeWidth(Math.max(2f, widthNorm * shortSide * (eraser ? 2.6f : 1f)));
        if (!eraser) {
            try {
                p.setColor(Color.parseColor(colorHex));
            } catch (IllegalArgumentException e) {
                p.setColor(Color.RED);
            }
        }
        if (pts.length == 2) {
            canvas.drawPoint(pts[0] * w, pts[1] * h, p);
            return;
        }
        path.reset();
        float x0 = pts[0] * w;
        float y0 = pts[1] * h;
        path.moveTo(x0, y0);
        for (int i = 2; i < pts.length; i += 2) {
            float x = pts[i] * w;
            float y = pts[i + 1] * h;
            float mx = (x0 + x) * 0.5f;
            float my = (y0 + y) * 0.5f;
            path.quadTo(x0, y0, mx, my);
            x0 = x;
            y0 = y;
        }
        path.lineTo(x0, y0);
        canvas.drawPath(path, p);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (boardColor != Color.TRANSPARENT) {
            canvas.drawColor(boardColor);
        }
        if (w <= 0 || h <= 0) return;

        boolean hasActive = drawing && activePoints.size() >= 2;
        if (!cachedStrokes.isEmpty() || hasActive) {
            int layer = canvas.saveLayer(0, 0, w, h, null);
            for (DrawStore.Stroke s : cachedStrokes) {
                drawPoints(canvas, s.points, w, h, s.color, s.width, s.eraser);
            }
            if (hasActive) {
                float[] arr = new float[activePoints.size()];
                for (int i = 0; i < arr.length; i++) arr[i] = activePoints.get(i);
                drawPoints(canvas, arr, w, h, currentColor, currentWidth, eraserMode);
            }
            canvas.restoreToCount(layer);
        }

        if (showDrawBorder) {
            borderPaint.setColor(drawBorderColor);
            float inset = borderPaint.getStrokeWidth() * 0.5f;
            canvas.drawRect(inset, inset, w - inset, h - inset, borderPaint);
        }
    }

    private void appendPoint(float rawX, float rawY) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float nx = DrawStore.clamp01(rawX / w);
        float ny = DrawStore.clamp01(rawY / h);
        int size = activePoints.size();
        if (size >= 2) {
            float dx = nx - activePoints.get(size - 2);
            float dy = ny - activePoints.get(size - 1);
            if (dx * dx + dy * dy < 0.000015f) return;
        }
        if (size >= DrawStore.MAX_POINTS * 2) return;
        activePoints.add(nx);
        activePoints.add(ny);
    }

    private void commitActiveStroke() {
        if (activePoints.size() < 2) {
            activePoints.clear();
            drawing = false;
            invalidate();
            return;
        }
        float[] pts = new float[activePoints.size()];
        for (int i = 0; i < pts.length; i++) pts[i] = activePoints.get(i);
        activePoints.clear();
        drawing = false;
        DrawStore.SHARED.addStroke(currentColor, currentWidth, eraserMode, "phone", pts);
        forceRefresh();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                activePoints.clear();
                drawing = true;
                appendPoint(event.getX(), event.getY());
                if (listener != null) listener.onStrokesChanged(cachedStrokes.size() + 1);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!drawing) return false;
                for (int i = 0; i < event.getHistorySize(); i++) {
                    appendPoint(event.getHistoricalX(i), event.getHistoricalY(i));
                }
                appendPoint(event.getX(), event.getY());
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                if (!drawing) return false;
                appendPoint(event.getX(), event.getY());
                commitActiveStroke();
                return true;
            case MotionEvent.ACTION_CANCEL:
                activePoints.clear();
                drawing = false;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
