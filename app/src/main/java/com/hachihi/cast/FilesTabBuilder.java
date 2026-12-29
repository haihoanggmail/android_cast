package com.hachihi.cast;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/** Builds the dedicated LAN File Transfer tab with separate file list and transfer history. */
final class FilesTabBuilder {
    interface Callbacks {
        void onPickFileToSend();
        void onSaveFile(FileTransferStore.FileEntry entry);
        void onDeleteFile(FileTransferStore.FileEntry entry);
        void onClearHistory();
        void onSubTabChanged(int subTab);
    }

    static final int SUBTAB_LIST = 0;
    static final int SUBTAB_HISTORY = 1;

    private FilesTabBuilder() {}

    static void populate(LinearLayout root, UiTheme ui, int subTab, Callbacks cb) {
        root.removeAllViews();
        FileTransferStore.Snapshot snap = FileTransferStore.SHARED.snapshot();

        // Top action & status card
        LinearLayout hero = ui.card();
        hero.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        hero.addView(ui.text(ui.str(R.string.files_header_title), 18, ui.fg, true));

        String statusText;
        int statusColor;
        if ("VIEWER".equals(CastService.status)) {
            statusText = ui.str(R.string.files_header_active,
                    Math.max(1, CastService.viewers), CastService.maxViewers);
            statusColor = ui.success;
        } else if (CastService.running) {
            statusText = ui.str(R.string.files_header_waiting, CastService.maxViewers);
            statusColor = ui.accentOnSoft;
        } else {
            statusText = ui.str(R.string.files_header_idle);
            statusColor = ui.muted;
        }
        ui.add(hero, ui.text(statusText, 13, statusColor, false), 4);

        LinearLayout sendBtn = ui.row();
        sendBtn.setGravity(Gravity.CENTER);
        sendBtn.setMinimumHeight(ui.dp(48));
        sendBtn.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        sendBtn.setClickable(true);
        sendBtn.setFocusable(true);
        sendBtn.setBackground(ui.rippleRounded(ui.ctaStartBg, 0, 0, 12));
        ImageView sendIcon = new ImageView(ui.context);
        sendIcon.setImageDrawable(ui.icon(R.drawable.ic_upload, ui.ctaStartFg, 18));
        sendIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams siLp = new LinearLayout.LayoutParams(ui.dp(18), ui.dp(18));
        siLp.setMarginEnd(ui.dp(8));
        sendBtn.addView(sendIcon, siLp);
        sendBtn.addView(ui.text(ui.str(R.string.files_send_btn), 14, ui.ctaStartFg, true));
        sendBtn.setOnClickListener(v -> cb.onPickFileToSend());
        ui.add(hero, sendBtn, 12);

        TextView limitNote = ui.text(ui.str(R.string.files_limit_note), 12, ui.muted, false);
        ui.add(hero, limitNote, 8);
        ui.add(root, hero, 8);

        // Sub-tab switcher: Files List | Transfer History
        LinearLayout switcher = ui.row();
        switcher.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        switcher.setBackground(ui.rounded(ui.panelAlt, ui.border, 1, 14));

        switcher.addView(subTabButton(ui,
                        ui.str(R.string.files_subtab_list, snap.files.size()),
                        subTab == SUBTAB_LIST,
                        v -> cb.onSubTabChanged(SUBTAB_LIST)),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        switcher.addView(subTabButton(ui,
                        ui.str(R.string.files_subtab_history, snap.history.size()),
                        subTab == SUBTAB_HISTORY,
                        v -> cb.onSubTabChanged(SUBTAB_HISTORY)),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ui.add(root, switcher, 12);

        if (subTab == SUBTAB_LIST) {
            renderFilesList(root, ui, snap.files, cb);
        } else {
            renderHistoryList(root, ui, snap.history, cb);
        }
    }

    private static TextView subTabButton(UiTheme ui, String label, boolean active,
                                         View.OnClickListener onClick) {
        TextView btn = ui.text(label, 13, active ? ui.accentOnSoft : ui.muted, active);
        btn.setGravity(Gravity.CENTER);
        btn.setMinHeight(ui.dp(48));
        btn.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setTypeface(Typeface.DEFAULT, active ? Typeface.BOLD : Typeface.NORMAL);
        btn.setBackground(ui.rippleRounded(
                active ? ui.accentSoft : Color.TRANSPARENT,
                active ? ui.accent : 0, active ? 1f : 0f, 10));
        btn.setOnClickListener(onClick);
        return btn;
    }

    private static void renderFilesList(LinearLayout root, UiTheme ui,
                                        List<FileTransferStore.FileEntry> files,
                                        Callbacks cb) {
        if (files.isEmpty()) {
            LinearLayout empty = ui.card();
            empty.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20));
            empty.setGravity(Gravity.CENTER);
            TextView msg = ui.text(ui.str(R.string.files_empty_list), 13, ui.muted, false);
            msg.setGravity(Gravity.CENTER);
            empty.addView(msg);
            ui.add(root, empty, 12);
            return;
        }
        int dangerFg = ui.dark ? Color.parseColor("#FCA5A5") : Color.parseColor("#B91C1C");
        for (FileTransferStore.FileEntry entry : files) {
            LinearLayout card = ui.card();
            card.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14));
            LinearLayout topRow = ui.row();
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            boolean fromPhone = "phone".equals(entry.direction);
            ImageView icon = new ImageView(ui.context);
            icon.setImageDrawable(ui.icon(
                    fromPhone ? R.drawable.ic_upload : R.drawable.ic_download,
                    fromPhone ? ui.accentOnSoft : ui.success, 22));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout iconWrap = new LinearLayout(ui.context);
            iconWrap.setGravity(Gravity.CENTER);
            iconWrap.setBackground(ui.rounded(fromPhone ? ui.accentSoft : ui.successSoft, 0, 0, 12));
            LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40));
            wrapLp.setMarginEnd(ui.dp(12));
            iconWrap.addView(icon, new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)));
            topRow.addView(iconWrap, wrapLp);

            LinearLayout info = new LinearLayout(ui.context);
            info.setOrientation(LinearLayout.VERTICAL);
            TextView nameView = ui.text(entry.name, 14, ui.fg, true);
            nameView.setSingleLine(true);
            nameView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            info.addView(nameView);

            String dirLabel = ui.str(fromPhone ? R.string.files_dir_sent : R.string.files_dir_received);
            String meta = dirLabel + " • " + FileTransferStore.formatSize(entry.sizeBytes)
                    + " • " + entry.sender;
            TextView metaView = ui.text(meta, 12, ui.muted, false);
            info.addView(metaView);
            topRow.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(topRow);

            LinearLayout actions = ui.row();
            actions.setGravity(Gravity.END);
            LinearLayout saveBtn = smallActionButton(ui, R.drawable.ic_download,
                    ui.str(R.string.files_save_btn), ui.str(R.string.cd_files_save),
                    ui.accentOnSoft, ui.accentSoft, ui.accent, v -> cb.onSaveFile(entry));
            LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            saveLp.setMarginEnd(ui.dp(8));
            actions.addView(saveBtn, saveLp);

            LinearLayout delBtn = smallActionButton(ui, R.drawable.ic_delete,
                    ui.str(R.string.files_delete_btn), ui.str(R.string.cd_files_delete),
                    dangerFg, Color.TRANSPARENT, ui.controlBorder, v -> cb.onDeleteFile(entry));
            actions.addView(delBtn);
            ui.add(card, actions, 10);
            ui.add(root, card, 10);
        }
    }

    private static void renderHistoryList(LinearLayout root, UiTheme ui,
                                          List<FileTransferStore.HistoryEntry> history,
                                          Callbacks cb) {
        if (history.isEmpty()) {
            LinearLayout empty = ui.card();
            empty.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20));
            empty.setGravity(Gravity.CENTER);
            TextView msg = ui.text(ui.str(R.string.files_empty_history), 13, ui.muted, false);
            msg.setGravity(Gravity.CENTER);
            empty.addView(msg);
            ui.add(root, empty, 12);
            return;
        }
        int dangerFg = ui.dark ? Color.parseColor("#FCA5A5") : Color.parseColor("#B91C1C");
        int dangerBg = ui.dark ? Color.parseColor("#450A0A") : Color.parseColor("#FEE2E2");
        LinearLayout bar = ui.row();
        bar.setGravity(Gravity.END);
        LinearLayout clearBtn = smallActionButton(ui, R.drawable.ic_delete,
                ui.str(R.string.files_clear_history), ui.str(R.string.files_clear_history),
                dangerFg, ui.panelAlt, ui.controlBorder, v -> cb.onClearHistory());
        bar.addView(clearBtn);
        ui.add(root, bar, 10);

        for (FileTransferStore.HistoryEntry h : history) {
            LinearLayout card = ui.card();
            card.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14));

            LinearLayout top = ui.row();
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView badge = ui.text(
                    ui.str(h.success ? R.string.files_status_ok : R.string.files_status_fail),
                    11, h.success ? ui.success : dangerFg, true);
            badge.setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4));
            badge.setBackground(ui.rounded(
                    h.success ? ui.successSoft : dangerBg, 0, 0, 12));
            top.addView(badge);

            View spacer = new View(ui.context);
            top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
            TextView ts = ui.text(FileTransferStore.formatTime(h.timestampMs), 11, ui.muted, false);
            top.addView(ts);
            card.addView(top);

            TextView name = ui.text(
                    h.fileName + "  (" + FileTransferStore.formatSize(h.sizeBytes) + ")",
                    14, ui.fg, true);
            ui.add(card, name, 8);

            TextView route = ui.text(
                    ui.str(R.string.files_route_label, h.fromDevice, h.toDevice),
                    12, ui.muted, false);
            ui.add(card, route, 4);

            if (!h.success && !h.errorMessage.isEmpty()) {
                TextView err = ui.text(
                        ui.str(R.string.files_error_reason, h.errorMessage),
                        12, dangerFg, false);
                ui.add(card, err, 4);
            }
            ui.add(root, card, 10);
        }
    }

    private static LinearLayout smallActionButton(UiTheme ui, int iconRes, String label,
                                                  String contentDesc, int fg, int bg, int border,
                                                  View.OnClickListener onClick) {
        LinearLayout btn = ui.row();
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(ui.dp(48));
        btn.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setContentDescription(contentDesc);
        btn.setBackground(ui.rippleRounded(bg, border, 1, 10));
        ImageView iv = new ImageView(ui.context);
        iv.setImageDrawable(ui.icon(iconRes, fg, 16));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(ui.dp(16), ui.dp(16));
        ivLp.setMarginEnd(ui.dp(6));
        btn.addView(iv, ivLp);
        btn.addView(ui.text(label, 12, fg, true));
        btn.setOnClickListener(onClick);
        return btn;
    }
}
