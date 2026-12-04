package com.foldersorter.app;

import android.content.Context;
import android.media.MediaScannerConnection;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Moves the files directly inside a folder into category subfolders. */
public class Sorter {

    public interface Progress {
        void onProgress(int done, int total, String fileName);
    }

    public static class Result {
        public final LinkedHashMap<String, Integer> movedPerCategory = new LinkedHashMap<String, Integer>();
        public int moved, renamed, skipped, failed;
        public final List<String> errors = new ArrayList<String>();
    }

    /** Unfinished downloads and temp files are left alone. */
    private static final Set<String> SKIP_EXTS = new HashSet<String>();
    static {
        String[] s = {"crdownload", "part", "partial", "download", "tmp", "temp", "opdownload"};
        for (String e : s) SKIP_EXTS.add(e);
    }

    private final Context ctx;
    private final File root;

    public Sorter(Context ctx, File root) {
        this.ctx = ctx;
        this.root = root;
    }

    public Result run(Progress progress) throws Exception {
        Result res = new Result();
        Map<String, String> lookup = CategoryStore.lookup(CategoryStore.load(ctx));

        File[] children = root.listFiles();
        if (children == null) throw new IllegalStateException("can't read " + root.getPath());

        Map<String, File> dirs = new HashMap<String, File>();   // lowercase name -> folder
        List<File> files = new ArrayList<File>();
        for (File f : children) {
            if (f.isDirectory()) dirs.put(f.getName().toLowerCase(Locale.ROOT), f);
            else if (f.isFile()) files.add(f);
        }

        Map<String, Set<String>> targetNames = new HashMap<String, Set<String>>();
        List<String> scan = new ArrayList<String>();
        int total = files.size(), done = 0;

        for (File f : files) {
            String name = f.getName();
            if (progress != null) progress.onProgress(done, total, name);
            done++;
            String ext = CategoryStore.extensionOf(name);
            if (name.startsWith(".") || SKIP_EXTS.contains(ext)) { res.skipped++; continue; }

            String cat = lookup.containsKey(ext) ? lookup.get(ext) : CategoryStore.OTHER;
            String key = cat.toLowerCase(Locale.ROOT);
            try {
                File dir = dirs.get(key);
                if (dir == null) {
                    dir = new File(root, cat);
                    if (dir.exists() && !dir.isDirectory()) {
                        throw new IllegalStateException("a file named \"" + cat + "\" blocks the folder");
                    }
                    if (!dir.isDirectory() && !dir.mkdirs()) {
                        throw new IllegalStateException("couldn't create folder " + cat);
                    }
                    dirs.put(key, dir);
                }
                Set<String> names = targetNames.get(key);
                if (names == null) {
                    names = new HashSet<String>();
                    String[] existing = dir.list();
                    if (existing != null) for (String n : existing) names.add(n.toLowerCase(Locale.ROOT));
                    targetNames.put(key, names);
                }

                String finalName = uniqueName(name, names, new HashSet<String>());
                File dest = new File(dir, finalName);
                move(f, dest);

                names.add(finalName.toLowerCase(Locale.ROOT));
                scan.add(f.getAbsolutePath());
                scan.add(dest.getAbsolutePath());
                res.moved++;
                if (!finalName.equals(name)) res.renamed++;
                Integer n = res.movedPerCategory.get(cat);
                res.movedPerCategory.put(cat, n == null ? 1 : n + 1);
            } catch (Exception e) {
                res.failed++;
                res.errors.add(name + ": " + e.getMessage());
            }
        }

        // Tell the gallery/music apps about the new locations so they don't show stale entries.
        if (!scan.isEmpty()) {
            MediaScannerConnection.scanFile(ctx.getApplicationContext(),
                    scan.toArray(new String[scan.size()]), null, null);
        }
        if (progress != null) progress.onProgress(total, total, null);
        return res;
    }

    private static void move(File src, File dest) throws Exception {
        if (dest.exists()) throw new IllegalStateException("target already exists");
        if (src.renameTo(dest)) return; // same storage: instant

        // Different storage or rename refused: copy, then delete the original.
        InputStream in = null;
        OutputStream out = null;
        boolean ok = false;
        try {
            in = new FileInputStream(src);
            out = new FileOutputStream(dest);
            byte[] buf = new byte[256 * 1024];
            int r;
            while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
            out.flush();
            ok = true;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) { }
            try { if (out != null) out.close(); } catch (Exception ignored) { }
            if (!ok) dest.delete();
        }
        if (dest.length() != src.length()) {
            dest.delete();
            throw new IllegalStateException("copy was incomplete");
        }
        if (!src.delete()) throw new IllegalStateException("copied, but couldn't delete the original");
    }

    /** Returns name if free, otherwise "base (1).ext", "base (2).ext", ... (case-insensitive). */
    public static String uniqueName(String name, Set<String> taken, Set<String> alsoTaken) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (!taken.contains(lower)) return name;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; ; i++) {
            String cand = base + " (" + i + ")" + ext;
            String cl = cand.toLowerCase(Locale.ROOT);
            if (!taken.contains(cl) && !alsoTaken.contains(cl)) return cand;
        }
    }
}
