package com.foldersorter.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Stores the category -> extensions mapping. Anything unmatched goes to "Other". */
public class CategoryStore {

    public static final String OTHER = "Other";
    private static final String PREFS = "categories";
    private static final String KEY = "list";

    public static class Category {
        public String name;
        public LinkedHashSet<String> exts = new LinkedHashSet<String>();

        public Category(String name, String... exts) {
            this.name = name;
            for (String e : exts) this.exts.add(e);
        }
    }

    public static List<Category> defaults() {
        List<Category> list = new ArrayList<Category>();
        list.add(new Category("Images", "jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif",
                "svg", "tif", "tiff", "ico", "dng", "raw"));
        list.add(new Category("Videos", "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v",
                "3gp", "mpg", "mpeg", "ts"));
        list.add(new Category("Audio", "mp3", "wav", "flac", "aac", "ogg", "m4a", "wma", "opus",
                "amr", "mid", "midi"));
        list.add(new Category("Documents", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
                "odt", "ods", "odp", "txt", "rtf", "csv", "md", "epub", "json", "xml", "html", "htm"));
        list.add(new Category("Archives", "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst"));
        list.add(new Category("APKs", "apk", "xapk", "apks", "apkm"));
        return list;
    }

    public static List<Category> load(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String json = p.getString(KEY, null);
        if (json == null) return defaults();
        try {
            JSONArray arr = new JSONArray(json);
            List<Category> list = new ArrayList<Category>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Category c = new Category(o.getString("name"));
                JSONArray ex = o.getJSONArray("exts");
                for (int j = 0; j < ex.length(); j++) c.exts.add(ex.getString(j));
                list.add(c);
            }
            return list;
        } catch (Exception e) {
            return defaults();
        }
    }

    public static void save(Context ctx, List<Category> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Category c : list) {
                JSONObject o = new JSONObject();
                o.put("name", c.name);
                JSONArray ex = new JSONArray();
                for (String e : c.exts) ex.put(e);
                o.put("exts", ex);
                arr.put(o);
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static void reset(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply();
    }

    /** Parses "jpg, .PNG  webp" into a clean set of lowercase extensions. */
    public static LinkedHashSet<String> parseExts(String text) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        for (String raw : text.split("[\\s,;]+")) {
            String e = raw.trim().toLowerCase(Locale.ROOT);
            // Only the last part counts: "tar.gz" -> "gz", ".JPG" -> "jpg"
            int dot = e.lastIndexOf('.');
            if (dot >= 0) e = e.substring(dot + 1);
            if (e.length() > 0 && e.indexOf('/') < 0 && e.indexOf('\\') < 0) out.add(e);
        }
        return out;
    }

    /** Builds ext -> category name lookup. */
    public static Map<String, String> lookup(List<Category> list) {
        Map<String, String> m = new HashMap<String, String>();
        for (Category c : list) for (String e : c.exts) if (!m.containsKey(e)) m.put(e, c.name);
        return m;
    }

    /** Returns the extension (lowercase, no dot) or "" if none. */
    public static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0 || dot == fileName.length() - 1) return "";
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static Set<String> reservedNames() {
        return new LinkedHashSet<String>(Arrays.asList(OTHER.toLowerCase(Locale.ROOT)));
    }
}
