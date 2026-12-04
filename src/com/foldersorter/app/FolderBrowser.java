package com.foldersorter.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Environment;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** A simple dialog for browsing to a folder on internal storage or an SD card. */
public class FolderBrowser {

    public interface Listener {
        void onFolderChosen(File dir);
    }

    private final Context ctx;
    private final Listener listener;
    private final List<File> roots;
    private File current;        // null = list of storage volumes
    private final List<File> entries = new ArrayList<File>();
    private final ArrayAdapter<String> adapter;
    private AlertDialog dialog;

    public FolderBrowser(Context ctx, Listener listener) {
        this.ctx = ctx;
        this.listener = listener;
        this.roots = storageRoots(ctx);
        this.adapter = new ArrayAdapter<String>(ctx, android.R.layout.simple_list_item_1);
    }

    public void show() {
        ListView lv = new ListView(ctx);
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                File f = entries.get(pos);
                if (f == null) goUp();
                else navigate(f);
            }
        });
        dialog = new AlertDialog.Builder(ctx)
                .setTitle("Choose a folder")
                .setView(lv)
                .setPositiveButton("Sort this folder", null)
                .setNegativeButton("Cancel", null)
                .create();
        dialog.show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (current == null) return;
                dialog.dismiss();
                listener.onFolderChosen(current);
            }
        });
        navigate(roots.size() == 1 ? roots.get(0) : null);
    }

    private boolean isRoot(File f) {
        for (File r : roots) if (r.getAbsolutePath().equals(f.getAbsolutePath())) return true;
        return false;
    }

    private void goUp() {
        if (current == null) return;
        if (isRoot(current)) navigate(null);
        else navigate(current.getParentFile());
    }

    private void navigate(File dir) {
        current = dir;
        entries.clear();
        adapter.clear();
        if (dir == null) {
            for (File r : roots) {
                entries.add(r);
                adapter.add(FolderStore.pretty(ctx, r.getAbsolutePath()));
            }
            dialog.setTitle("Choose storage");
        } else {
            if (!(isRoot(dir) && roots.size() == 1)) {
                entries.add(null);
                adapter.add("⬆  Up");
            }
            File[] kids = dir.listFiles();
            List<File> dirs = new ArrayList<File>();
            if (kids != null) {
                for (File k : kids) {
                    if (k.isDirectory() && !k.getName().startsWith(".")) dirs.add(k);
                }
            }
            File[] sorted = dirs.toArray(new File[dirs.size()]);
            Arrays.sort(sorted, new Comparator<File>() {
                public int compare(File a, File b) { return a.getName().compareToIgnoreCase(b.getName()); }
            });
            for (File d : sorted) {
                entries.add(d);
                adapter.add("📁  " + d.getName());
            }
            dialog.setTitle(FolderStore.pretty(ctx, dir.getAbsolutePath()));
        }
        adapter.notifyDataSetChanged();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(dir != null);
    }

    /** Internal storage plus any SD cards / USB drives. */
    static List<File> storageRoots(Context ctx) {
        List<File> out = new ArrayList<File>();
        out.add(Environment.getExternalStorageDirectory());
        File[] appDirs = ctx.getExternalFilesDirs(null);
        if (appDirs != null) {
            for (File f : appDirs) {
                if (f == null) continue;
                String p = f.getAbsolutePath();
                int i = p.indexOf("/Android/data/");
                if (i <= 0) continue;
                File root = new File(p.substring(0, i));
                boolean dup = false;
                for (File o : out) if (o.getAbsolutePath().equals(root.getAbsolutePath())) dup = true;
                if (!dup) out.add(root);
            }
        }
        return out;
    }
}
