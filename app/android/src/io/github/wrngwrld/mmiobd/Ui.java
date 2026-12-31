package io.github.wrngwrld.mmiobd;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** what both halves of the app are made of */
final class Ui {
    static final int PANEL = 0xFF1C1C1C;
    static int dp(Context c, float x) { return Math.round(x * c.getResources().getDisplayMetrics().density); }
    static TextView text(Context c, String s, float size, int colour) { TextView t = new TextView(c); t.setText(s); t.setTextSize(size); t.setTextColor(colour); return t; }
    static TextView title(Context c, String s, float size) { TextView t = text(c, s, size, Color.WHITE); t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return t; }
    static LinearLayout column(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(c, 24), dp(c, 16), dp(c, 24), dp(c, 24)); return l; }
    static LinearLayout.LayoutParams wide(int top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); p.topMargin = top; return p; }
    static GradientDrawable round(Context c, int colour) { GradientDrawable g = new GradientDrawable(); g.setColor(colour); g.setCornerRadius(dp(c, 14)); return g; }
    static Button button(Context c, String s, int colour, Runnable r) {
        Button b = new Button(c); b.setText(s); b.setAllCaps(false); b.setTextSize(17); b.setTextColor(Color.WHITE); b.setStateListAnimator(null); b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), round(c, colour), null)); b.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14)); b.setOnClickListener(v -> r.run()); return b;
    }
    static View rule(Context c) { View v = new View(c); v.setBackgroundColor(Dial.LINE); v.setMinimumHeight(dp(c, 1)); return v; }
    static LinearLayout.LayoutParams ruled(Context c) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)); p.topMargin = dp(c, 28); return p; }
}
