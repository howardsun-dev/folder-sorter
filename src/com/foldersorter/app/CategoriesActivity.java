package com.foldersorter.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public class CategoriesActivity extends Activity {

    private List<CategoryStore.Category> cats;
    private LinearLayout listBox;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);
        cats = CategoryStore.load(this);

        int pad = dp(16);
        ScrollView scroll = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(pad, pad, pad, pad);
        scroll.addView(col);

        TextView hint = new TextView(this);
        hint.setText("Tap a category to rename it or change its extensions. "
                + "Files whose extension isn't listed anywhere go to \"Other\".");
        hint.setAlpha(0.75f);
        hint.setPadding(0, 0, 0, dp(8));
        col.addView(hint);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        col.addView(listBox);

        Button add = new Button(this);
        add.setText("Add category");
        add.setAllCaps(false);
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { edit(-1); }
        });
        col.addView(add);

        Button reset = new Button(this);
        reset.setText("Reset to defaults");
        reset.setAllCaps(false);
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(CategoriesActivity.this)
                        .setMessage("Restore the default categories? Your changes will be lost.")
                        .setPositiveButton("Reset", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                CategoryStore.reset(CategoriesActivity.this);
                                cats = CategoryStore.load(CategoriesActivity.this);
                                render();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        col.addView(reset);

        setContentView(scroll);
        render();
    }

    @Override
    public boolean onNavigateUp() {
        finish();
        return true;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void render() {
        listBox.removeAllViews();
        for (int i = 0; i < cats.size(); i++) {
            final int idx = i;
            CategoryStore.Category c = cats.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(4), dp(12), dp(4), dp(12));
            row.setClickable(true);
            row.setBackgroundResource(android.R.drawable.list_selector_background);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { edit(idx); }
            });

            TextView name = new TextView(this);
            name.setText(c.name);
            name.setTextSize(17);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(name);

            TextView exts = new TextView(this);
            exts.setText(c.exts.isEmpty() ? "(no extensions)" : "." + TextUtils.join("  .", c.exts));
            exts.setAlpha(0.75f);
            row.addView(exts);

            listBox.addView(row);
            View div = new View(this);
            div.setBackgroundColor(0x22000000);
            listBox.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
        TextView other = new TextView(this);
        other.setText("Other — everything else");
        other.setAlpha(0.6f);
        other.setPadding(dp(4), dp(12), dp(4), dp(12));
        listBox.addView(other);
    }

    /** idx = -1 adds a new category. */
    private void edit(final int idx) {
        final boolean isNew = idx < 0;
        final CategoryStore.Category c = isNew ? null : cats.get(idx);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        TextView l1 = new TextView(this);
        l1.setText("Folder name");
        box.addView(l1);
        final EditText nameIn = new EditText(this);
        nameIn.setSingleLine(true);
        nameIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (c != null) nameIn.setText(c.name);
        box.addView(nameIn);

        TextView l2 = new TextView(this);
        l2.setText("Extensions (separate with spaces or commas)");
        l2.setPadding(0, dp(12), 0, 0);
        box.addView(l2);
        final EditText extIn = new EditText(this);
        extIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        extIn.setHint("e.g. jpg png webp");
        if (c != null) extIn.setText(TextUtils.join(" ", c.exts));
        box.addView(extIn);

        AlertDialog.Builder bld = new AlertDialog.Builder(this)
                .setTitle(isNew ? "New category" : "Edit category")
                .setView(box)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null);
        if (!isNew) {
            bld.setNeutralButton("Delete", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    cats.remove(idx);
                    CategoryStore.save(CategoriesActivity.this, cats);
                    render();
                }
            });
        }
        final AlertDialog dlg = bld.create();
        dlg.show();
        // Override Save so the dialog stays open when input is invalid.
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String name = nameIn.getText().toString().trim();
                String err = validateName(name, idx);
                if (err != null) { nameIn.setError(err); return; }
                LinkedHashSet<String> exts = CategoryStore.parseExts(extIn.getText().toString());

                // An extension can only belong to one category: take it away from the others.
                int stolen = 0;
                for (int i = 0; i < cats.size(); i++) {
                    if (i == idx) continue;
                    for (String e : exts) if (cats.get(i).exts.remove(e)) stolen++;
                }
                if (isNew) {
                    CategoryStore.Category nc = new CategoryStore.Category(name);
                    nc.exts = exts;
                    cats.add(nc);
                } else {
                    c.name = name;
                    c.exts = exts;
                }
                CategoryStore.save(CategoriesActivity.this, cats);
                render();
                dlg.dismiss();
                if (stolen > 0) {
                    Toast.makeText(CategoriesActivity.this,
                            stolen + " extension(s) moved here from other categories", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private String validateName(String name, int idx) {
        if (name.length() == 0) return "Enter a name";
        if (name.matches(".*[/\\\\:*?\"<>|].*")) return "Can't contain / \\ : * ? \" < > |";
        if (name.startsWith(".")) return "Can't start with a dot";
        String low = name.toLowerCase(Locale.ROOT);
        if (CategoryStore.reservedNames().contains(low)) return "\"Other\" is used for unmatched files";
        for (int i = 0; i < cats.size(); i++) {
            if (i != idx && cats.get(i).name.toLowerCase(Locale.ROOT).equals(low)) return "That name is already used";
        }
        return null;
    }
}
