package com.hachihi.cast;

import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * System overlay service that renders a transparent two-way drawing canvas
 * and a draggable floating toggle bubble/toolbar over any app (e.g. Chrome).
 */
public final class DrawOverlayService extends Service {
    static final String ACTION_SHOW = "com.hachihi.cast.OVERLAY_SHOW";
    static final String ACTION_HIDE = "com.hachihi.cast.OVERLAY_HIDE";
    static final String ACTION_TOGGLE = "com.hachihi.cast.OVERLAY_TOGGLE";
    static final String ACTION_TOGGLE_DRAW = "com.hachihi.cast.OVERLAY_TOGGLE_DRAW";
    static final String EXTRA_AUTO = "auto";
    static final String EXTRA_START_DRAWING = "start_drawing";

    private static final String[] COLORS = {
            "#EF4444", "#2563EB", "#10B981", "#F59E0B", "#F8FAFC"
    };
    private static final float[] WIDTHS = {0.004f, 0.009f, 0.018f};
    private static final int[] WIDTH_LABEL_RES = {
            R.string.draw_size_s, R.string.draw_size_m, R.string.draw_size_l
    };

    private static final int PILL_BG = Color.parseColor("#EA0F172A");
    private static final int PILL_BORDER = Color.parseColor("#47FFFFFF");
    private static final int ACCENT = Color.parseColor("#2563EB");
    private static final int ACCENT_SOFT = Color.parseColor("#4D2563EB");
    private static final int DANGER_SOFT = Color.parseColor("#33EF4444");
    private static final int DANGER_FG = Color.parseColor("#FCA5A5");

    static volatile boolean active = false;
    static volatile boolean drawingMode = false;
    static volatile boolean autoStarted = false;

    private WindowManager wm;
    private WindowManager.LayoutParams canvasParams;
    private WindowManager.LayoutParams bubbleParams;
    private WindowManager.LayoutParams toolbarParams;

    private DrawCanvasView canvasView;
    private FrameLayout bubbleView;
    private View bubbleDot;
    private ImageView bubbleIcon;
    private LinearLayout toolbarView;
    private ImageView toolbarPenIcon;
    private LinearLayout toolbarPenBtn;
    private LinearLayout toolbarEraserBtn;
    private ImageView toolbarEraserIcon;
    private TextView toolbarSizeBtn;
    private final FrameLayout[] swatches = new FrameLayout[COLORS.length];

    private String selectedColor = COLORS[0];
    private int selectedWidthIdx = 1;
    private boolean eraser;
    private int strokeCount;
    private boolean english;
    private float density = 1f;
    private int touchSlop;
    private boolean attached;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable syncLoop = new Runnable() {
        @Override public void run() {
            if (!attached) return;
            if (canvasView != null) canvasView.refreshIfNeeded();
            handler.postDelayed(this, 160);
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        density = getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        SharedPreferences prefs = getSharedPreferences("ui", MODE_PRIVATE);
        english = prefs.getBoolean("english", false);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_SHOW : intent.getAction();
        if (ACTION_HIDE.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_TOGGLE.equals(action) && active) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, str(R.string.draw_overlay_perm_missing), Toast.LENGTH_LONG).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        boolean auto = intent != null && intent.getBooleanExtra(EXTRA_AUTO, false);
        if (!attached) {
            autoStarted = auto;
            if (!attachWindows()) {
                stopSelf();
                return START_NOT_STICKY;
            }
        } else if (!auto) {
            autoStarted = false;
        }
        if (ACTION_TOGGLE_DRAW.equals(action)) {
            setDrawingMode(!drawingMode);
        } else if (intent != null && intent.getBooleanExtra(EXTRA_START_DRAWING, false)) {
            setDrawingMode(true);
        }
        return START_NOT_STICKY;
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!attached) return;
        clampBubblePosition();
        if (bubbleParams != null && bubbleView != null) {
            try { wm.updateViewLayout(bubbleView, bubbleParams); } catch (Exception ignored) {}
        }
        if (toolbarParams != null && toolbarView != null) {
            toolbarParams.width = toolbarWidth();
            try { wm.updateViewLayout(toolbarView, toolbarParams); } catch (Exception ignored) {}
        }
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(syncLoop);
        detachWindows();
        active = false;
        drawingMode = false;
        autoStarted = false;
        super.onDestroy();
    }

    private int dp(float v) { return Math.round(v * density); }

    private String str(int resId) { return getString(resId); }

    private int overlayType() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private Point screenSize() {
        Point p = new Point();
        if (wm != null) wm.getDefaultDisplay().getRealSize(p);
        if (p.x <= 0) p.x = getResources().getDisplayMetrics().widthPixels;
        if (p.y <= 0) p.y = getResources().getDisplayMetrics().heightPixels;
        return p;
    }

    private int toolbarWidth() {
        Point s = screenSize();
        return Math.max(dp(260), Math.min(s.x - dp(24), dp(520)));
    }

    private GradientDrawable roundRect(int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0 && strokeDp > 0) d.setStroke(Math.max(1, dp(strokeDp)), stroke);
        return d;
    }

    private Drawable tintedIcon(int resId, int color) {
        Drawable d = getDrawable(resId);
        if (d == null) return null;
        d = d.mutate();
        d.setTint(color);
        return d;
    }

    private boolean attachWindows() {
        if (wm == null) return false;
        Point size = screenSize();

        // 1. Transparent full-screen drawing canvas (matches MediaProjection frame 1:1)
        canvasView = new DrawCanvasView(this);
        canvasView.setBoardColor(Color.TRANSPARENT);
        canvasView.setBackgroundColor(Color.TRANSPARENT);
        canvasView.setBrush(selectedColor, WIDTHS[selectedWidthIdx], eraser);
        canvasView.setOnStrokeChangeListener(count -> {
            strokeCount = count;
            updateBubbleAppearance();
        });
        canvasView.forceRefresh();

        canvasParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        canvasParams.gravity = Gravity.TOP | Gravity.START;
        // Android 12+ blocks touches passing through TYPE_APPLICATION_OVERLAY windows with alpha > 0.8.
        canvasParams.alpha = 0.78f;
        if (Build.VERSION.SDK_INT >= 28) {
            canvasParams.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            canvasParams.setFitInsetsTypes(0);
        }

        // 2. Draggable floating toggle bubble (collapsed state)
        bubbleView = buildBubble();
        bubbleParams = new WindowManager.LayoutParams(
                dp(52), dp(52),
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = Math.max(dp(12), size.x - dp(64));
        bubbleParams.y = Math.max(dp(80), Math.round(size.y * 0.34f));

        // 3. Compact floating toolbar (shown when drawingMode == true)
        toolbarView = buildToolbar();
        toolbarView.setVisibility(View.GONE);
        toolbarParams = new WindowManager.LayoutParams(
                toolbarWidth(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        toolbarParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        toolbarParams.y = dp(64);

        try {
            wm.addView(canvasView, canvasParams);
            wm.addView(bubbleView, bubbleParams);
            wm.addView(toolbarView, toolbarParams);
        } catch (Exception e) {
            detachWindows();
            Toast.makeText(this, str(R.string.draw_overlay_perm_missing), Toast.LENGTH_LONG).show();
            return false;
        }

        attached = true;
        active = true;
        drawingMode = false;
        updateBubbleAppearance();
        refreshToolbarState();
        handler.removeCallbacks(syncLoop);
        handler.post(syncLoop);
        return true;
    }

    private void detachWindows() {
        attached = false;
        removeQuietly(toolbarView);
        removeQuietly(bubbleView);
        removeQuietly(canvasView);
        toolbarView = null;
        bubbleView = null;
        canvasView = null;
    }

    private void removeQuietly(View v) {
        if (v != null && wm != null) {
            try { wm.removeViewImmediate(v); } catch (Exception ignored) {}
        }
    }

    private FrameLayout buildBubble() {
        FrameLayout frame = new FrameLayout(this);
        frame.setContentDescription(str(R.string.cd_draw_overlay_toggle));
        frame.setElevation(dp(8));

        bubbleIcon = new ImageView(this);
        bubbleIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER);
        frame.addView(bubbleIcon, iconLp);

        bubbleDot = new View(this);
        bubbleDot.setBackground(roundRect(Color.parseColor("#38BDF8"), Color.parseColor("#0F172A"), 1.5f, 6));
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(11), dp(11), Gravity.TOP | Gravity.END);
        dotLp.topMargin = dp(6);
        dotLp.setMarginEnd(dp(6));
        bubbleDot.setVisibility(View.GONE);
        frame.addView(bubbleDot, dotLp);

        frame.setOnTouchListener(new View.OnTouchListener() {
            private float startX, startY;
            private int initX, initY;
            private boolean dragged;

            @Override public boolean onTouch(View v, MotionEvent e) {
                if (bubbleParams == null) return false;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = e.getRawX();
                        startY = e.getRawY();
                        initX = bubbleParams.x;
                        initY = bubbleParams.y;
                        dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - startX;
                        float dy = e.getRawY() - startY;
                        if (!dragged && (dx * dx + dy * dy > touchSlop * touchSlop)) {
                            dragged = true;
                        }
                        if (dragged) {
                            bubbleParams.x = initX + Math.round(dx);
                            bubbleParams.y = initY + Math.round(dy);
                            clampBubblePosition();
                            try { wm.updateViewLayout(bubbleView, bubbleParams); }
                            catch (Exception ignored) {}
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!dragged) {
                            v.performClick();
                            setDrawingMode(!drawingMode);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        return frame;
    }

    private void clampBubblePosition() {
        if (bubbleParams == null) return;
        Point s = screenSize();
        int maxX = Math.max(0, s.x - dp(56));
        int maxY = Math.max(dp(24), s.y - dp(96));
        bubbleParams.x = Math.max(dp(4), Math.min(maxX, bubbleParams.x));
        bubbleParams.y = Math.max(dp(24), Math.min(maxY, bubbleParams.y));
    }

    private LinearLayout buildToolbar() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(roundRect(PILL_BG, PILL_BORDER, 1.2f, 20));
        outer.setPadding(dp(6), dp(4), dp(6), dp(4));
        outer.setElevation(dp(12));

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        // Explicit 1-tap toggle OFF (returns touch to Chrome/underlying app)
        LinearLayout doneBtn = iconBtn(R.drawable.ic_check, str(R.string.cd_draw_overlay_done), v -> setDrawingMode(false));
        doneBtn.setBackground(roundRect(Color.parseColor("#2E10B981"), Color.parseColor("#8010B981"), 1f, 14));
        ((ImageView) doneBtn.getChildAt(0)).setImageDrawable(tintedIcon(R.drawable.ic_check, Color.parseColor("#6EE7B7")));
        row.addView(doneBtn, btnLp(4));

        // Pen mode
        toolbarPenBtn = iconBtn(R.drawable.ic_brush, str(R.string.draw_tool_pen), v -> {
            eraser = false;
            refreshToolbarState();
        });
        toolbarPenIcon = (ImageView) toolbarPenBtn.getChildAt(0);
        row.addView(toolbarPenBtn, btnLp(2));

        // Eraser toggle
        toolbarEraserBtn = iconBtn(R.drawable.ic_eraser, str(R.string.draw_tool_eraser), v -> {
            eraser = !eraser;
            refreshToolbarState();
        });
        toolbarEraserIcon = (ImageView) toolbarEraserBtn.getChildAt(0);
        row.addView(toolbarEraserBtn, btnLp(4));

        // 5 Color swatches (48dp touch targets)
        for (int i = 0; i < COLORS.length; i++) {
            final int idx = i;
            FrameLayout holder = new FrameLayout(this);
            holder.setMinimumWidth(dp(48));
            holder.setMinimumHeight(dp(48));
            holder.setClickable(true);
            holder.setContentDescription(str(R.string.cd_draw_color) + " " + COLORS[i]);
            View dot = new View(this);
            FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER);
            holder.addView(dot, dotLp);
            holder.setOnClickListener(v -> {
                selectedColor = COLORS[idx];
                eraser = false;
                refreshToolbarState();
            });
            swatches[i] = holder;
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(48), dp(48));
            row.addView(holder, swLp);
        }

        // Width cycle button
        toolbarSizeBtn = new TextView(this);
        toolbarSizeBtn.setTextSize(12);
        toolbarSizeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        toolbarSizeBtn.setTextColor(Color.WHITE);
        toolbarSizeBtn.setGravity(Gravity.CENTER);
        toolbarSizeBtn.setMinimumWidth(dp(50));
        toolbarSizeBtn.setMinimumHeight(dp(48));
        toolbarSizeBtn.setPadding(dp(8), 0, dp(8), 0);
        toolbarSizeBtn.setClickable(true);
        toolbarSizeBtn.setContentDescription(str(R.string.cd_draw_overlay_size));
        toolbarSizeBtn.setBackground(roundRect(Color.parseColor("#24FFFFFF"), 0, 0, 12));
        toolbarSizeBtn.setOnClickListener(v -> {
            selectedWidthIdx = (selectedWidthIdx + 1) % WIDTHS.length;
            refreshToolbarState();
        });
        LinearLayout.LayoutParams szLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(48));
        szLp.setMarginStart(dp(4));
        szLp.setMarginEnd(dp(4));
        row.addView(toolbarSizeBtn, szLp);

        // Undo
        LinearLayout undoBtn = iconBtn(R.drawable.ic_undo, str(R.string.draw_undo), v -> {
            DrawStore.SHARED.undo("phone");
            if (canvasView != null) canvasView.forceRefresh();
        });
        row.addView(undoBtn, btnLp(2));

        // Clear all
        LinearLayout clearBtn = iconBtn(R.drawable.ic_delete, str(R.string.draw_clear), v -> {
            DrawStore.SHARED.clear();
            if (canvasView != null) canvasView.forceRefresh();
        });
        row.addView(clearBtn, btnLp(2));

        // Hide overlay completely
        LinearLayout closeBtn = iconBtn(R.drawable.ic_close, str(R.string.cd_draw_overlay_close), v -> stopSelf());
        closeBtn.setBackground(roundRect(DANGER_SOFT, 0, 0, 14));
        ((ImageView) closeBtn.getChildAt(0)).setImageDrawable(tintedIcon(R.drawable.ic_close, DANGER_FG));
        row.addView(closeBtn, btnLp(0));

        scroll.addView(row);
        outer.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return outer;
    }

    private LinearLayout.LayoutParams btnLp(int endMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(48), dp(48));
        if (endMarginDp > 0) lp.setMarginEnd(dp(endMarginDp));
        return lp;
    }

    private LinearLayout iconBtn(int iconRes, String cd, View.OnClickListener click) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER);
        box.setClickable(true);
        box.setContentDescription(cd);
        box.setBackground(roundRect(Color.TRANSPARENT, 0, 0, 14));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(tintedIcon(iconRes, Color.WHITE));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(iv, new LinearLayout.LayoutParams(dp(20), dp(20)));
        box.setOnClickListener(click);
        return box;
    }

    private void setDrawingMode(boolean enabled) {
        if (!attached || canvasView == null || canvasParams == null) return;
        drawingMode = enabled;
        if (enabled) {
            canvasParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            canvasParams.alpha = 1.0f;
            canvasView.setClickable(true);
            canvasView.setShowDrawBorder(true, ACCENT);
        } else {
            canvasParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            canvasParams.alpha = 0.78f;
            canvasView.setClickable(false);
            canvasView.setShowDrawBorder(false, ACCENT);
        }
        try { wm.updateViewLayout(canvasView, canvasParams); } catch (Exception ignored) {}

        if (bubbleView != null) {
            bubbleView.setVisibility(enabled ? View.GONE : View.VISIBLE);
        }
        if (toolbarView != null) {
            toolbarView.setVisibility(enabled ? View.VISIBLE : View.GONE);
        }
        updateBubbleAppearance();
        refreshToolbarState();
    }

    private void updateBubbleAppearance() {
        if (bubbleView == null || bubbleIcon == null || bubbleDot == null) return;
        int bg = drawingMode ? ACCENT : PILL_BG;
        int stroke = drawingMode ? Color.WHITE : PILL_BORDER;
        bubbleView.setBackground(roundRect(bg, stroke, 1.5f, 26));
        bubbleIcon.setImageDrawable(tintedIcon(R.drawable.ic_brush, Color.WHITE));
        bubbleDot.setVisibility(!drawingMode && strokeCount > 0 ? View.VISIBLE : View.GONE);
    }

    private void refreshToolbarState() {
        if (toolbarPenBtn != null && toolbarPenIcon != null) {
            toolbarPenBtn.setBackground(roundRect(!eraser ? ACCENT : Color.TRANSPARENT, 0, 0, 14));
            toolbarPenIcon.setImageDrawable(tintedIcon(R.drawable.ic_brush, Color.WHITE));
        }
        if (toolbarEraserBtn != null && toolbarEraserIcon != null) {
            toolbarEraserBtn.setBackground(roundRect(eraser ? ACCENT : Color.TRANSPARENT, 0, 0, 14));
            toolbarEraserIcon.setImageDrawable(tintedIcon(R.drawable.ic_eraser, Color.WHITE));
        }
        for (int i = 0; i < COLORS.length; i++) {
            FrameLayout holder = swatches[i];
            if (holder == null) continue;
            boolean activeSwatch = !eraser && COLORS[i].equalsIgnoreCase(selectedColor);
            holder.setBackground(roundRect(
                    activeSwatch ? ACCENT_SOFT : Color.TRANSPARENT,
                    activeSwatch ? Color.WHITE : 0,
                    activeSwatch ? 1.5f : 0, 22));
            View dot = holder.getChildAt(0);
            dot.setBackground(roundRect(
                    Color.parseColor(COLORS[i]),
                    Color.parseColor("#80FFFFFF"), 1f, 12));
        }
        if (toolbarSizeBtn != null) {
            toolbarSizeBtn.setText(str(WIDTH_LABEL_RES[selectedWidthIdx]));
        }
        if (canvasView != null) {
            canvasView.setBrush(selectedColor, WIDTHS[selectedWidthIdx], eraser);
        }
    }
}
