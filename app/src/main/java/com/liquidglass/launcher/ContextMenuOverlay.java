package com.liquidglass.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Clean Liquid Glass floating action sheet for long-press gestures on icons or home background.
 */
public class ContextMenuOverlay {
    public interface Action {
        void onSelect(int index);
    }

    public static void show(Context ctx, String title, String[] options, Prefs prefs,
                            final SoundManager sound, final Action action) {
        final AlertDialog dialog = new AlertDialog.Builder(ctx).create();
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14));
        card.setBackground(new GlassDrawable(dp(ctx, 26), 0xDC11192A, 0xEEFFFFFF,
                prefs.getAccentColor(), dp(ctx, 1.4f), prefs.isRainbowSearchPill(), true));

        TextView head = new TextView(ctx);
        head.setText(title);
        head.setTextColor(Color.WHITE);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        head.setGravity(Gravity.CENTER);
        head.setPadding(0, dp(ctx, 4), 0, dp(ctx, 12));
        card.addView(head);

        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            TextView item = new TextView(ctx);
            item.setText(options[i]);
            item.setTextColor(Color.WHITE);
            item.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(ctx, 14), dp(ctx, 11), dp(ctx, 14), dp(ctx, 11));
            item.setBackground(new GlassDrawable(dp(ctx, 16), 0x26FFFFFF, 0x77FFFFFF,
                    prefs.getAccentColor(), dp(ctx, 0.9f), false, false));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(ctx, 7);
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sound.playTap();
                    dialog.dismiss();
                    action.onSelect(idx);
                }
            });
            card.addView(item, lp);
        }

        dialog.setView(card);
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
    }

    private static int dp(Context ctx, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics());
    }
}
