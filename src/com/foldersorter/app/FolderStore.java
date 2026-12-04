package com.foldersorter.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** The list of folders to sort. Download is in it by default. */
public class FolderStore {

    private static final String PREFS = "folders";
    private static final String KEY = "list";

    public static class Folder {
        public String path;
        public boolean enabled;

        public Folder(String path, boolean enabled) {
            this.path = path;
            this.enabled = enabled;
        }
    }

    public static List<Folder> load(Context ctx) {
        String json = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null);
        List<Folder> list = new ArrayList<Folder>();
        if (json == null) {
            list.add(new Folder(MainActivity.downloads().getAbsolutePath(), true));
            return list;
        }
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new Folder(o.getString("path"), o.optBoolean("enabled", true)));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static void save(Context ctx, List<Folder> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Folder f : list) {
                JSONObject o = new JSONObject();
                o.put("path", f.path);
                o.put("enabled", f.enabled);
                arr.put(o);
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    /** Returns null if the folder can be added, otherwise the reason it can't. */
    public static String checkAddable(List<Folder> list, File dir) {
        String p;
        try {
            p = dir.getCanonicalPath();
        } catch (Exception e) {
            p = dir.getAbsolutePath();
        }
        if (p.contains("/Android/data") || p.contains("/Android/obb")) {
            return "Android doesn't let any app sort folders inside Android/data or Android/obb.";
        }
        for (Folder f : list) {
            if (samePath(f.path, p)) return "That folder is already in the list.";
        }
        if (!dir.canWrite()) return "This app can't write to that folder.";
        return null;
    }

    static boolean samePath(String a, String b) {
        try {
            return new File(a).getCanonicalPath().equalsIgnoreCase(new File(b).getCanonicalPath());
        } catch (Exception e) {
            return a.equalsIgnoreCase(b);
        }
    }

    /** "/storage/emulated/0/Documents/Inbox" -> "Internal storage / Documents / Inbox" */
    public static String pretty(Context ctx, String path) {
        String internal = android.os.Environment.getExternalStorageDirectory().getAbsolutePath();
        String rest;
        String vol;
        if (path.equals(internal) || path.startsWith(internal + "/")) {
            vol = "Internal storage";
            rest = path.substring(internal.length());
        } else if (path.startsWith("/storage/")) {
            String[] parts = path.substring("/storage/".length()).split("/", 2);
            vol = "SD card";
            rest = parts.length > 1 ? "/" + parts[1] : "";
        } else {
            return path;
        }
        if (rest.startsWith("/")) rest = rest.substring(1);
        return rest.length() == 0 ? vol : vol + " / " + rest.replace("/", " / ");
    }
}
