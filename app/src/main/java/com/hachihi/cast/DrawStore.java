package com.hachihi.cast;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Thread-safe in-memory stroke store shared between Android DrawActivity and CastServer. */
final class DrawStore {
    static final DrawStore SHARED = new DrawStore();
    static final int MAX_STROKES = 400;
    static final int MAX_POINTS = 600;
    static final float MIN_WIDTH = 0.002f;
    static final float MAX_WIDTH = 0.05f;

    static final class Stroke {
        final long id;
        final String color;
        final float width;
        final boolean eraser;
        final String author;
        final float[] points;

        Stroke(long id, String color, float width, boolean eraser, String author, float[] points) {
            this.id = id;
            this.color = color;
            this.width = width;
            this.eraser = eraser;
            this.author = author;
            this.points = points;
        }
    }

    static final class Snapshot {
        final long version;
        final List<Stroke> strokes;

        Snapshot(long version, List<Stroke> strokes) {
            this.version = version;
            this.strokes = strokes;
        }
    }

    private final List<Stroke> strokes = new ArrayList<>();
    private long nextId = 1;
    private long version = 1;

    static boolean isValidColor(String color) {
        return color != null && color.matches("^#[0-9a-fA-F]{6}$");
    }

    static float clamp01(float v) {
        if (!Float.isFinite(v)) return 0f;
        return Math.max(0f, Math.min(1f, v));
    }

    static float clampWidth(float w) {
        if (!Float.isFinite(w)) return 0.008f;
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, w));
    }

    synchronized long version() {
        return version;
    }

    synchronized Stroke addStroke(String color, float width, boolean eraser,
                                  String author, float[] rawPoints) {
        if (rawPoints == null || rawPoints.length < 2) return null;
        int pairs = Math.min(rawPoints.length / 2, MAX_POINTS);
        float[] clean = new float[pairs * 2];
        for (int i = 0; i < pairs * 2; i++) {
            clean[i] = clamp01(rawPoints[i]);
        }
        String safeColor = isValidColor(color) ? color : "#EF4444";
        String safeAuthor = "pc".equals(author) ? "pc" : "phone";
        Stroke stroke = new Stroke(nextId++, safeColor, clampWidth(width), eraser, safeAuthor, clean);
        if (strokes.size() >= MAX_STROKES) {
            strokes.remove(0);
        }
        strokes.add(stroke);
        version++;
        return stroke;
    }

    synchronized boolean undo(String author) {
        if (strokes.isEmpty()) return false;
        if (author == null) {
            strokes.remove(strokes.size() - 1);
            version++;
            return true;
        }
        for (int i = strokes.size() - 1; i >= 0; i--) {
            if (author.equals(strokes.get(i).author)) {
                strokes.remove(i);
                version++;
                return true;
            }
        }
        return false;
    }

    synchronized void clear() {
        if (strokes.isEmpty()) return;
        strokes.clear();
        version++;
    }

    synchronized void resetForNewSession() {
        strokes.clear();
        version++;
    }

    synchronized Snapshot snapshot() {
        return new Snapshot(version, Collections.unmodifiableList(new ArrayList<>(strokes)));
    }

    synchronized JSONObject snapshotJson(long sinceVersion) {
        JSONObject out = new JSONObject();
        try {
            out.put("version", version);
            if (sinceVersion == version) {
                out.put("unchanged", true);
                return out;
            }
            JSONArray arr = new JSONArray();
            for (Stroke s : strokes) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("color", s.color);
                o.put("width", s.width);
                o.put("eraser", s.eraser);
                o.put("author", s.author);
                JSONArray pts = new JSONArray();
                for (float p : s.points) pts.put(p);
                o.put("points", pts);
                arr.put(o);
            }
            out.put("strokes", arr);
        } catch (Exception ignored) {}
        return out;
    }
}
