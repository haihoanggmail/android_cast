package com.hachihi.cast;

import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Builds the About, Quick Guide, Support, Feedback, and Terms tab view. */
final class AboutTabBuilder {
    interface Callbacks {
        void onDial(String uri, String displayNumber);
        void onOpenFeedbackForm();
        void onCopyDiagnostics();
        void onTermsToggled(boolean expanded);
    }

    private AboutTabBuilder() {}

    static void populate(LinearLayout root, UiTheme ui, boolean termsExpanded, Callbacks cb) {
        // Section heading
        TextView title = ui.text(ui.str(R.string.about_header_title), 21, ui.fg, true);
        ui.add(root, title, 14);
        ui.add(root, ui.text(ui.str(R.string.about_header_subtitle), 14, ui.muted, false), 4);

        // Card 1: Overview & Quick Guide
        LinearLayout overview = ui.card();
        ui.add(overview, ui.text(ui.str(R.string.card_overview_title), 16, ui.fg, true), 0);
        ui.add(overview, ui.text(ui.str(R.string.card_overview_desc), 14, ui.muted, false), 8);
        ui.add(overview, ui.stepRow(1, ui.str(R.string.about_step_1)), 14);
        ui.add(overview, ui.stepRow(2, ui.str(R.string.about_step_2)), 10);
        ui.add(overview, ui.stepRow(3, ui.str(R.string.about_step_3)), 10);

        LinearLayout tipBox = new LinearLayout(ui.context);
        tipBox.setOrientation(LinearLayout.VERTICAL);
        tipBox.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
        tipBox.setBackground(ui.rounded(ui.tipBg, ui.tipBorder, 1, 12));
        LinearLayout tipHeader = ui.row();
        ImageView tipIcon = new ImageView(ui.context);
        tipIcon.setImageDrawable(ui.icon(R.drawable.ic_help_tip, ui.accent, 18));
        tipIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams tipIconLp = new LinearLayout.LayoutParams(ui.dp(18), ui.dp(18));
        tipIconLp.setMarginEnd(ui.dp(8));
        tipHeader.addView(tipIcon, tipIconLp);
        tipHeader.addView(ui.text(ui.str(R.string.about_tips_title), 14, ui.accent, true));
        tipBox.addView(tipHeader);
        TextView tipBody = ui.text(ui.str(R.string.about_tips_body), 13, ui.fg, false);
        tipBody.setLineSpacing(ui.dp(3), 1.2f);
        ui.add(tipBox, tipBody, 6);
        ui.add(overview, tipBox, 14);
        ui.add(root, overview, 16);

        // Card 2: App Info & Support
        LinearLayout info = ui.card();
        ui.add(info, ui.text(ui.str(R.string.card_info_title), 16, ui.fg, true), 0);

        String versionValue = ui.str(R.string.info_version_value,
                BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE);
        ui.add(info, infoRow(ui, ui.str(R.string.info_version_label), versionValue), 10);
        addDivider(ui, info);
        ui.add(info, infoRow(ui, ui.str(R.string.info_org_label), ui.str(R.string.info_org_value)), 0);
        addDivider(ui, info);

        String hotlineDisplay = ui.str(R.string.info_hotline_display);
        String hotlineUri = ui.str(R.string.info_hotline_uri);
        if (ui.isTv) {
            ui.add(info, infoRow(ui, ui.str(R.string.info_hotline_label), hotlineDisplay), 0);
        } else {
            ui.add(info, dialRow(ui, ui.str(R.string.info_hotline_label), hotlineDisplay,
                    v -> cb.onDial(hotlineUri, hotlineDisplay)), 0);
        }
        addDivider(ui, info);

        String supportDisplay = ui.str(R.string.info_support_display);
        String supportUri = ui.str(R.string.info_support_uri);
        if (ui.isTv) {
            ui.add(info, infoRow(ui, ui.str(R.string.info_support_label), supportDisplay), 0);
        } else {
            ui.add(info, dialRow(ui, ui.str(R.string.info_support_label), supportDisplay,
                    v -> cb.onDial(supportUri, supportDisplay)), 0);
        }
        ui.add(root, info, 12);

        // Card 3: Feedback / Bug report (Google Form)
        LinearLayout feedback = ui.card();
        ui.add(feedback, ui.text(ui.str(R.string.card_feedback_title), 16, ui.fg, true), 0);
        ui.add(feedback, ui.text(ui.str(R.string.card_feedback_desc), 14, ui.muted, false), 6);
        LinearLayout sendBtn = ui.filledButton(
                R.drawable.ic_open_external,
                ui.str(R.string.action_send_feedback),
                ui.ctaStartBg,
                ui.ctaStartFg,
                52,
                15,
                v -> cb.onOpenFeedbackForm());
        ui.add(feedback, sendBtn, 14);
        LinearLayout diagBtn = ui.outlinedActionButton(
                R.drawable.ic_copy,
                ui.str(R.string.action_copy_diagnostics),
                v -> cb.onCopyDiagnostics());
        ui.add(feedback, diagBtn, 8);
        ui.add(root, feedback, 12);

        // Card 4: Terms of Use (Accordion)
        LinearLayout terms = ui.card();
        LinearLayout termsHeader = ui.row();
        termsHeader.setMinimumHeight(ui.dp(48));
        termsHeader.setClickable(true);
        termsHeader.setFocusable(true);
        termsHeader.setBackground(ui.rippleRounded(ui.panel, 0, 0, 12));
        termsHeader.setContentDescription(ui.str(
                termsExpanded ? R.string.cd_collapse_terms : R.string.cd_expand_terms));

        ImageView shield = new ImageView(ui.context);
        shield.setImageDrawable(ui.icon(R.drawable.ic_shield, ui.accent, 20));
        shield.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams shieldLp = new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20));
        shieldLp.setMarginEnd(ui.dp(10));
        termsHeader.addView(shield, shieldLp);

        TextView termsTitle = ui.text(ui.str(R.string.card_terms_title), 16, ui.fg, true);
        termsHeader.addView(termsTitle, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(ui.context);
        chevron.setImageDrawable(ui.icon(R.drawable.ic_chevron_down, ui.muted, 22));
        chevron.setRotation(termsExpanded ? 180f : 0f);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        termsHeader.addView(chevron, new LinearLayout.LayoutParams(ui.dp(22), ui.dp(22)));

        TextView termsBody = ui.text(ui.str(R.string.card_terms_body), 13.5f, ui.muted, false);
        termsBody.setLineSpacing(ui.dp(3.5f), 1.22f);
        termsBody.setVisibility(termsExpanded ? View.VISIBLE : View.GONE);

        final boolean[] expanded = {termsExpanded};
        termsHeader.setOnClickListener(v -> {
            expanded[0] = !expanded[0];
            termsBody.setVisibility(expanded[0] ? View.VISIBLE : View.GONE);
            chevron.animate().rotation(expanded[0] ? 180f : 0f).setDuration(180).start();
            termsHeader.setContentDescription(ui.str(
                    expanded[0] ? R.string.cd_collapse_terms : R.string.cd_expand_terms));
            cb.onTermsToggled(expanded[0]);
        });

        ui.add(terms, termsHeader, 0);
        ui.add(terms, termsBody, 6);
        ui.add(root, terms, 12);

        // Version footer (from BuildConfig)
        TextView footer = ui.text(
                ui.str(R.string.about_footer, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                12, ui.muted, false);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        ui.add(root, footer, 16);
    }

    private static LinearLayout infoRow(UiTheme ui, String label, String value) {
        LinearLayout r = new LinearLayout(ui.context);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, ui.dp(10), 0, ui.dp(10));
        r.addView(ui.text(label, 12, ui.muted, false));
        r.addView(ui.text(value, 15, ui.fg, true));
        return r;
    }

    private static LinearLayout dialRow(UiTheme ui, String label, String value,
                                        View.OnClickListener onClick) {
        LinearLayout r = ui.row();
        r.setMinimumHeight(ui.dp(56));
        r.setPadding(ui.dp(6), ui.dp(10), ui.dp(6), ui.dp(10));
        r.setClickable(true);
        r.setFocusable(true);
        r.setBackground(ui.rippleRounded(ui.panel, 0, 0, 10));
        r.setContentDescription(label + " " + value + ", " + ui.str(R.string.cd_dial_phone));

        LinearLayout texts = new LinearLayout(ui.context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(ui.text(label, 12, ui.muted, false));
        texts.addView(ui.text(value, 15, ui.accent, true));
        texts.addView(ui.text(ui.str(R.string.info_tap_to_call), 12, ui.muted, false));
        r.addView(texts, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout badge = new LinearLayout(ui.context);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(ui.rounded(ui.accentSoft, 0, 0, 20));
        ImageView phoneIcon = new ImageView(ui.context);
        phoneIcon.setImageDrawable(ui.icon(R.drawable.ic_phone, ui.accentOnSoft, 20));
        phoneIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        badge.addView(phoneIcon, new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)));
        r.addView(badge, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)));
        r.setOnClickListener(onClick);
        return r;
    }

    private static void addDivider(UiTheme ui, LinearLayout parent) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, ui.dp(0.8f)));
        parent.addView(ui.divider(), lp);
    }
}
