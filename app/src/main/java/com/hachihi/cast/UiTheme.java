package com.hachihi.cast;

import android.app.Dialog;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import java.util.Locale;

/** Central palette, localized string lookup, themed dialog & Theme Selector menu builders. */
final class UiTheme {
    interface OnThemeSelected {
        void onSelected(ThemeMode mode);
    }

    final Context context;
    final Resources res;
    final ThemeMode selectedMode;
    final ThemeMode resolvedMode;
    final boolean dark;
    final boolean english;
    final boolean isTv;

    final int bg;
    final int panel;
    final int panelAlt;
    final int navBg;
    final int fg;
    final int muted;
    final int border;
    final int controlBorder;
    final int accent;
    final int accentSoft;
    final int accentOnSoft;
    final int ctaStartBg;
    final int ctaStartFg;
    final int ctaStopBg;
    final int ctaStopFg;
    final int success;
    final int successSoft;
    final int warning;
    final int warningSoft;
    final int tipBg;
    final int tipBorder;
    final int ripple;

    UiTheme(Context context, ThemeMode selectedMode, boolean english) {
        this.context = context;
        this.selectedMode = selectedMode;
        this.resolvedMode = selectedMode.resolve(context);
        this.english = english;
        UiModeManager uiModeManager = context.getSystemService(UiModeManager.class);
        this.isTv = uiModeManager != null
                && uiModeManager.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;

        Configuration cfg = new Configuration(context.getResources().getConfiguration());
        cfg.setLocale(new Locale(english ? "en" : "vi"));
        this.res = context.createConfigurationContext(cfg).getResources();

        switch (resolvedMode) {
            case NIGHT:
                // Dark + deep blue accent (all text contrasts >= 4.5:1)
                dark = true;
                bg = Color.parseColor("#0F172A");
                panel = Color.parseColor("#1E293B");
                panelAlt = Color.parseColor("#0F172A");
                navBg = Color.parseColor("#1E293B");
                fg = Color.parseColor("#F1F5F9");
                muted = Color.parseColor("#CBD5E1");
                border = Color.parseColor("#334155");
                controlBorder = Color.parseColor("#475569");
                accent = Color.parseColor("#60A5FA");
                accentSoft = Color.parseColor("#1E3A8A");
                accentOnSoft = Color.parseColor("#DBEAFE");
                ctaStartBg = Color.parseColor("#1D4ED8");
                ctaStartFg = Color.WHITE;
                ctaStopBg = Color.parseColor("#DC2626");
                ctaStopFg = Color.WHITE;
                success = Color.parseColor("#34D399");
                successSoft = Color.parseColor("#064E3B");
                warning = Color.parseColor("#FBBF24");
                warningSoft = Color.parseColor("#451A03");
                tipBg = Color.parseColor("#172554");
                tipBorder = Color.parseColor("#1E40AF");
                ripple = Color.parseColor("#3360A5FA");
                break;

            case DAWN:
                // Soft light + jade/emerald-teal accent (all text contrasts >= 4.5:1)
                dark = false;
                bg = Color.parseColor("#F2F7F6");
                panel = Color.parseColor("#FAFDFC");
                panelAlt = Color.parseColor("#EDF5F3");
                navBg = Color.parseColor("#FAFDFC");
                fg = Color.parseColor("#132A29");
                muted = Color.parseColor("#3B5856");
                border = Color.parseColor("#D6E6E3");
                controlBorder = Color.parseColor("#B7CFCB");
                accent = Color.parseColor("#0F766E");
                accentSoft = Color.parseColor("#CCFBF1");
                accentOnSoft = Color.parseColor("#115E59");
                ctaStartBg = Color.parseColor("#0F766E");
                ctaStartFg = Color.WHITE;
                ctaStopBg = Color.parseColor("#DC2626");
                ctaStopFg = Color.WHITE;
                success = Color.parseColor("#047857");
                successSoft = Color.parseColor("#D1FAE5");
                warning = Color.parseColor("#B45309");
                warningSoft = Color.parseColor("#FEF3C7");
                tipBg = Color.parseColor("#ECFEFF");
                tipBorder = Color.parseColor("#A5F3FC");
                ripple = Color.parseColor("#220F766E");
                break;

            case DUSK:
                // Warm dark + moss/teal accent (all text contrasts >= 4.5:1)
                dark = true;
                bg = Color.parseColor("#1C1917");
                panel = Color.parseColor("#292524");
                panelAlt = Color.parseColor("#211D1B");
                navBg = Color.parseColor("#292524");
                fg = Color.parseColor("#FAF7F2");
                muted = Color.parseColor("#D6D3CE");
                border = Color.parseColor("#44403C");
                controlBorder = Color.parseColor("#57534E");
                accent = Color.parseColor("#5EEAD4");
                accentSoft = Color.parseColor("#134E4A");
                accentOnSoft = Color.parseColor("#CCFBF1");
                ctaStartBg = Color.parseColor("#14B8A6");
                ctaStartFg = Color.parseColor("#111817");
                ctaStopBg = Color.parseColor("#DC2626");
                ctaStopFg = Color.WHITE;
                success = Color.parseColor("#34D399");
                successSoft = Color.parseColor("#064E3B");
                warning = Color.parseColor("#FCD34D");
                warningSoft = Color.parseColor("#451A03");
                tipBg = Color.parseColor("#14322F");
                tipBorder = Color.parseColor("#115E59");
                ripple = Color.parseColor("#335EEAD4");
                break;

            case DAY:
            default:
                // Light + crisp blue accent (all text contrasts >= 4.5:1)
                dark = false;
                bg = Color.parseColor("#F1F5F9");
                panel = Color.WHITE;
                panelAlt = Color.parseColor("#F8FAFC");
                navBg = Color.WHITE;
                fg = Color.parseColor("#0F172A");
                muted = Color.parseColor("#475569");
                border = Color.parseColor("#E2E8F0");
                controlBorder = Color.parseColor("#CBD5E1");
                accent = Color.parseColor("#0369A1");
                accentSoft = Color.parseColor("#E0F2FE");
                accentOnSoft = Color.parseColor("#0369A1");
                ctaStartBg = Color.parseColor("#0369A1");
                ctaStartFg = Color.WHITE;
                ctaStopBg = Color.parseColor("#DC2626");
                ctaStopFg = Color.WHITE;
                success = Color.parseColor("#047857");
                successSoft = Color.parseColor("#D1FAE5");
                warning = Color.parseColor("#B45309");
                warningSoft = Color.parseColor("#FEF3C7");
                tipBg = Color.parseColor("#F0F9FF");
                tipBorder = Color.parseColor("#BAE6FD");
                ripple = Color.parseColor("#220369A1");
                break;
        }
    }

    String str(int id) {
        return res.getString(id);
    }

    String str(int id, Object... args) {
        return res.getString(id, args);
    }

    int dp(float n) {
        return (int) (n * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    GradientDrawable rounded(int fillColor, int strokeColor, float strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0 && strokeDp > 0) {
            d.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        }
        return d;
    }

    /** Interactive background with Material ripple and bold D-pad/TV focus border. */
    Drawable rippleRounded(int fillColor, int strokeColor, float strokeDp, float radiusDp) {
        int focusRing = (fillColor == ctaStartBg || fillColor == ctaStopBg)
                ? (dark ? Color.WHITE : Color.parseColor("#0F172A"))
                : accent;
        return focusableRounded(fillColor, strokeColor, strokeDp, radiusDp, focusRing);
    }

    /** Creates a StateListDrawable with a vivid focus stroke when focused by remote/keyboard. */
    Drawable focusableRounded(int fillColor, int strokeColor, float strokeDp, float radiusDp,
                              int focusStrokeColor) {
        GradientDrawable normalContent = rounded(fillColor, strokeColor, strokeDp, radiusDp);
        GradientDrawable mask = rounded(Color.WHITE, 0, 0, radiusDp);
        RippleDrawable normalRipple = new RippleDrawable(
                ColorStateList.valueOf(ripple), normalContent, mask);

        int focusedFill = fillColor == Color.TRANSPARENT ? accentSoft : fillColor;
        GradientDrawable focused = rounded(focusedFill, focusStrokeColor, 2.5f, radiusDp);
        RippleDrawable focusedRipple = new RippleDrawable(
                ColorStateList.valueOf(ripple), focused, mask);

        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, focusedRipple);
        states.addState(new int[]{}, normalRipple);
        return states;
    }

    Drawable icon(int drawableRes, int tintColor, int sizeDp) {
        Drawable raw = context.getDrawable(drawableRes);
        if (raw == null) return null;
        Drawable d = raw.mutate();
        d.setTint(tintColor);
        int px = dp(sizeDp);
        d.setBounds(0, 0, px, px);
        return d;
    }

    TextView text(CharSequence content, float sp, int color, boolean bold) {
        TextView v = new TextView(context);
        v.setText(content);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setLineSpacing(dp(2.5f), 1.1f);
        return v;
    }

    LinearLayout card() {
        LinearLayout p = new LinearLayout(context);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(18), dp(16), dp(18), dp(16));
        p.setBackground(rounded(panel, border, 1, 16));
        return p;
    }

    LinearLayout row() {
        LinearLayout p = new LinearLayout(context);
        p.setOrientation(LinearLayout.HORIZONTAL);
        p.setGravity(Gravity.CENTER_VERTICAL);
        return p;
    }

    void add(LinearLayout parent, View child, float topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        parent.addView(child, lp);
    }

    void weighted(LinearLayout r, View child, float startDp, float endDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(dp(startDp));
        lp.setMarginEnd(dp(endDp));
        r.addView(child, lp);
    }

    /** Header icon button with crisp border/fill contrast and 48dp minimum touch target. */
    LinearLayout headerIconButton(int iconRes, String contentDesc, View.OnClickListener onClick) {
        LinearLayout box = new LinearLayout(context);
        box.setGravity(Gravity.CENTER);
        box.setMinimumWidth(dp(48));
        box.setMinimumHeight(dp(48));
        box.setClickable(true);
        box.setFocusable(true);
        box.setContentDescription(contentDesc);
        box.setBackground(rippleRounded(panel, controlBorder, 1, 12));
        ImageView iv = new ImageView(context);
        iv.setImageDrawable(icon(iconRes, fg, 20));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(iv, new LinearLayout.LayoutParams(dp(20), dp(20)));
        box.setOnClickListener(onClick);
        return box;
    }

    /** Header text toggle button (e.g., EN/VI) with high-contrast border and 48dp touch target. */
    TextView headerTextButton(String label, String contentDesc, View.OnClickListener onClick) {
        TextView tv = text(label, 13, fg, true);
        tv.setGravity(Gravity.CENTER);
        tv.setMinWidth(dp(48));
        tv.setMinimumWidth(dp(48));
        tv.setMinHeight(dp(48));
        tv.setMinimumHeight(dp(48));
        tv.setPadding(dp(10), 0, dp(10), 0);
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setContentDescription(contentDesc);
        tv.setBackground(rippleRounded(panel, controlBorder, 1, 12));
        tv.setOnClickListener(onClick);
        return tv;
    }

    /** Accessible outlined action button with leading icon and 48dp minimum height. */
    LinearLayout outlinedActionButton(int iconRes, String label, View.OnClickListener onClick) {
        LinearLayout btn = row();
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(48));
        btn.setPadding(dp(12), dp(10), dp(12), dp(10));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setBackground(rippleRounded(panelAlt, controlBorder, 1, 12));
        ImageView iv = new ImageView(context);
        iv.setImageDrawable(icon(iconRes, fg, 18));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconLp.setMarginEnd(dp(8));
        btn.addView(iv, iconLp);
        TextView tv = text(label, 14, fg, true);
        tv.setMaxLines(2);
        tv.setGravity(Gravity.CENTER);
        btn.addView(tv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        btn.setOnClickListener(onClick);
        return btn;
    }

    /** Solid filled primary button with leading icon and 48dp minimum height. */
    LinearLayout filledButton(int iconRes, String label, int bgColor, int fgColor,
                              float minHeightDp, float textSp, View.OnClickListener onClick) {
        LinearLayout btn = row();
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(minHeightDp));
        btn.setPadding(dp(16), dp(12), dp(16), dp(12));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setBackground(rippleRounded(bgColor, 0, 0, 14));
        ImageView iv = new ImageView(context);
        iv.setImageDrawable(icon(iconRes, fgColor, 20));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(20), dp(20));
        iconLp.setMarginEnd(dp(10));
        btn.addView(iv, iconLp);
        TextView tv = text(label, textSp, fgColor, true);
        tv.setMaxLines(2);
        tv.setGravity(Gravity.CENTER);
        btn.addView(tv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        btn.setOnClickListener(onClick);
        return btn;
    }

    /** Numbered step row with generous spacing and circular step badge. */
    LinearLayout stepRow(int number, String content) {
        LinearLayout r = new LinearLayout(context);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.TOP);

        TextView badge = text(String.valueOf(number), 13, accentOnSoft, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(rounded(accentSoft, 0, 0, 14));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(dp(26), dp(26));
        badgeLp.setMarginEnd(dp(12));
        badgeLp.topMargin = dp(2);
        r.addView(badge, badgeLp);

        TextView label = text(content, 14, muted, false);
        label.setLineSpacing(dp(3), 1.2f);
        r.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }

    View divider() {
        View v = new View(context);
        v.setBackgroundColor(border);
        return v;
    }

    /** Displays the 6-item Theme Selector dropdown menu anchored beneath the Palette button. */
    PopupWindow showThemeMenu(View anchor, OnThemeSelected onSelect) {
        LinearLayout menu = new LinearLayout(context);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(8), dp(8), dp(8), dp(8));
        menu.setBackground(rounded(panel, controlBorder, 1, 16));
        menu.setElevation(dp(10));

        TextView heading = text(str(R.string.theme_menu_title), 12, muted, true);
        heading.setPadding(dp(12), dp(6), dp(12), dp(6));
        menu.addView(heading);

        int maxWidth = Math.min(dp(296),
                (int) (context.getResources().getDisplayMetrics().widthPixels * 0.88f));
        PopupWindow popup = new PopupWindow(menu, maxWidth,
                LinearLayout.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(10));

        ThemeMode[] modes = ThemeMode.values();
        for (int i = 0; i < modes.length; i++) {
            ThemeMode mode = modes[i];
            boolean isSelected = mode == selectedMode;
            if (i == 4) {
                LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
                divLp.topMargin = dp(4);
                divLp.bottomMargin = dp(4);
                menu.addView(divider(), divLp);
            }

            LinearLayout item = row();
            item.setMinimumHeight(dp(48));
            item.setPadding(dp(12), dp(8), dp(12), dp(8));
            item.setClickable(true);
            item.setFocusable(true);
            item.setSelected(isSelected);
            item.setBackground(rippleRounded(isSelected ? accentSoft : Color.TRANSPARENT, 0, 0, 12));

            String label = str(mode.labelRes);
            item.setContentDescription(isSelected
                    ? label + ", " + str(R.string.theme_selected_suffix)
                    : label);

            // Color swatch badge
            View swatch = new View(context);
            swatch.setBackground(swatchDrawable(mode));
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(20), dp(20));
            swLp.setMarginEnd(dp(12));
            item.addView(swatch, swLp);

            // Label (+ schedule hint for AUTO_TIME)
            LinearLayout textCol = new LinearLayout(context);
            textCol.setOrientation(LinearLayout.VERTICAL);
            TextView title = text(label, 14, isSelected ? accentOnSoft : fg, isSelected);
            textCol.addView(title);
            if (mode == ThemeMode.AUTO_TIME) {
                TextView hint = text(str(R.string.theme_auto_hint), 11,
                        isSelected ? accentOnSoft : muted, false);
                hint.setLineSpacing(dp(1.5f), 1.05f);
                textCol.addView(hint);
            }
            item.addView(textCol, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            // Checkmark indicator
            ImageView check = new ImageView(context);
            check.setImageDrawable(icon(R.drawable.ic_check, accentOnSoft, 20));
            check.setVisibility(isSelected ? View.VISIBLE : View.INVISIBLE);
            check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams ckLp = new LinearLayout.LayoutParams(dp(20), dp(20));
            ckLp.setMarginStart(dp(8));
            item.addView(check, ckLp);

            item.setOnClickListener(v -> {
                popup.dismiss();
                if (onSelect != null) onSelect.onSelected(mode);
            });
            menu.addView(item, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        popup.showAsDropDown(anchor, -(maxWidth - anchor.getWidth()), dp(6), Gravity.START);
        return popup;
    }

    private Drawable swatchDrawable(ThemeMode mode) {
        switch (mode) {
            case DAY:
                return rounded(Color.parseColor("#0369A1"), Color.parseColor("#CBD5E1"), 1.2f, 10);
            case NIGHT:
                return rounded(Color.parseColor("#0F172A"), Color.parseColor("#3B82F6"), 2f, 10);
            case DAWN:
                return rounded(Color.parseColor("#0F766E"), Color.parseColor("#CCFBF1"), 2f, 10);
            case DUSK:
                return rounded(Color.parseColor("#292524"), Color.parseColor("#2DD4BF"), 2f, 10);
            case AUTO_TIME:
                GradientDrawable auto = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{Color.parseColor("#0F766E"), Color.parseColor("#0369A1"),
                                Color.parseColor("#1C1917")});
                auto.setCornerRadius(dp(10));
                auto.setStroke(Math.max(1, dp(1)), controlBorder);
                return auto;
            case SYSTEM:
            default:
                GradientDrawable sys = new GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{Color.parseColor("#F1F5F9"), Color.parseColor("#0F172A")});
                sys.setCornerRadius(dp(10));
                sys.setStroke(Math.max(1, dp(1)), controlBorder);
                return sys;
        }
    }

    /** Creates a themed modal dialog matching active theme surfaces and borders. */
    Dialog createDialog(String title, View body, String positiveLabel, Runnable onPositive,
                        String negativeLabel) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(context);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(20), dp(20), dp(20), dp(16));
        outer.setBackground(rounded(panel, border, 1, 20));

        TextView titleView = text(title, 18, fg, true);
        outer.addView(titleView);

        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(12);
        outer.addView(body, bodyLp);

        LinearLayout actions = row();
        actions.setGravity(Gravity.END);
        if (negativeLabel != null) {
            TextView neg = text(negativeLabel, 14, muted, true);
            neg.setGravity(Gravity.CENTER);
            neg.setMinHeight(dp(48));
            neg.setPadding(dp(16), 0, dp(16), 0);
            neg.setClickable(true);
            neg.setFocusable(true);
            neg.setBackground(rippleRounded(Color.TRANSPARENT, 0, 0, 12));
            neg.setOnClickListener(v -> dialog.dismiss());
            actions.addView(neg);
        }
        TextView pos = text(positiveLabel, 14, ctaStartFg, true);
        pos.setGravity(Gravity.CENTER);
        pos.setMinHeight(dp(48));
        pos.setPadding(dp(20), 0, dp(20), 0);
        pos.setClickable(true);
        pos.setFocusable(true);
        pos.setBackground(rippleRounded(ctaStartBg, 0, 0, 12));
        pos.setOnClickListener(v -> {
            dialog.dismiss();
            if (onPositive != null) onPositive.run();
        });
        LinearLayout.LayoutParams posLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        posLp.setMarginStart(dp(8));
        actions.addView(pos, posLp);
        add(outer, actions, 18);

        dialog.setContentView(outer);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = (int) (context.getResources().getDisplayMetrics().widthPixels * 0.9f);
            w.setLayout(width, LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }
}
