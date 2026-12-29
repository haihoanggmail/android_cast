package com.hachihi.cast;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.OpenableColumns;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Thread-safe LAN file transfer store with persistent local transfer history (zero permissions). */
final class FileTransferStore {
    static final FileTransferStore SHARED = new FileTransferStore();
    static final long MAX_FILE_BYTES = 200L * 1024L * 1024L;
    private static final int MAX_FILES = 60;
    private static final int MAX_HISTORY = 200;
    private static final int IO_BUFFER = 32 * 1024;

    static final class FileEntry {
        final String id;
        final String name;
        final String mime;
        final long sizeBytes;
        final String sender;
        final String direction; // "phone" or "pc"
        final long addedAtMs;
        final File file;

        FileEntry(String id, String name, String mime, long sizeBytes,
                  String sender, String direction, long addedAtMs, File file) {
            this.id = id;
            this.name = name;
            this.mime = mime;
            this.sizeBytes = sizeBytes;
            this.sender = sender;
            this.direction = direction;
            this.addedAtMs = addedAtMs;
            this.file = file;
        }
    }

    static final class HistoryEntry {
        final String id;
        final String fileName;
        final long sizeBytes;
        final String fromDevice;
        final String toDevice;
        final long timestampMs;
        final boolean success;
        final String errorMessage;

        HistoryEntry(String id, String fileName, long sizeBytes, String fromDevice,
                     String toDevice, long timestampMs, boolean success, String errorMessage) {
            this.id = id;
            this.fileName = fileName;
            this.sizeBytes = sizeBytes;
            this.fromDevice = fromDevice;
            this.toDevice = toDevice;
            this.timestampMs = timestampMs;
            this.success = success;
            this.errorMessage = errorMessage == null ? "" : errorMessage;
        }
    }

    static final class Snapshot {
        final long version;
        final List<FileEntry> files;
        final List<HistoryEntry> history;

        Snapshot(long version, List<FileEntry> files, List<HistoryEntry> history) {
            this.version = version;
            this.files = files;
            this.history = history;
        }
    }

    private final SecureRandom random = new SecureRandom();
    private final List<FileEntry> files = new ArrayList<>();
    private final List<HistoryEntry> history = new ArrayList<>();
    private File storageDir;
    private File historyFile;
    private File filesIndexFile;
    private boolean initialized;
    private long version = 1;

    static String androidDeviceName() {
        String model = Build.MODEL;
        if (model == null || model.trim().isEmpty()) return "Android";
        return "Android (" + model.trim() + ")";
    }

    static String sanitizeName(String raw) {
        if (raw == null) return "file";
        String s = raw.replace('\\', '/');
        int slash = s.lastIndexOf('/');
        if (slash >= 0) s = s.substring(slash + 1);
        s = s.replaceAll("[\\p{Cntrl}\"<>:|?*]+", "_").trim();
        while (s.contains("..")) s = s.replace("..", ".");
        if (s.isEmpty() || ".".equals(s)) s = "file";
        if (s.length() > 120) {
            int dot = s.lastIndexOf('.');
            if (dot > 0 && s.length() - dot <= 12) {
                String ext = s.substring(dot);
                s = s.substring(0, 120 - ext.length()) + ext;
            } else {
                s = s.substring(0, 120);
            }
        }
        return s;
    }

    static String sanitizeLabel(String raw, String fallback) {
        if (raw == null) return fallback;
        String s = raw.replaceAll("[\\p{Cntrl}]+", " ").trim();
        if (s.isEmpty()) return fallback;
        return s.length() > 60 ? s.substring(0, 60) : s;
    }

    static String formatSize(long bytes) {
        if (bytes < 0) bytes = 0;
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    static String formatTime(long ms) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).format(new Date(ms));
    }

    private String newId() {
        byte[] b = new byte[8];
        random.nextBytes(b);
        StringBuilder sb = new StringBuilder(16);
        for (byte v : b) sb.append(String.format(Locale.US, "%02x", v & 255));
        return sb.toString();
    }

    synchronized void init(Context context) {
        if (initialized || context == null) return;
        File base = new File(context.getApplicationContext().getFilesDir(), "lan_transfer");
        storageDir = new File(base, "files");
        if (!storageDir.exists()) //noinspection ResultOfMethodCallIgnored
            storageDir.mkdirs();
        historyFile = new File(base, "history.json");
        filesIndexFile = new File(base, "files_index.json");
        loadHistoryLocked();
        loadFilesIndexLocked();
        initialized = true;
    }

    private String readText(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private void writeText(File f, String content) {
        if (f == null) return;
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (IOException ignored) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return;
        }
        //noinspection ResultOfMethodCallIgnored
        tmp.renameTo(f);
    }

    private void loadHistoryLocked() {
        history.clear();
        if (historyFile == null || !historyFile.exists()) return;
        try {
            JSONArray arr = new JSONArray(readText(historyFile));
            for (int i = 0; i < arr.length() && history.size() < MAX_HISTORY; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                history.add(new HistoryEntry(
                        o.optString("id", newId()),
                        o.optString("fileName", "file"),
                        Math.max(0, o.optLong("sizeBytes", 0)),
                        o.optString("from", "—"),
                        o.optString("to", "—"),
                        o.optLong("ts", 0),
                        o.optBoolean("ok", false),
                        o.optString("error", "")));
            }
        } catch (Exception ignored) {}
    }

    private void saveHistoryLocked() {
        JSONArray arr = new JSONArray();
        try {
            for (HistoryEntry h : history) {
                arr.put(new JSONObject()
                        .put("id", h.id)
                        .put("fileName", h.fileName)
                        .put("sizeBytes", h.sizeBytes)
                        .put("from", h.fromDevice)
                        .put("to", h.toDevice)
                        .put("ts", h.timestampMs)
                        .put("ok", h.success)
                        .put("error", h.errorMessage));
            }
        } catch (Exception ignored) {}
        writeText(historyFile, arr.toString());
    }

    private void loadFilesIndexLocked() {
        files.clear();
        if (filesIndexFile == null || !filesIndexFile.exists() || storageDir == null) return;
        try {
            JSONArray arr = new JSONArray(readText(filesIndexFile));
            for (int i = 0; i < arr.length() && files.size() < MAX_FILES; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "");
                if (!id.matches("[a-f0-9]{16}")) continue;
                File blob = new File(storageDir, id + ".bin");
                if (!blob.isFile()) continue;
                files.add(new FileEntry(
                        id,
                        sanitizeName(o.optString("name", "file")),
                        o.optString("mime", "application/octet-stream"),
                        blob.length(),
                        sanitizeLabel(o.optString("sender", "—"), "—"),
                        "pc".equals(o.optString("direction")) ? "pc" : "phone",
                        o.optLong("ts", blob.lastModified()),
                        blob));
            }
        } catch (Exception ignored) {}
    }

    private void saveFilesIndexLocked() {
        JSONArray arr = new JSONArray();
        try {
            for (FileEntry e : files) {
                arr.put(new JSONObject()
                        .put("id", e.id)
                        .put("name", e.name)
                        .put("mime", e.mime)
                        .put("sizeBytes", e.sizeBytes)
                        .put("sender", e.sender)
                        .put("direction", e.direction)
                        .put("ts", e.addedAtMs));
            }
        } catch (Exception ignored) {}
        writeText(filesIndexFile, arr.toString());
    }

    private void appendHistoryLocked(String fileName, long sizeBytes, String from,
                                     String to, boolean success, String errorMessage) {
        history.add(0, new HistoryEntry(newId(), sanitizeName(fileName), Math.max(0, sizeBytes),
                sanitizeLabel(from, "—"), sanitizeLabel(to, "—"),
                System.currentTimeMillis(), success, errorMessage));
        while (history.size() > MAX_HISTORY) {
            history.remove(history.size() - 1);
        }
        saveHistoryLocked();
        version++;
    }

    private void addFileEntryLocked(FileEntry entry) {
        files.add(0, entry);
        while (files.size() > MAX_FILES) {
            FileEntry dropped = files.remove(files.size() - 1);
            //noinspection ResultOfMethodCallIgnored
            dropped.file.delete();
        }
        saveFilesIndexLocked();
        version++;
    }

    synchronized void recordHistory(String fileName, long sizeBytes, String from,
                                    String to, boolean success, String errorMessage) {
        appendHistoryLocked(fileName, sizeBytes, from, to, success, errorMessage);
    }

    private String queryDisplayName(Context context, Uri uri) {
        Cursor c = null;
        try {
            c = context.getContentResolver().query(
                    uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String name = c.getString(0);
                if (name != null && !name.trim().isEmpty()) return name;
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        String last = uri.getLastPathSegment();
        return last == null ? "file" : last;
    }

    /** Copies a user-picked SAF document into private app storage for LAN sharing. */
    FileEntry addFromAndroid(Context context, Uri uri, String targetLabel) throws IOException {
        init(context);
        String name = sanitizeName(queryDisplayName(context, uri));
        String mime = context.getContentResolver().getType(uri);
        if (mime == null || mime.trim().isEmpty()) mime = "application/octet-stream";
        String from = androidDeviceName();
        String id = newId();
        File dest = new File(storageDir, id + ".bin");
        File tmp = new File(storageDir, id + ".tmp");
        long total = 0;

        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot read selected file");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[IO_BUFFER];
                int n;
                while ((n = in.read(buf)) != -1) {
                    total += n;
                    if (total > MAX_FILE_BYTES) {
                        throw new IOException("File exceeds 200 MB limit");
                    }
                    out.write(buf, 0, n);
                }
            }
            if (!tmp.renameTo(dest)) {
                throw new IOException("Could not save staged file");
            }
            FileEntry entry = new FileEntry(id, name, mime, total, from, "phone",
                    System.currentTimeMillis(), dest);
            synchronized (this) {
                addFileEntryLocked(entry);
                appendHistoryLocked(name, total, from, targetLabel, true, "");
            }
            return entry;
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            synchronized (this) {
                appendHistoryLocked(name, total, from, targetLabel, false, e.getMessage());
            }
            throw e;
        }
    }

    /** Streams an HTTP upload body of exact length into private storage and logs history. */
    FileEntry saveUploadStream(Context context, InputStream in, long contentLength,
                               String rawName, String mime, String senderLabel,
                               String receiverLabel) throws IOException {
        init(context);
        String name = sanitizeName(rawName);
        String safeSender = sanitizeLabel(senderLabel, "PC");
        String safeReceiver = sanitizeLabel(receiverLabel, androidDeviceName());
        if (contentLength <= 0) {
            synchronized (this) {
                appendHistoryLocked(name, 0, safeSender, safeReceiver, false, "Empty file");
            }
            throw new IOException("Empty file");
        }
        if (contentLength > MAX_FILE_BYTES) {
            synchronized (this) {
                appendHistoryLocked(name, contentLength, safeSender, safeReceiver,
                        false, "File exceeds 200 MB limit");
            }
            throw new IOException("File exceeds 200 MB limit");
        }
        if (mime == null || mime.trim().isEmpty()) mime = "application/octet-stream";
        String id = newId();
        File dest = new File(storageDir, id + ".bin");
        File tmp = new File(storageDir, id + ".tmp");
        long written = 0;

        try {
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[IO_BUFFER];
                long remaining = contentLength;
                while (remaining > 0) {
                    int want = (int) Math.min(buf.length, remaining);
                    int n = in.read(buf, 0, want);
                    if (n == -1) throw new IOException("Upload interrupted");
                    out.write(buf, 0, n);
                    written += n;
                    remaining -= n;
                }
            }
            if (!tmp.renameTo(dest)) {
                throw new IOException("Could not finalize upload");
            }
            FileEntry entry = new FileEntry(id, name, mime, written, safeSender, "pc",
                    System.currentTimeMillis(), dest);
            synchronized (this) {
                addFileEntryLocked(entry);
                appendHistoryLocked(name, written, safeSender, safeReceiver, true, "");
            }
            return entry;
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            synchronized (this) {
                appendHistoryLocked(name, written, safeSender, safeReceiver, false, e.getMessage());
            }
            throw e;
        }
    }

    /** Exports a stored file to a user-chosen SAF destination URI (zero permissions). */
    void exportToAndroidUri(Context context, String fileId, Uri destUri,
                            String targetLabel) throws IOException {
        init(context);
        FileEntry entry = findFile(fileId);
        if (entry == null || !entry.file.isFile()) {
            recordHistory("file", 0, "—", targetLabel, false, "File not found");
            throw new IOException("File not found");
        }
        long copied = 0;
        try (FileInputStream in = new FileInputStream(entry.file);
             OutputStream out = context.getContentResolver().openOutputStream(destUri)) {
            if (out == null) throw new IOException("Cannot write destination file");
            byte[] buf = new byte[IO_BUFFER];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                copied += n;
            }
            out.flush();
            recordHistory(entry.name, copied, entry.sender, targetLabel, true, "");
        } catch (IOException e) {
            recordHistory(entry.name, copied, entry.sender, targetLabel, false, e.getMessage());
            throw e;
        }
    }

    synchronized FileEntry findFile(String id) {
        if (id == null) return null;
        for (FileEntry e : files) {
            if (id.equals(e.id)) return e;
        }
        return null;
    }

    synchronized boolean removeFile(String id) {
        if (id == null) return false;
        for (int i = 0; i < files.size(); i++) {
            FileEntry e = files.get(i);
            if (id.equals(e.id)) {
                files.remove(i);
                //noinspection ResultOfMethodCallIgnored
                e.file.delete();
                saveFilesIndexLocked();
                version++;
                return true;
            }
        }
        return false;
    }

    synchronized void clearHistory() {
        history.clear();
        saveHistoryLocked();
        version++;
    }

    synchronized long version() {
        return version;
    }

    synchronized Snapshot snapshot() {
        return new Snapshot(
                version,
                Collections.unmodifiableList(new ArrayList<>(files)),
                Collections.unmodifiableList(new ArrayList<>(history)));
    }

    synchronized JSONObject snapshotJson(long sinceVersion) {
        JSONObject out = new JSONObject();
        try {
            out.put("version", version);
            if (sinceVersion == version) {
                out.put("unchanged", true);
                return out;
            }
            JSONArray fileArr = new JSONArray();
            for (FileEntry e : files) {
                fileArr.put(new JSONObject()
                        .put("id", e.id)
                        .put("name", e.name)
                        .put("mime", e.mime)
                        .put("sizeBytes", e.sizeBytes)
                        .put("sender", e.sender)
                        .put("direction", e.direction)
                        .put("addedAtMs", e.addedAtMs));
            }
            JSONArray histArr = new JSONArray();
            for (HistoryEntry h : history) {
                histArr.put(new JSONObject()
                        .put("id", h.id)
                        .put("fileName", h.fileName)
                        .put("sizeBytes", h.sizeBytes)
                        .put("from", h.fromDevice)
                        .put("to", h.toDevice)
                        .put("ts", h.timestampMs)
                        .put("ok", h.success)
                        .put("error", h.errorMessage));
            }
            out.put("files", fileArr);
            out.put("history", histArr);
        } catch (Exception ignored) {}
        return out;
    }
}
