package com.hachihi.cast;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full-screen two-way drawing board with pen/eraser/color/width/undo/clear toolbar. */
public final class DrawActivity extends Activity {
    private static final String[] COLORS = {
            "#EF4444", "#2563EB", "#10B981", "#F59E0B", "#111827"
    };
    private static final float[] WIDTHS = {0.004f, 0.009f, 0.018f};

    private UiTheme ui;
    private DrawCanvasView canvasView;
    private TextView statusPill, emptyHint;
    private SharedPreferences prefs;

    private String selectedColor = COLORS[0];
    private int selectedWidthIdx = 1;
    private boolean eraser;
    private boolean darkBoard;

    private final ListHolder buttons = new ListHolder();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable syncLoop = new Runnable() {
        @Override public void run() {
            if (canvasView != null) canvasView.refreshIfNeeded();
            updateStatus();
            handler.postDelayed(this, 250);
        }
    };

    private static final class ListHolder {
        LinearLayout penBtn, eraserBtn;
        final TextView[] sizeBtns = new TextView[3];
        final FrameLayout[] swatches = new FrameLayout[COLORS.length];
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("ui", MODE_PRIVATE);
        ThemeMode mode = ThemeMode.fromKey(
                prefs.getString("theme_mode", null), prefs.getBoolean("dark", false));
        boolean english = prefs.getBoolean("english", false);
        ui = new UiTheme(this, mode, english);
        darkBoard = prefs.getBoolean("draw_dark_board", ui.dark);
        if (darkBoard && "#111827".equals(selectedColor)) selectedColor = "#F8FAFC";
        applySystemBars();
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        if (canvasView != null) canvasView.forceRefresh();
        handler.removeCallbacks(syncLoop);
        handler.post(syncLoop);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(syncLoop);
        super.onPause();
    }

    private void applySystemBars() {
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(ui.bg));
        window.setStatusBarColor(ui.bg);
        window.setNavigationBarColor(ui.navBg);
        View decor = window.getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController c = decor.getWindowInsetsController();
            if (c != null) {
                int light = ui.dark ? 0
                        : (WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                c.setSystemBarsAppearance(light,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (!ui.dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    private void build() {
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(ui.bg);

        // Top bar
        LinearLayout top = ui.row();
        top.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        top.setBackgroundColor(ui.bg);

        LinearLayout backBtn = ui.headerIconButton(
                R.drawable.ic_back, ui.str(R.string.cd_draw_back), v -> finish());
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48));
        backLp.setMarginEnd(ui.dp(10));
        top.addView(backBtn, backLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.addView(ui.text(ui.str(R.string.draw_title), 17, ui.fg, true));
        statusPill = ui.text("", 12, ui.muted, false);
        titleCol.addView(statusPill);
        top.addView(titleCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout boardThemeBtn = ui.headerIconButton(
                darkBoard ? R.drawable.ic_sun : R.drawable.ic_moon,
                ui.str(R.string.draw_board_theme),
                v -> {
                    darkBoard = !darkBoard;
                    prefs.edit().putBoolean("draw_dark_board", darkBoard).apply();
                    if (darkBoard && "#111827".equals(selectedColor)) selectedColor = "#F8FAFC";
                    else if (!darkBoard && "#F8FAFC".equals(selectedColor)) selectedColor = "#111827";
                    updateBoardColor();
                    refreshToolbarState();
                    ImageView iv = (ImageView) ((LinearLayout) v).getChildAt(0);
                    iv.setImageDrawable(ui.icon(
                            darkBoard ? R.drawable.ic_sun : R.drawable.ic_moon, ui.fg, 20));
                });
        top.addView(boardThemeBtn, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        shell.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Framed drawing canvas
        FrameLayout stage = new FrameLayout(this);
        stage.setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(8));
        FrameLayout cardFrame = new FrameLayout(this);
        cardFrame.setBackground(ui.rounded(darkBoard ? Color.parseColor("#0F172A") : Color.WHITE,
                ui.border, 1.5f, 16));
        cardFrame.setClipToOutline(true);

        canvasView = new DrawCanvasView(this);
        canvasView.setOnStrokeChangeListener(count -> {
            if (emptyHint != null) emptyHint.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
        });
        updateBoardColor();
        cardFrame.addView(canvasView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        emptyHint = ui.text(ui.str(R.string.draw_empty_hint), 14, ui.muted, false);
        emptyHint.setGravity(Gravity.CENTER);
        emptyHint.setPadding(ui.dp(24), ui.dp(12), ui.dp(24), ui.dp(12));
        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        cardFrame.addView(emptyHint, hintLp);

        stage.addView(cardFrame, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        shell.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom pen toolbar
        LinearLayout toolbarShell = buildToolbar();
        shell.addView(toolbarShell, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        shell.setOnApplyWindowInsetsListener((v, insets) -> {
            int left, topIn, right, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = sys.left;
                topIn = sys.top;
                right = sys.right;
                bottom = sys.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                topIn = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            top.setPadding(ui.dp(12) + left, ui.dp(8) + topIn, ui.dp(12) + right, ui.dp(8));
            stage.setPadding(ui.dp(10) + left, ui.dp(4), ui.dp(10) + right, ui.dp(8));
            toolbarShell.setPadding(ui.dp(10) + left, ui.dp(8), ui.dp(10) + right, ui.dp(10) + bottom);
            return insets;
        });

        setContentView(shell);
        shell.requestApplyInsets();
        refreshToolbarState();
        updateStatus();
    }

    private void updateBoardColor() {
        int bg = darkBoard ? Color.parseColor("#0F172A") : Color.WHITE;
        if (canvasView != null) canvasView.setBoardColor(bg);
        if (emptyHint != null) {
            emptyHint.setTextColor(darkBoard ? Color.parseColor("#CBD5E1") : Color.parseColor("#475569"));
        }
    }

    private LinearLayout buildToolbar() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(ui.navBg);

        View topDiv = ui.divider();
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, ui.dp(1)));
        divLp.bottomMargin = ui.dp(8);
        outer.addView(topDiv, divLp);

        // Row 1: Pen | Eraser | Fine | Medium | Bold
        HorizontalScrollView row1Scroll = new HorizontalScrollView(this);
        row1Scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row1 = ui.row();

        buttons.penBtn = toolChip(R.drawable.ic_brush, ui.str(R.string.draw_tool_pen), v -> {
            eraser = false;
            refreshToolbarState();
        });
        buttons.eraserBtn = toolChip(R.drawable.ic_eraser, ui.str(R.string.draw_tool_eraser), v -> {
            eraser = true;
            refreshToolbarState();
        });
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chipLp.setMarginEnd(ui.dp(6));
        row1.addView(buttons.penBtn, chipLp);

        LinearLayout.LayoutParams eraserLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        eraserLp.setMarginEnd(ui.dp(10));
        row1.addView(buttons.eraserBtn, eraserLp);

        int[] sizeLabels = {R.string.draw_size_s, R.string.draw_size_m, R.string.draw_size_l};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView sz = ui.text(ui.str(sizeLabels[i]), 13, ui.fg, true);
            sz.setGravity(Gravity.CENTER);
            sz.setMinWidth(ui.dp(52));
            sz.setMinHeight(ui.dp(48));
            sz.setPadding(ui.dp(12), 0, ui.dp(12), 0);
            sz.setClickable(true);
            sz.setFocusable(true);
            sz.setOnClickListener(v -> {
                selectedWidthIdx = idx;
                refreshToolbarState();
            });
            buttons.sizeBtns[i] = sz;
            LinearLayout.LayoutParams szLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            szLp.setMarginEnd(ui.dp(6));
            row1.addView(sz, szLp);
        }
        row1Scroll.addView(row1);
        outer.addView(row1Scroll);

        // Row 2: Color swatches + Undo + Clear
        HorizontalScrollView row2Scroll = new HorizontalScrollView(this);
        row2Scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row2 = ui.row();

        for (int i = 0; i < COLORS.length; i++) {
            final int idx = i;
            FrameLayout holder = new FrameLayout(this);
            holder.setMinimumWidth(ui.dp(48));
            holder.setMinimumHeight(ui.dp(48));
            holder.setClickable(true);
            holder.setFocusable(true);
            holder.setContentDescription(ui.str(R.string.cd_draw_color) + " " + COLORS[i]);
            View dot = new View(this);
            FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(ui.dp(28), ui.dp(28), Gravity.CENTER);
            holder.addView(dot, dotLp);
            holder.setOnClickListener(v -> {
                selectedColor = effectiveColorAt(idx);
                eraser = false;
                refreshToolbarState();
            });
            buttons.swatches[i] = holder;
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48));
            swLp.setMarginEnd(ui.dp(2));
            row2.addView(holder, swLp);
        }

        LinearLayout undoBtn = ui.headerIconButton(
                R.drawable.ic_undo, ui.str(R.string.draw_undo), v -> {
                    DrawStore.SHARED.undo("phone");
                    canvasView.forceRefresh();
                });
        LinearLayout.LayoutParams undoLp = new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48));
        undoLp.setMarginStart(ui.dp(8));
        undoLp.setMarginEnd(ui.dp(6));
        row2.addView(undoBtn, undoLp);

        LinearLayout clearBtn = ui.headerIconButton(
                R.drawable.ic_delete, ui.str(R.string.draw_clear), v -> {
                    DrawStore.SHARED.clear();
                    canvasView.forceRefresh();
                });
        row2.addView(clearBtn, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));

        row2Scroll.addView(row2);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = ui.dp(8);
        outer.addView(row2Scroll, r2Lp);
        return outer;
    }

    private String effectiveColorAt(int index) {
        if (index == COLORS.length - 1 && darkBoard) return "#F8FAFC";
        return COLORS[index];
    }

    private LinearLayout toolChip(int iconRes, String label, View.OnClickListener onClick) {
        LinearLayout chip = ui.row();
        chip.setGravity(Gravity.CENTER);
        chip.setMinimumHeight(ui.dp(48));
        chip.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        chip.setClickable(true);
        chip.setFocusable(true);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(ui.icon(iconRes, ui.fg, 18));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(ui.dp(18), ui.dp(18));
        iconLp.setMarginEnd(ui.dp(6));
        chip.addView(iv, iconLp);
        chip.addView(ui.text(label, 13, ui.fg, true));
        chip.setOnClickListener(onClick);
        return chip;
    }

    private void refreshToolbarState() {
        applyChipState(buttons.penBtn, !eraser, R.drawable.ic_brush);
        applyChipState(buttons.eraserBtn, eraser, R.drawable.ic_eraser);

        for (int i = 0; i < 3; i++) {
            boolean active = i == selectedWidthIdx;
            TextView tv = buttons.sizeBtns[i];
            tv.setBackground(ui.rippleRounded(
                    active ? ui.accentSoft : ui.panelAlt,
                    active ? ui.accent : ui.controlBorder,
                    active ? 1.5f : 1f, 12));
            tv.setTextColor(active ? ui.accentOnSoft : ui.fg);
        }

        for (int i = 0; i < COLORS.length; i++) {
            String hex = effectiveColorAt(i);
            boolean active = !eraser && hex.equalsIgnoreCase(selectedColor);
            FrameLayout holder = buttons.swatches[i];
            holder.setBackground(ui.rippleRounded(
                    active ? ui.accentSoft : Color.TRANSPARENT,
                    active ? ui.accent : 0, active ? 1.5f : 0, 24));
            View dot = holder.getChildAt(0);
            dot.setBackground(ui.rounded(Color.parseColor(hex), ui.controlBorder, 1, 14));
        }

        if (canvasView != null) {
            canvasView.setBrush(selectedColor, WIDTHS[selectedWidthIdx], eraser);
        }
    }

    private void applyChipState(LinearLayout chip, boolean active, int iconRes) {
        chip.setBackground(ui.rippleRounded(
                active ? ui.accentSoft : ui.panelAlt,
                active ? ui.accent : ui.controlBorder,
                active ? 1.5f : 1f, 12));
        ImageView iv = (ImageView) chip.getChildAt(0);
        TextView tv = (TextView) chip.getChildAt(1);
        int tint = active ? ui.accentOnSoft : ui.fg;
        iv.setImageDrawable(ui.icon(iconRes, tint, 18));
        tv.setTextColor(tint);
    }

    private void updateStatus() {
        if (statusPill == null) return;
        String s = CastService.status;
        if ("VIEWER".equals(s)) {
            statusPill.setText(ui.str(R.string.draw_status_synced,
                    Math.max(1, CastService.viewers), CastService.maxViewers));
            statusPill.setTextColor(ui.success);
        } else if (CastService.running) {
            statusPill.setText(ui.str(R.string.draw_status_waiting));
            statusPill.setTextColor(ui.accent);
        } else {
            statusPill.setText(ui.str(R.string.draw_status_local));
            statusPill.setTextColor(ui.muted);
        }
    }
}
