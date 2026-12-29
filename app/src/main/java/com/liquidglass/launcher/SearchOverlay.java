package com.liquidglass.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Spotlight-style instant Liquid Glass search overlay (NOT an app drawer!).
 * Opens cleanly from the Photo 10 Rainbow Glass Search Pill or swipe-down gesture.
 */
public class SearchOverlay extends FrameLayout {
    public interface Listener {
        void onAppSelected(AppItem app);
        void onDismiss();
    }

    private final EditText input;
    private final GridLayout grid;
    private final TextView empty;
    private final LinearLayout box;
    private final Listener listener;
    private List<AppItem> allApps = new ArrayList<>();
    private Prefs prefs;
    private ThemeConfig.ThemePreset theme;
    private AdaptiveEngine adaptive;
    private int ramTier = 1;

    public SearchOverlay(Context ctx, Listener listener) {
        super(ctx);
        this.listener = listener;
        setBackgroundColor(0x66000000);
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { hideKeyboard(); listener.onDismiss(); }
        });

        box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {}
        });

        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP);
        blp.setMargins(dp(18), dp(58), dp(18), dp(36));
        addView(box, blp);

        input = new EditText(ctx);
        input.setHint("Search apps...");
        input.setHintTextColor(0xBBFFFFFF);
        input.setTextColor(Color.WHITE);
        input.setSingleLine(true);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        input.setPadding(dp(18), dp(12), dp(18), dp(12));
        box.addView(input, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));

        empty = new TextView(ctx);
        empty.setText("No matching apps");
        empty.setTextColor(0xCCFFFFFF);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, dp(24), 0, dp(20));
        empty.setVisibility(GONE);
        box.addView(empty);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        grid = new GridLayout(ctx);
        grid.setColumnCount(4);
        scroll.addView(grid);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(14);
        box.addView(scroll, slp);

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { renderResults(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    public void show(List<AppItem> apps, Prefs prefs, ThemeConfig.ThemePreset theme,
                     AdaptiveEngine adaptive, int ramTier) {
        this.allApps = apps;
        this.prefs = prefs;
        this.theme = theme;
        this.adaptive = adaptive;
        this.ramTier = ramTier;

        box.setBackground(new GlassDrawable(dp(28), 0x88141E30, 0xEEFFFFFF, prefs.getAccentColor(),
                dp(1.5f), prefs.isRainbowSearchPill(), prefs.isLiquidGlassMode()));
        input.setBackground(new GlassDrawable(dp(24), 0x32FFFFFF, 0xEEFFFFFF, prefs.getAccentColor(),
                dp(1.4f), prefs.isRainbowSearchPill(), true));
        input.setText("");
        renderResults("");
        input.requestFocus();
        try {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        } catch (Throwable ignored) {}
    }

    public void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Throwable ignored) {}
    }

    private void renderResults(String q) {
        grid.removeAllViews();
        String query = q != null ? q.trim().toLowerCase() : "";
        int shown = 0;
        for (final AppItem item : allApps) {
            if (!query.isEmpty() && !item.label.toLowerCase().contains(query)) continue;
            if (shown >= 20) break;
            shown++;

            LinearLayout cell = new LinearLayout(getContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(dp(4), dp(8), dp(4), dp(8));

            ImageView iv = new ImageView(getContext());
            Bitmap bmp = GlassIconFactory.getInstance(getContext()).getIcon(item, prefs, theme, adaptive, ramTier);
            iv.setImageBitmap(bmp);
            cell.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));

            TextView tv = new TextView(getContext());
            tv.setText(item.label);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            tv.setSingleLine(true);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(4), 0, 0);
            cell.addView(tv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            cell.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    hideKeyboard();
                    listener.onAppSelected(item);
                }
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            grid.addView(cell, glp);
        }
        empty.setVisibility(shown == 0 ? VISIBLE : GONE);
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
