package com.liquidglass.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Photo 4 inspired expanding frosted Liquid Glass folder modal.
 */
public class FolderOverlay extends FrameLayout {
    public interface Listener {
        void onLaunch(AppItem app);
        void onRemoveChild(AppItem folder, AppItem child);
        void onRenamed(AppItem folder, String newName);
        void onDismiss();
    }

    private final LinearLayout card;
    private final EditText nameInput;
    private final GridLayout grid;
    private final Listener listener;
    private AppItem currentFolder;

    public FolderOverlay(Context ctx, Listener listener) {
        super(ctx);
        this.listener = listener;
        setBackgroundColor(0x66000000);
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { saveName(); listener.onDismiss(); }
        });

        card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(20));
        card.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {}
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.setMargins(dp(28), 0, dp(28), 0);
        addView(card, lp);

        nameInput = new EditText(ctx);
        nameInput.setTextColor(Color.WHITE);
        nameInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        nameInput.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        nameInput.setGravity(Gravity.CENTER);
        nameInput.setBackground(null);
        nameInput.setSingleLine(true);
        card.addView(nameInput);

        TextView hint = new TextView(ctx);
        hint.setText("Tap to open  •  Long-press to remove from folder");
        hint.setTextColor(0xAAFFFFFF);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(2), 0, dp(12));
        card.addView(hint);

        ScrollView scroll = new ScrollView(ctx);
        grid = new GridLayout(ctx);
        grid.setColumnCount(3);
        scroll.addView(grid);
        card.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void show(final AppItem folder, Prefs prefs, ThemeConfig.ThemePreset theme,
                     AdaptiveEngine adaptive, int ramTier) {
        this.currentFolder = folder;
        nameInput.setText(folder.label);
        card.setBackground(new GlassDrawable(dp(34), 0x80182438, 0xF2FFFFFF, prefs.getAccentColor(),
                dp(1.6f), theme.rainbowEdge, prefs.isLiquidGlassMode()));

        grid.removeAllViews();
        for (final AppItem child : folder.children) {
            LinearLayout cell = new LinearLayout(getContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(dp(6), dp(10), dp(6), dp(10));

            ImageView iv = new ImageView(getContext());
            Bitmap bmp = GlassIconFactory.getInstance(getContext()).getIcon(child, prefs, theme, adaptive, ramTier);
            iv.setImageBitmap(bmp);
            cell.addView(iv, new LinearLayout.LayoutParams(dp(60), dp(60)));

            TextView tv = new TextView(getContext());
            tv.setText(child.label);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(5), 0, 0);
            cell.addView(tv);

            cell.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { saveName(); listener.onLaunch(child); }
            });
            cell.setOnLongClickListener(new OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    saveName();
                    listener.onRemoveChild(folder, child);
                    return true;
                }
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            grid.addView(cell, glp);
        }
    }

    private void saveName() {
        if (currentFolder != null) {
            String n = nameInput.getText().toString().trim();
            if (!n.isEmpty() && !n.equals(currentFolder.label)) {
                listener.onRenamed(currentFolder, n);
            }
        }
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
