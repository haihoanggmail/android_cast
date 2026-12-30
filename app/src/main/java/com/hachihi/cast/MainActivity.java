package com.hachihi.cast;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;
import com.google.zxing.common.BitMatrix;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int CAPTURE = 100;
    private static final int REQ_PICK_FILE = 101;
    private static final int REQ_SAVE_FILE = 102;
    private static final int TAB_SHARE = 0;
    private static final int TAB_FILES = 1;
    private static final int TAB_ABOUT = 2;

    private boolean english, fullscreen, requesting, pinVisible = true, termsExpanded, initialTvFocusDone, pendingOverlayStart;
    private ThemeMode themeMode = ThemeMode.DAY;
    private ThemeMode lastResolvedTheme = ThemeMode.DAY;
    private int currentTab = TAB_SHARE;
    private int filesSubTab = FilesTabBuilder.SUBTAB_LIST;
    private int savedScrollY;
    private long lastFilesVersion = -1;
    private String lastFilesStatus = "";
    private int lastFilesViewers = -1;
    private String pendingSaveFileId;
    private LinearLayout filesContainer;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private UiTheme ui;
    private SharedPreferences prefs;
    private ScrollView mainScroll;
    private PopupWindow themeMenu;

    private TextView stateBadge, addressView, pinValueView, pinHintView, detailsView;
    private LinearLayout pinToggleBtn, copyBtn, shareBtn, copyPinBtn, qrBtn, ctaBtn, overlayDrawBtn;
    private ImageView pinToggleIcon, ctaIcon, overlayDrawIcon;
    private TextView ctaLabel, overlayDrawLabel;
    private Spinner qualitySpinner;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (themeMode == ThemeMode.AUTO_TIME && themeMode.resolve(MainActivity.this) != lastResolvedTheme) {
                rebuildPreservingState();
            } else if (currentTab == TAB_FILES) {
                if (FileTransferStore.SHARED.version() != lastFilesVersion
                        || !CastService.status.equals(lastFilesStatus)
                        || CastService.viewers != lastFilesViewers) {
                    refreshFilesTab();
                }
            } else {
                renderState();
            }
            handler.postDelayed(this, 700);
        }
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        FileTransferStore.SHARED.init(this);
        prefs = getSharedPreferences("ui", MODE_PRIVATE);
        themeMode = ThemeMode.fromKey(
                prefs.getString("theme_mode", null), prefs.getBoolean("dark", false));
        english = prefs.getBoolean("english", false);
        if (saved != null) {
            requesting = saved.getBoolean("requesting", false);
            currentTab = saved.getInt("tab", TAB_SHARE);
            filesSubTab = saved.getInt("filesSubTab", FilesTabBuilder.SUBTAB_LIST);
            pendingSaveFileId = saved.getString("pendingSaveFileId");
            pinVisible = saved.getBoolean("pinVisible", true);
            termsExpanded = saved.getBoolean("termsExpanded", false);
            savedScrollY = saved.getInt("scrollY", 0);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {
                        if (currentTab != TAB_SHARE) {
                            currentTab = TAB_SHARE;
                            build();
                        } else {
                            finish();
                        }
                    });
        }
        build();
        handleTile(getIntent());
    }

    @Override public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleTile(intent);
    }

    private void handleTile(Intent intent) {
        if (intent != null && intent.getBooleanExtra("tile", false)) {
            intent.removeExtra("tile");
            currentTab = TAB_SHARE;
            handler.postDelayed(() -> {
                if (!CastService.running && !requesting && !isFinishing()) requestCapture();
            }, 200);
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("requesting", requesting);
        out.putInt("tab", currentTab);
        out.putInt("filesSubTab", filesSubTab);
        if (pendingSaveFileId != null) out.putString("pendingSaveFileId", pendingSaveFileId);
        out.putBoolean("pinVisible", pinVisible);
        out.putBoolean("termsExpanded", termsExpanded);
        out.putInt("scrollY", mainScroll != null ? mainScroll.getScrollY() : savedScrollY);
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(poll);
        ioExecutor.shutdown();
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (themeMode == ThemeMode.SYSTEM && themeMode.resolve(this) != lastResolvedTheme) {
            rebuildPreservingState();
        }
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (currentTab != TAB_SHARE) {
            currentTab = TAB_SHARE;
            savedScrollY = 0;
            build();
            return;
        }
        super.onBackPressed();
    }

    @Override public void onResume() {
        super.onResume();
        if (pendingOverlayStart) {
            pendingOverlayStart = false;
            if (Settings.canDrawOverlays(this)) {
                prefs.edit().putBoolean("overlay_auto", true).apply();
                startOverlayService(DrawOverlayService.ACTION_SHOW);
                Toast.makeText(this, ui.str(R.string.draw_overlay_started), Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, ui.str(R.string.draw_overlay_perm_missing), Toast.LENGTH_LONG).show();
            }
        }
        if (themeMode.resolve(this) != lastResolvedTheme) {
            rebuildPreservingState();
        }
        handler.removeCallbacks(poll);
        handler.post(poll);
    }

    @Override public void onPause() {
        dismissThemeMenu();
        handler.removeCallbacks(poll);
        super.onPause();
    }

    private void dismissThemeMenu() {
        if (themeMenu != null) {
            if (themeMenu.isShowing()) themeMenu.dismiss();
            themeMenu = null;
        }
    }

    private void rebuildPreservingState() {
        if (mainScroll != null) savedScrollY = mainScroll.getScrollY();
        build();
    }

    private void applySystemBars() {
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(ui.bg));
        window.setStatusBarColor(ui.bg);
        window.setNavigationBarColor(ui.navBg);
        View decor = window.getDecorView();
        boolean isDark = ui.dark;
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController c = decor.getWindowInsetsController();
            if (c != null) {
                int lightAppearance = isDark ? 0
                        : (WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                c.setSystemBarsAppearance(lightAppearance,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                if (fullscreen) {
                    c.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsets.Type.systemBars());
                } else {
                    c.show(WindowInsets.Type.systemBars());
                }
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (!isDark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            if (fullscreen) {
                flags |= View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    private void build() {
        dismissThemeMenu();
        ui = new UiTheme(this, themeMode, english);
        lastResolvedTheme = ui.resolvedMode;
        applySystemBars();

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(ui.bg);

        // Header bar (stays pinned above scroll content)
        LinearLayout header = buildHeader();
        shell.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Scrollable tab content
        ScrollView scroll = new ScrollView(this);
        mainScroll = scroll;
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(ui.bg);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(ui.dp(16), ui.dp(2), ui.dp(16), ui.dp(24));
        scroll.addView(content);

        if (currentTab == TAB_SHARE) {
            filesContainer = null;
            buildShareTab(content);
        } else if (currentTab == TAB_FILES) {
            clearShareRefs();
            filesContainer = content;
            refreshFilesTab();
        } else {
            clearShareRefs();
            filesContainer = null;
            AboutTabBuilder.populate(content, ui, termsExpanded, new AboutTabBuilder.Callbacks() {
                @Override public void onDial(String uri, String displayNumber) {
                    dialNumber(uri, displayNumber);
                }
                @Override public void onOpenFeedbackForm() {
                    openFeedbackForm();
                }
                @Override public void onCopyDiagnostics() {
                    copyDiagnostics();
                }
                @Override public void onTermsToggled(boolean expanded) {
                    termsExpanded = expanded;
                }
            });
        }

        shell.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Navigation Bar (2 tabs, 64dp height + navigation bar inset)
        LinearLayout bottomNav = buildBottomNav();
        shell.addView(bottomNav, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Edge-to-edge WindowInsets handling (display cutout + system bars)
        shell.setOnApplyWindowInsetsListener((v, insets) -> {
            int left, top, right, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = sys.left;
                top = sys.top;
                right = sys.right;
                bottom = sys.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            header.setPadding(ui.dp(16) + left, ui.dp(10) + top, ui.dp(16) + right, ui.dp(8));
            content.setPadding(ui.dp(16) + left, ui.dp(2), ui.dp(16) + right, ui.dp(24));
            bottomNav.setPadding(left, 0, right, bottom);
            return insets;
        });

        final int restoreY = savedScrollY;
        setContentView(shell);
        shell.requestApplyInsets();
        if (restoreY > 0) {
            scroll.post(() -> scroll.scrollTo(0, restoreY));
        }
        renderState();
    }

    private void clearShareRefs() {
        stateBadge = null;
        addressView = null;
        pinValueView = null;
        pinHintView = null;
        detailsView = null;
        pinToggleBtn = null;
        copyBtn = null;
        shareBtn = null;
        copyPinBtn = null;
        qrBtn = null;
        ctaBtn = null;
        qualitySpinner = null;
    }

    private LinearLayout buildHeader() {
        LinearLayout bar = ui.row();
        bar.setBackgroundColor(ui.bg);
        bar.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(8));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_cast);
        logo.setContentDescription(ui.str(R.string.cd_app_icon));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(ui.dp(32), ui.dp(32));
        logoLp.setMarginEnd(ui.dp(10));
        bar.addView(logo, logoLp);

        TextView brand = ui.text(ui.str(R.string.app_name), 19, ui.fg, true);
        bar.addView(brand, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView langBtn = ui.headerTextButton(
                ui.str(R.string.lang_switch_label),
                ui.str(R.string.cd_language),
                v -> {
                    english = !english;
                    prefs.edit().putBoolean("english", english).apply();
                    rebuildPreservingState();
                });
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        btnLp.setMarginEnd(ui.dp(6));
        bar.addView(langBtn, btnLp);

        LinearLayout paletteBtn = ui.headerIconButton(
                R.drawable.ic_palette,
                ui.str(R.string.cd_theme_selector),
                v -> {
                    dismissThemeMenu();
                    themeMenu = ui.showThemeMenu(v, selected -> {
                        if (selected != themeMode || selected.resolve(this) != lastResolvedTheme) {
                            themeMode = selected;
                            prefs.edit()
                                    .putString("theme_mode", selected.key)
                                    .putBoolean("dark", selected.resolve(this) == ThemeMode.NIGHT
                                            || selected.resolve(this) == ThemeMode.DUSK)
                                    .apply();
                            rebuildPreservingState();
                        }
                    });
                });
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48));
        iconLp.setMarginEnd(ui.dp(6));
        bar.addView(paletteBtn, iconLp);

        LinearLayout fullBtn = ui.headerIconButton(
                fullscreen ? R.drawable.ic_fullscreen_exit : R.drawable.ic_fullscreen,
                ui.str(fullscreen ? R.string.cd_exit_fullscreen : R.string.cd_fullscreen),
                v -> {
                    fullscreen = !fullscreen;
                    rebuildPreservingState();
                });
        bar.addView(fullBtn, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        return bar;
    }

    private void buildShareTab(LinearLayout root) {
        TextView heroTitle = ui.text(ui.str(R.string.hero_title), 21, ui.fg, true);
        heroTitle.setMaxLines(2);
        ui.add(root, heroTitle, 10);
        ui.add(root, ui.text(ui.str(R.string.hero_subtitle), 14, ui.muted, false), 4);

        // Hero status & pairing card
        LinearLayout hero = ui.card();
        LinearLayout badgeRow = ui.row();
        stateBadge = ui.text("", 13, ui.muted, true);
        stateBadge.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
        stateBadge.setBackground(ui.rounded(ui.panelAlt, ui.border, 1, 20));
        badgeRow.addView(stateBadge);
        ui.add(hero, badgeRow, 0);

        addressView = ui.text("", 20, ui.fg, true);
        addressView.setTextIsSelectable(!ui.isTv);
        ui.add(hero, addressView, 14);

        // PIN row with auto-generated hint and show/hide eye toggle
        LinearLayout pinRow = ui.row();
        LinearLayout pinTexts = new LinearLayout(this);
        pinTexts.setOrientation(LinearLayout.VERTICAL);
        pinValueView = ui.text("", 22, ui.fg, true);
        pinTexts.addView(pinValueView);
        pinHintView = ui.text(ui.str(R.string.pin_auto_hint), 12, ui.muted, false);
        pinTexts.addView(pinHintView);
        pinRow.addView(pinTexts, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        pinToggleBtn = new LinearLayout(this);
        pinToggleBtn.setGravity(Gravity.CENTER);
        pinToggleBtn.setMinimumWidth(ui.dp(48));
        pinToggleBtn.setMinimumHeight(ui.dp(48));
        pinToggleBtn.setClickable(true);
        pinToggleBtn.setFocusable(true);
        pinToggleBtn.setBackground(ui.rippleRounded(ui.panelAlt, ui.controlBorder, 1, 12));
        pinToggleIcon = new ImageView(this);
        pinToggleIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        pinToggleBtn.addView(pinToggleIcon, new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)));
        pinToggleBtn.setOnClickListener(v -> {
            if (!CastService.ready) return;
            pinVisible = !pinVisible;
            renderState();
        });
        pinRow.addView(pinToggleBtn, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        ui.add(hero, pinRow, 10);

        detailsView = ui.text("", 13, ui.muted, false);
        ui.add(hero, detailsView, 10);

        LinearLayout pairActions = ui.row();
        copyBtn = ui.outlinedActionButton(R.drawable.ic_copy, ui.str(R.string.action_copy_url),
                v -> copyUrl());
        shareBtn = ui.outlinedActionButton(R.drawable.ic_share, ui.str(R.string.action_share_url),
                v -> shareUrl());
        ui.weighted(pairActions, copyBtn, 0, 4);
        ui.weighted(pairActions, shareBtn, 4, 0);
        ui.add(hero, pairActions, 14);

        copyPinBtn = ui.outlinedActionButton(R.drawable.ic_copy, ui.str(R.string.action_copy_url_pin),
                v -> copyUrlWithPin());
        ui.add(hero, copyPinBtn, 8);

        qrBtn = ui.outlinedActionButton(R.drawable.ic_qr_code, ui.str(R.string.action_show_qr),
                v -> showQr());
        ui.add(hero, qrBtn, 8);
        ui.add(root, hero, 16);

        // Controls card: Outlined Quality dropdown + unified Start/Stop CTA
        LinearLayout controls = ui.card();
        ui.add(controls, ui.text(ui.str(R.string.quality_title), 15, ui.fg, true), 0);

        LinearLayout spinnerBox = ui.row();
        spinnerBox.setMinimumHeight(ui.dp(48));
        spinnerBox.setPadding(ui.dp(12), ui.dp(2), ui.dp(12), ui.dp(2));
        spinnerBox.setBackground(ui.rounded(ui.panelAlt, ui.controlBorder, 1.2f, 12));

        qualitySpinner = new Spinner(this);
        qualitySpinner.setBackgroundColor(Color.TRANSPARENT);
        qualitySpinner.setContentDescription(ui.str(R.string.cd_quality_dropdown));
        String[] opts = {
                ui.str(R.string.quality_economy),
                ui.str(R.string.quality_balanced),
                ui.str(R.string.quality_high)
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, opts) {
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView v = (TextView) super.getView(position, convertView, parent);
                v.setTextColor(ui.fg);
                v.setTextSize(14);
                v.setSingleLine(false);
                v.setPadding(0, ui.dp(10), ui.dp(8), ui.dp(10));
                return v;
            }
            @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView v = (TextView) super.getDropDownView(position, convertView, parent);
                v.setBackgroundColor(ui.panel);
                v.setTextColor(ui.fg);
                v.setTextSize(14);
                v.setMinimumHeight(ui.dp(48));
                v.setGravity(Gravity.CENTER_VERTICAL);
                v.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10));
                return v;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        qualitySpinner.setAdapter(adapter);
        qualitySpinner.setSelection(prefs.getInt("quality", 1));
        qualitySpinner.setPopupBackgroundDrawable(ui.rounded(ui.panel, ui.border, 1, 12));
        qualitySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                prefs.edit().putInt("quality", pos).apply();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        qualitySpinner.setOnFocusChangeListener((v, hasFocus) ->
                spinnerBox.setBackground(hasFocus
                        ? ui.rounded(ui.panelAlt, ui.accent, 2.5f, 12)
                        : ui.rounded(ui.panelAlt, ui.controlBorder, 1.2f, 12)));
        spinnerBox.addView(qualitySpinner, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(ui.icon(R.drawable.ic_chevron_down, ui.muted, 20));
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        spinnerBox.addView(chevron, new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)));
        spinnerBox.setClickable(true);
        spinnerBox.setFocusable(false);
        spinnerBox.setOnClickListener(v -> {
            if (qualitySpinner.isEnabled()) qualitySpinner.performClick();
        });
        ui.add(controls, spinnerBox, 10);

        // Unified CTA button (Start / Stop)
        ctaBtn = ui.row();
        ctaBtn.setGravity(Gravity.CENTER);
        ctaBtn.setMinimumHeight(ui.dp(56));
        ctaBtn.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
        ctaBtn.setClickable(true);
        ctaBtn.setFocusable(true);
        ctaIcon = new ImageView(this);
        ctaIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ctaIconLp = new LinearLayout.LayoutParams(ui.dp(22), ui.dp(22));
        ctaIconLp.setMarginEnd(ui.dp(10));
        ctaBtn.addView(ctaIcon, ctaIconLp);
        ctaLabel = ui.text("", 16, ui.ctaStartFg, true);
        ctaLabel.setGravity(Gravity.CENTER);
        ctaBtn.addView(ctaLabel);
        ctaBtn.setOnClickListener(v -> {
            if (CastService.running) {
                startService(new Intent(this, CastService.class).setAction(CastService.STOP));
                renderState();
            } else {
                requestCapture();
            }
        });
        ui.add(controls, ctaBtn, 16);

        overlayDrawBtn = ui.row();
        overlayDrawBtn.setGravity(Gravity.CENTER);
        overlayDrawBtn.setMinimumHeight(ui.dp(50));
        overlayDrawBtn.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
        overlayDrawBtn.setClickable(true);
        overlayDrawBtn.setFocusable(true);
        overlayDrawIcon = new ImageView(this);
        overlayDrawIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ovIconLp = new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20));
        ovIconLp.setMarginEnd(ui.dp(8));
        overlayDrawBtn.addView(overlayDrawIcon, ovIconLp);
        overlayDrawLabel = ui.text("", 14, ui.fg, true);
        overlayDrawLabel.setGravity(Gravity.CENTER);
        overlayDrawBtn.addView(overlayDrawLabel);
        overlayDrawBtn.setOnClickListener(v -> toggleOverlayDraw());
        updateOverlayDrawButton();
        ui.add(controls, overlayDrawBtn, 10);

        LinearLayout openDrawBtn = ui.outlinedActionButton(
                R.drawable.ic_brush,
                ui.str(R.string.action_open_whiteboard),
                v -> startActivity(new Intent(this, DrawActivity.class)));
        ui.add(controls, openDrawBtn, 8);
        ui.add(root, controls, 12);
        if (ui.isTv && !initialTvFocusDone) {
            initialTvFocusDone = true;
            ctaBtn.post(() -> {
                if (ctaBtn != null && ctaBtn.isEnabled()) ctaBtn.requestFocus();
            });
        }

        // Compact How-to-connect card with generous spacing
        LinearLayout guide = ui.card();
        ui.add(guide, ui.text(ui.str(R.string.connect_section_title), 16, ui.fg, true), 0);
        ui.add(guide, ui.stepRow(1, ui.str(R.string.connect_step_1)), 12);
        ui.add(guide, ui.stepRow(2, ui.str(R.string.connect_step_2)), 10);
        ui.add(guide, ui.stepRow(3, ui.str(R.string.connect_step_3)), 10);

        TextView moreLink = ui.text(ui.str(R.string.connect_more_link), 14, ui.accent, true);
        moreLink.setMinHeight(ui.dp(48));
        moreLink.setGravity(Gravity.CENTER_VERTICAL);
        moreLink.setClickable(true);
        moreLink.setFocusable(true);
        moreLink.setBackground(ui.rippleRounded(Color.TRANSPARENT, 0, 0, 10));
        moreLink.setOnClickListener(v -> {
            currentTab = TAB_ABOUT;
            savedScrollY = 0;
            build();
        });
        ui.add(guide, moreLink, 8);
        ui.add(root, guide, 12);
    }

    private LinearLayout buildBottomNav() {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setBackgroundColor(ui.navBg);

        View topDivider = ui.divider();
        wrapper.addView(topDivider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, ui.dp(1))));

        LinearLayout bar = ui.row();
        bar.setMinimumHeight(ui.dp(64));
        bar.addView(navItem(TAB_SHARE, R.drawable.ic_nav_cast, ui.str(R.string.tab_share)),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(navItem(TAB_FILES, R.drawable.ic_nav_files, ui.str(R.string.tab_files)),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(navItem(TAB_ABOUT, R.drawable.ic_nav_info, ui.str(R.string.tab_about)),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        wrapper.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return wrapper;
    }

    private LinearLayout navItem(int tabIndex, int iconRes, String label) {
        boolean selected = currentTab == tabIndex;
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(ui.dp(64));
        item.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        item.setClickable(true);
        item.setFocusable(true);
        item.setSelected(selected);
        item.setContentDescription(label);
        item.setBackground(ui.rippleRounded(Color.TRANSPARENT, 0, 0, 12));

        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER);
        pill.setMinimumWidth(ui.dp(60));
        pill.setMinimumHeight(ui.dp(32));
        if (selected) {
            pill.setBackground(ui.rounded(ui.accentSoft, 0, 0, 16));
        }
        ImageView iconView = new ImageView(this);
        iconView.setImageDrawable(ui.icon(iconRes, selected ? ui.accentOnSoft : ui.muted, 22));
        iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        pill.addView(iconView, new LinearLayout.LayoutParams(ui.dp(22), ui.dp(22)));
        item.addView(pill);

        TextView textView = ui.text(label, 12, selected ? ui.accentOnSoft : ui.muted, selected);
        textView.setGravity(Gravity.CENTER);
        textView.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        textLp.topMargin = ui.dp(4);
        item.addView(textView, textLp);

        item.setOnClickListener(v -> {
            if (currentTab != tabIndex) {
                currentTab = tabIndex;
                savedScrollY = 0;
                build();
            }
        });
        return item;
    }

    private void renderState() {
        if (stateBadge == null) return;
        boolean busy = CastService.running;
        boolean ready = CastService.ready;
        String s = CastService.status;

        int badgeBg, badgeFg;
        String badgeLabel;
        if ("VIEWER".equals(s)) {
            badgeLabel = ui.str(R.string.status_viewer,
                    Math.max(1, CastService.viewers), CastService.maxViewers);
            badgeBg = ui.successSoft;
            badgeFg = ui.success;
        } else if ("WAITING".equals(s)) {
            badgeLabel = ui.str(R.string.status_waiting);
            badgeBg = ui.accentSoft;
            badgeFg = ui.accentOnSoft;
        } else if ("STARTING".equals(s)) {
            badgeLabel = ui.str(R.string.status_starting);
            badgeBg = ui.warningSoft;
            badgeFg = ui.warning;
        } else if ("STOPPING".equals(s)) {
            badgeLabel = ui.str(R.string.status_stopping);
            badgeBg = ui.warningSoft;
            badgeFg = ui.warning;
        } else {
            badgeLabel = ui.str(R.string.status_idle);
            badgeBg = ui.panelAlt;
            badgeFg = ui.muted;
        }
        stateBadge.setText(badgeLabel);
        stateBadge.setTextColor(badgeFg);
        stateBadge.setBackground(ui.rounded(badgeBg, badgeBg == ui.panelAlt ? ui.border : 0, 1, 20));

        addressView.setText(ready ? CastService.url : ui.str(R.string.address_placeholder));
        addressView.setTextColor(ready ? ui.fg : ui.muted);
        addressView.setTextIsSelectable(ready && !ui.isTv);

        if (ready) {
            String pinText = pinVisible
                    ? ui.str(R.string.pin_label) + "  " + CastService.pin
                    : ui.str(R.string.pin_label) + "  " + ui.str(R.string.pin_hidden_dots);
            pinValueView.setText(pinText);
            pinValueView.setTextColor(ui.fg);
            pinValueView.setTextIsSelectable(pinVisible && !ui.isTv);
            pinHintView.setVisibility(View.GONE);
            pinToggleBtn.setVisibility(View.VISIBLE);
            pinToggleIcon.setImageDrawable(ui.icon(
                    pinVisible ? R.drawable.ic_eye_off : R.drawable.ic_eye, ui.fg, 20));
            pinToggleBtn.setContentDescription(ui.str(
                    pinVisible ? R.string.cd_hide_pin : R.string.cd_show_pin));
        } else {
            pinValueView.setText(ui.str(R.string.pin_label) + "  " + ui.str(R.string.pin_hidden_dots));
            pinValueView.setTextColor(ui.muted);
            pinValueView.setTextIsSelectable(false);
            pinHintView.setVisibility(View.VISIBLE);
            pinToggleBtn.setVisibility(View.GONE);
        }

        if (ready) {
            String base = ui.str(R.string.details_webrtc, CastService.peer);
            if (!CastService.error.isEmpty()) {
                base += "\n" + ui.str(R.string.details_diagnostics, CastService.error);
            }
            detailsView.setText(base);
        } else if (!CastService.error.isEmpty()) {
            detailsView.setText(ui.str(R.string.details_diagnostics, CastService.error));
        } else {
            detailsView.setText(ui.str(R.string.details_idle));
        }

        // Disabled pairing action buttons drop to 0.4f alpha and skip D-pad focus
        float actionAlpha = ready ? 1f : 0.4f;
        copyBtn.setEnabled(ready);
        shareBtn.setEnabled(ready);
        if (copyPinBtn != null) copyPinBtn.setEnabled(ready);
        qrBtn.setEnabled(ready);
        copyBtn.setFocusable(ready);
        shareBtn.setFocusable(ready);
        if (copyPinBtn != null) copyPinBtn.setFocusable(ready);
        qrBtn.setFocusable(ready);
        copyBtn.setClickable(ready);
        shareBtn.setClickable(ready);
        if (copyPinBtn != null) copyPinBtn.setClickable(ready);
        qrBtn.setClickable(ready);
        copyBtn.setAlpha(actionAlpha);
        shareBtn.setAlpha(actionAlpha);
        if (copyPinBtn != null) copyPinBtn.setAlpha(actionAlpha);
        qrBtn.setAlpha(actionAlpha);

        qualitySpinner.setEnabled(!busy && !requesting);
        qualitySpinner.setFocusable(!busy && !requesting);
        qualitySpinner.setAlpha((!busy && !requesting) ? 1f : 0.5f);

        // Unified Start / Stop CTA button
        boolean stopping = "STOPPING".equals(s);
        boolean starting = requesting || "STARTING".equals(s);
        if (busy) {
            ctaBtn.setEnabled(!stopping);
            ctaBtn.setAlpha(stopping ? 0.65f : 1f);
            ctaBtn.setBackground(ui.rippleRounded(ui.ctaStopBg, 0, 0, 14));
            ctaIcon.setImageDrawable(ui.icon(R.drawable.ic_stop, ui.ctaStopFg, 20));
            ctaLabel.setText(ui.str(stopping ? R.string.status_stopping : R.string.action_stop_cast));
            ctaLabel.setTextColor(ui.ctaStopFg);
        } else {
            ctaBtn.setEnabled(!starting);
            ctaBtn.setAlpha(starting ? 0.65f : 1f);
            ctaBtn.setBackground(ui.rippleRounded(ui.ctaStartBg, 0, 0, 14));
            ctaIcon.setImageDrawable(ui.icon(R.drawable.ic_nav_cast, ui.ctaStartFg, 22));
            ctaLabel.setText(ui.str(starting ? R.string.status_starting : R.string.action_start_cast));
            ctaLabel.setTextColor(ui.ctaStartFg);
        }
        updateOverlayDrawButton();
    }

    private void updateOverlayDrawButton() {
        if (overlayDrawBtn == null || overlayDrawIcon == null || overlayDrawLabel == null) return;
        boolean on = DrawOverlayService.active;
        overlayDrawBtn.setBackground(ui.rippleRounded(
                on ? ui.accentSoft : ui.panelAlt,
                on ? ui.accent : ui.controlBorder,
                on ? 1.5f : 1.2f, 12));
        int tint = on ? ui.accentOnSoft : ui.fg;
        overlayDrawIcon.setImageDrawable(ui.icon(R.drawable.ic_brush, tint, 20));
        overlayDrawLabel.setTextColor(tint);
        overlayDrawLabel.setText(ui.str(on
                ? R.string.action_overlay_draw_on : R.string.action_overlay_draw_off));
    }

    private void toggleOverlayDraw() {
        if (DrawOverlayService.active) {
            prefs.edit().putBoolean("overlay_auto", false).apply();
            stopService(new Intent(this, DrawOverlayService.class));
            handler.postDelayed(this::updateOverlayDrawButton, 120);
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            TextView msg = ui.text(ui.str(R.string.draw_overlay_perm_message), 14, ui.muted, false);
            ui.createDialog(
                    ui.str(R.string.draw_overlay_perm_title),
                    msg,
                    ui.str(R.string.draw_overlay_perm_grant),
                    () -> {
                        pendingOverlayStart = true;
                        try {
                            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + getPackageName()));
                            startActivity(i);
                        } catch (Exception e) {
                            pendingOverlayStart = false;
                            Toast.makeText(this, ui.str(R.string.draw_overlay_perm_missing),
                                    Toast.LENGTH_LONG).show();
                        }
                    },
                    ui.str(R.string.cancel)
            ).show();
            return;
        }
        prefs.edit().putBoolean("overlay_auto", true).apply();
        startOverlayService(DrawOverlayService.ACTION_SHOW);
        Toast.makeText(this, ui.str(R.string.draw_overlay_started), Toast.LENGTH_SHORT).show();
        handler.postDelayed(this::updateOverlayDrawButton, 120);
    }

    private void startOverlayService(String action) {
        try {
            startService(new Intent(this, DrawOverlayService.class).setAction(action));
        } catch (Exception e) {
            Toast.makeText(this, ui.str(R.string.draw_overlay_perm_missing), Toast.LENGTH_LONG).show();
        }
    }

    private void requestCapture() {
        if (requesting || CastService.running) return;
        if (Lan.find(this) == null) {
            TextView msg = ui.text(ui.str(R.string.no_wifi_message), 14, ui.muted, false);
            ui.createDialog(ui.str(R.string.no_wifi_title), msg, ui.str(R.string.ok), null, null).show();
            return;
        }
        prefs.edit().putInt("quality", qualitySpinner.getSelectedItemPosition()).apply();
        requesting = true;
        renderState();
        try {
            MediaProjectionManager m = getSystemService(MediaProjectionManager.class);
            startActivityForResult(m.createScreenCaptureIntent(), CAPTURE);
        } catch (Exception e) {
            requesting = false;
            renderState();
            Toast.makeText(this, ui.str(R.string.toast_capture_open_failed), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_PICK_FILE) {
            if (result != RESULT_OK || data == null || data.getData() == null) return;
            final Uri pickedUri = data.getData();
            final String target = ui.str(R.string.files_target_lan);
            ioExecutor.execute(() -> {
                try {
                    FileTransferStore.FileEntry entry =
                            FileTransferStore.SHARED.addFromAndroid(this, pickedUri, target);
                    handler.post(() -> {
                        Toast.makeText(this, ui.str(R.string.files_toast_added, entry.name),
                                Toast.LENGTH_SHORT).show();
                        if (currentTab == TAB_FILES) refreshFilesTab();
                    });
                } catch (Exception e) {
                    String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    handler.post(() -> {
                        Toast.makeText(this, ui.str(R.string.files_toast_failed, err),
                                Toast.LENGTH_LONG).show();
                        if (currentTab == TAB_FILES) refreshFilesTab();
                    });
                }
            });
            return;
        }
        if (req == REQ_SAVE_FILE) {
            final String fileId = pendingSaveFileId;
            pendingSaveFileId = null;
            if (result != RESULT_OK || data == null || data.getData() == null || fileId == null) return;
            final Uri destUri = data.getData();
            final String target = ui.str(R.string.files_target_storage);
            ioExecutor.execute(() -> {
                try {
                    FileTransferStore.FileEntry entry = FileTransferStore.SHARED.findFile(fileId);
                    String displayName = entry == null ? "file" : entry.name;
                    FileTransferStore.SHARED.exportToAndroidUri(this, fileId, destUri, target);
                    handler.post(() -> {
                        Toast.makeText(this, ui.str(R.string.files_toast_saved, displayName),
                                Toast.LENGTH_SHORT).show();
                        if (currentTab == TAB_FILES) refreshFilesTab();
                    });
                } catch (Exception e) {
                    String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    handler.post(() -> {
                        Toast.makeText(this, ui.str(R.string.files_toast_failed, err),
                                Toast.LENGTH_LONG).show();
                        if (currentTab == TAB_FILES) refreshFilesTab();
                    });
                }
            });
            return;
        }
        if (req != CAPTURE) return;
        requesting = false;
        if (result == RESULT_OK && data != null) {
            Intent intent = new Intent(this, CastService.class)
                    .setAction(CastService.START)
                    .putExtra(CastService.DATA, data)
                    .putExtra(CastService.QUALITY, prefs.getInt("quality", 1));
            try {
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
                else startService(intent);
            } catch (Exception e) {
                CastService.error = e.getClass().getSimpleName();
            }
        } else {
            Toast.makeText(this, ui.str(R.string.toast_capture_denied), Toast.LENGTH_SHORT).show();
        }
        renderState();
    }

    private void refreshFilesTab() {
        if (filesContainer == null || ui == null) return;
        lastFilesVersion = FileTransferStore.SHARED.version();
        lastFilesStatus = CastService.status;
        lastFilesViewers = CastService.viewers;
        FilesTabBuilder.populate(filesContainer, ui, filesSubTab, new FilesTabBuilder.Callbacks() {
            @Override public void onPickFileToSend() {
                pickFileToSend();
            }
            @Override public void onSaveFile(FileTransferStore.FileEntry entry) {
                saveFileToDevice(entry);
            }
            @Override public void onDeleteFile(FileTransferStore.FileEntry entry) {
                FileTransferStore.SHARED.removeFile(entry.id);
                Toast.makeText(MainActivity.this,
                        ui.str(R.string.files_toast_deleted), Toast.LENGTH_SHORT).show();
                refreshFilesTab();
            }
            @Override public void onClearHistory() {
                FileTransferStore.SHARED.clearHistory();
                Toast.makeText(MainActivity.this,
                        ui.str(R.string.files_toast_history_cleared), Toast.LENGTH_SHORT).show();
                refreshFilesTab();
            }
            @Override public void onSubTabChanged(int subTab) {
                filesSubTab = subTab;
                refreshFilesTab();
            }
        });
    }

    private void pickFileToSend() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*");
            startActivityForResult(intent, REQ_PICK_FILE);
        } catch (Exception e) {
            Toast.makeText(this, ui.str(R.string.files_picker_unavailable), Toast.LENGTH_LONG).show();
        }
    }

    private void saveFileToDevice(FileTransferStore.FileEntry entry) {
        try {
            pendingSaveFileId = entry.id;
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(entry.mime == null || entry.mime.isEmpty()
                            ? "application/octet-stream" : entry.mime)
                    .putExtra(Intent.EXTRA_TITLE, entry.name);
            startActivityForResult(intent, REQ_SAVE_FILE);
        } catch (Exception e) {
            pendingSaveFileId = null;
            Toast.makeText(this, ui.str(R.string.files_picker_unavailable), Toast.LENGTH_LONG).show();
        }
    }

    private void copyToClipboard(String label, String value) {
        ClipboardManager c = getSystemService(ClipboardManager.class);
        if (c != null) c.setPrimaryClip(ClipData.newPlainText(label, value));
    }

    private void copyUrl() {
        if (!CastService.ready) return;
        copyToClipboard("HACHIHI Cast", CastService.url);
        Toast.makeText(this, ui.str(R.string.toast_url_copied), Toast.LENGTH_SHORT).show();
    }

    private void shareUrl() {
        if (!CastService.ready) return;
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, CastService.url);
        startActivity(Intent.createChooser(send, ui.str(R.string.share_chooser_title)));
    }

    private void copyUrlWithPin() {
        if (!CastService.ready) return;
        try {
            String link = LanQr.quickConnectUrl(CastService.url, CastService.pin);
            copyToClipboard("HACHIHI Cast", link);
            Toast.makeText(this, ui.str(R.string.toast_url_pin_copied), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            copyUrl();
        }
    }

    private Bitmap renderQrBitmap(String text, int size) throws Exception {
        BitMatrix bits = LanQr.encodeRaw(text, size);
        int[] pixels = new int[bits.getWidth() * bits.getHeight()];
        for (int y = 0; y < bits.getHeight(); y++) {
            for (int x = 0; x < bits.getWidth(); x++) {
                pixels[y * bits.getWidth() + x] = bits.get(x, y) ? Color.BLACK : Color.WHITE;
            }
        }
        return Bitmap.createBitmap(
                pixels, bits.getWidth(), bits.getHeight(), Bitmap.Config.ARGB_8888);
    }

    private void showQr() {
        if (!CastService.ready) return;
        try {
            final int size = ui.dp(220);
            final String safeUrl = LanQr.viewerUrl(CastService.url);
            final String pinUrl = LanQr.quickConnectUrl(CastService.url, CastService.pin);
            final boolean[] includePin = {false};

            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setGravity(Gravity.CENTER_HORIZONTAL);

            LinearLayout qrFrame = new LinearLayout(this);
            qrFrame.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
            qrFrame.setBackground(ui.rounded(Color.WHITE, ui.border, 1, 14));
            final ImageView image = new ImageView(this);
            image.setImageBitmap(renderQrBitmap(safeUrl, size));
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription(ui.str(R.string.cd_qr_image));
            qrFrame.addView(image, new LinearLayout.LayoutParams(ui.dp(220), ui.dp(220)));
            content.addView(qrFrame);

            final TextView link = ui.text(safeUrl, 14, ui.fg, true);
            link.setTextIsSelectable(true);
            link.setGravity(Gravity.CENTER_HORIZONTAL);
            ui.add(content, link, 12);

            final TextView note = ui.text(ui.str(R.string.qr_dialog_note), 13, ui.muted, false);
            note.setGravity(Gravity.CENTER_HORIZONTAL);
            ui.add(content, note, 6);

            final TextView toggle = ui.text(ui.str(R.string.qr_toggle_include_pin), 13, ui.fg, true);
            toggle.setGravity(Gravity.CENTER);
            toggle.setMinHeight(ui.dp(48));
            toggle.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10));
            toggle.setClickable(true);
            toggle.setFocusable(true);
            toggle.setBackground(ui.rippleRounded(ui.panelAlt, ui.controlBorder, 1, 12));
            toggle.setOnClickListener(v -> {
                includePin[0] = !includePin[0];
                try {
                    String active = includePin[0] ? pinUrl : safeUrl;
                    image.setImageBitmap(renderQrBitmap(active, size));
                    link.setText(active);
                    note.setText(ui.str(includePin[0]
                            ? R.string.qr_dialog_note_pin : R.string.qr_dialog_note));
                    toggle.setTextColor(includePin[0] ? ui.accentOnSoft : ui.fg);
                    toggle.setBackground(ui.rippleRounded(
                            includePin[0] ? ui.accentSoft : ui.panelAlt,
                            includePin[0] ? ui.accent : ui.controlBorder, 1.2f, 12));
                } catch (Exception ignored) {}
            });
            ui.add(content, toggle, 12);

            ScrollView scroll = new ScrollView(this);
            scroll.addView(content);
            ui.createDialog(ui.str(R.string.qr_dialog_title), scroll, ui.str(R.string.close), null, null).show();
        } catch (Exception e) {
            Toast.makeText(this, ui.str(R.string.toast_qr_failed), Toast.LENGTH_LONG).show();
        }
    }

    private void dialNumber(String telUri, String displayNumber) {
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse(telUri)));
        } catch (Exception e) {
            copyToClipboard("HACHIHI Support", displayNumber);
            Toast.makeText(this, ui.str(R.string.toast_dialer_unavailable, displayNumber),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openFeedbackForm() {
        String formUrl = ui.str(R.string.feedback_form_url);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(formUrl)));
        } catch (Exception e) {
            copyToClipboard("HACHIHI Feedback", formUrl);
            Toast.makeText(this, ui.str(R.string.toast_browser_unavailable),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void copyDiagnostics() {
        String info = "HACHIHI Cast " + BuildConfig.VERSION_NAME
                + " (" + BuildConfig.VERSION_CODE + ")\n"
                + "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + "Device: " + Build.MANUFACTURER + " " + Build.MODEL;
        copyToClipboard("HACHIHI Cast diagnostics", info);
        Toast.makeText(this, ui.str(R.string.toast_diag_copied), Toast.LENGTH_SHORT).show();
    }
}
