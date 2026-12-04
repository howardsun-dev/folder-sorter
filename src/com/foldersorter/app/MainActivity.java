package com.foldersorter.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int REQ_LEGACY = 2;

    private TextView accessText, statusText;
    private Button sortBtn, accessBtn, addBtn;
    private LinearLayout folderBox;
    private ProgressBar progress;
    private List<FolderStore.Folder> folders;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean running;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int pad = dp(20);
        folders = FolderStore.load(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(pad, pad, pad, pad);
        scroll.addView(col);

        accessText = new TextView(this);
        accessText.setTextSize(14);
        accessText.setPadding(0, 0, 0, dp(4));
        col.addView(accessText);

        accessBtn = button("Grant file access");
        accessBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { requestAccess(); }
        });
        col.addView(accessBtn);

        TextView label = new TextView(this);
        label.setText("Folders to sort");
        label.setTextSize(14);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, dp(16), 0, dp(4));
        col.addView(label);

        folderBox = new LinearLayout(this);
        folderBox.setOrientation(LinearLayout.VERTICAL);
        col.addView(folderBox);

        addBtn = button("+ Add folder");
        addBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { addFolder(); }
        });
        col.addView(addBtn);

        sortBtn = button("Sort now");
        sortBtn.setTextSize(18);
        LinearLayout.LayoutParams sp = (LinearLayout.LayoutParams) sortBtn.getLayoutParams();
        sp.topMargin = dp(16);
        sortBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { sortNow(); }
        });
        col.addView(sortBtn);

        Button cats = button("Edit categories");
        cats.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CategoriesActivity.class));
            }
        });
        col.addView(cats);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(View.GONE);
        col.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24)));

        statusText = new TextView(this);
        statusText.setTextSize(15);
        statusText.setPadding(0, dp(12), 0, 0);
        col.addView(statusText);

        TextView note = new TextView(this);
        note.setTextSize(13);
        note.setAlpha(0.7f);
        note.setPadding(0, dp(24), 0, 0);
        note.setText("Tick the folders you want sorted. Only files sitting directly in each folder are moved; "
                + "existing subfolders, hidden files and unfinished downloads are left alone. If a file with "
                + "the same name is already in the category folder, the moved file gets a number, "
                + "e.g. photo (1).jpg.");
        col.addView(note);

        setContentView(scroll);
        renderFolders();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh(); // the user may be coming back from the permission screen
    }

    private Button button(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        btn.setLayoutParams(lp);
        btn.setGravity(Gravity.CENTER);
        return btn;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    static File downloads() {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
    }

    // ---- Folder list ----

    private void renderFolders() {
        folderBox.removeAllViews();
        if (folders.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No folders yet. Tap \"Add folder\".");
            empty.setAlpha(0.6f);
            empty.setPadding(0, dp(8), 0, dp(8));
            folderBox.addView(empty);
        }
        for (int i = 0; i < folders.size(); i++) {
            final FolderStore.Folder f = folders.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            CheckBox cb = new CheckBox(this);
            cb.setChecked(f.enabled);
            String label = FolderStore.pretty(this, f.path);
            if (!new File(f.path).isDirectory()) label += "\n(not found)";
            cb.setText(label);
            cb.setTextSize(15);
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton b, boolean checked) {
                    f.enabled = checked;
                    FolderStore.save(MainActivity.this, folders);
                    refresh();
                }
            });
            row.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ImageButton del = new ImageButton(this);
            del.setImageResource(android.R.drawable.ic_menu_delete);
            del.setBackgroundResource(android.R.drawable.list_selector_background);
            del.setContentDescription("Remove");
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { confirmRemove(f); }
            });
            row.addView(del, new LinearLayout.LayoutParams(dp(48), dp(48)));

            folderBox.addView(row);
        }
    }

    private void confirmRemove(final FolderStore.Folder f) {
        new AlertDialog.Builder(this)
                .setMessage("Stop sorting " + FolderStore.pretty(this, f.path)
                        + "?\n\nNo files are deleted; the folder just leaves this list.")
                .setPositiveButton("Remove", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        folders.remove(f);
                        FolderStore.save(MainActivity.this, folders);
                        renderFolders();
                        refresh();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addFolder() {
        if (!hasAccess()) { requestAccess(); return; }
        new FolderBrowser(this, new FolderBrowser.Listener() {
            public void onFolderChosen(File dir) {
                String why = FolderStore.checkAddable(folders, dir);
                if (why != null) {
                    Toast.makeText(MainActivity.this, why, Toast.LENGTH_LONG).show();
                    return;
                }
                folders.add(new FolderStore.Folder(dir.getAbsolutePath(), true));
                FolderStore.save(MainActivity.this, folders);
                renderFolders();
                refresh();
            }
        }).show();
    }

    private List<File> enabledFolders() {
        List<File> out = new ArrayList<File>();
        for (FolderStore.Folder f : folders) if (f.enabled) out.add(new File(f.path));
        return out;
    }

    // ---- Permission ----

    private boolean hasAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Method m = Environment.class.getMethod("isExternalStorageManager");
                return (Boolean) m.invoke(null);
            } catch (Exception e) {
                return false;
            }
        }
        return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent("android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION");
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                // Some phones only have the list screen, not the per-app one.
                startActivity(new Intent("android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION"));
            }
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_LEGACY);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        refresh();
    }

    private void refresh() {
        boolean ok = hasAccess();
        if (ok) {
            accessText.setVisibility(View.GONE);
            accessBtn.setVisibility(View.GONE);
        } else {
            accessText.setVisibility(View.VISIBLE);
            accessText.setText(Build.VERSION.SDK_INT >= 30
                    ? "This app needs \"All files access\" to move your files. "
                      + "Tap below, then turn on \"Allow access to manage all files\"."
                    : "This app needs storage permission to move your files.");
            accessBtn.setVisibility(View.VISIBLE);
        }
        sortBtn.setEnabled(ok && !running && !enabledFolders().isEmpty());
        addBtn.setEnabled(!running);
    }

    // ---- Sorting ----

    private void sortNow() {
        if (running) return;
        if (!hasAccess()) { refresh(); return; }
        final List<File> targets = enabledFolders();
        if (targets.isEmpty()) return;
        running = true;
        refresh();
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        statusText.setText("Sorting…");

        new Thread(new Runnable() {
            public void run() {
                final StringBuilder report = new StringBuilder();
                for (final File dir : targets) {
                    final String label = FolderStore.pretty(MainActivity.this, dir.getAbsolutePath());
                    String section;
                    try {
                        if (!dir.isDirectory()) throw new IllegalStateException("folder not found");
                        Sorter.Result r = new Sorter(getApplicationContext(), dir).run(new Sorter.Progress() {
                            public void onProgress(final int done, final int total, final String name) {
                                ui.post(new Runnable() {
                                    public void run() {
                                        progress.setMax(Math.max(total, 1));
                                        progress.setProgress(done);
                                        if (name != null) statusText.setText(label + "\nMoving " + name);
                                    }
                                });
                            }
                        });
                        section = summary(r);
                    } catch (Exception e) {
                        section = "Failed: " + (e.getMessage() != null ? e.getMessage() : e.toString());
                    }
                    if (report.length() > 0) report.append("\n\n");
                    report.append(label).append('\n').append(section);
                }
                ui.post(new Runnable() {
                    public void run() {
                        running = false;
                        progress.setVisibility(View.GONE);
                        statusText.setText(report.toString());
                        renderFolders();
                        refresh();
                    }
                });
            }
        }).start();
    }

    private static String summary(Sorter.Result r) {
        StringBuilder sb = new StringBuilder();
        if (r.moved == 0 && r.failed == 0) {
            sb.append("  Nothing to sort.");
        } else {
            sb.append("  Moved ").append(r.moved).append(r.moved == 1 ? " file" : " files");
            if (!r.movedPerCategory.isEmpty()) sb.append(':');
            for (Map.Entry<String, Integer> e : r.movedPerCategory.entrySet()) {
                sb.append("\n    • ").append(e.getKey()).append(": ").append(e.getValue());
            }
            if (r.renamed > 0) sb.append("\n  ").append(r.renamed).append(" renamed to avoid overwriting.");
        }
        if (r.skipped > 0) sb.append("\n  Skipped ").append(r.skipped).append(" hidden or unfinished file(s).");
        if (r.failed > 0) {
            sb.append("\n  Couldn't move ").append(r.failed).append(':');
            int shown = 0;
            for (String e : r.errors) {
                if (shown++ == 10) { sb.append("\n    …"); break; }
                sb.append("\n    • ").append(e);
            }
        }
        return sb.toString();
    }
}
