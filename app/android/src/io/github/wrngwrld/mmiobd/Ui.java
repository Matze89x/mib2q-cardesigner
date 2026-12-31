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
    /** a sign and what it says */
    static View said(android.app.Activity a, int sign, int colour, String s, float size) { LinearLayout l = new LinearLayout(a); l.setGravity(android.view.Gravity.CENTER_VERTICAL); l.addView(Controls.sign(a, sign, colour, 24)); TextView t = text(a, s, size, Color.WHITE); t.setPadding(dp(a, 14), 0, 0, 0); l.addView(t, Controls.rest()); return l; }
    /** comes up from below, as high as what is in it */
    static android.app.Dialog sheet(android.app.Activity a, View in) {
        android.app.Dialog d = new android.app.Dialog(a, R.style.Sheet); android.widget.ScrollView s = new android.widget.ScrollView(a); s.addView(in); GradientDrawable g = new GradientDrawable(); g.setColor(PANEL); float r = dp(a, 26); g.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 }); s.setBackground(g); in.setMinimumHeight(dp(a, 120)); LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); l.addView(s); d.setContentView(l);
        android.view.Window w = d.getWindow(); if (w != null) { w.setGravity(android.view.Gravity.BOTTOM); w.setLayout(Math.min(a.getResources().getDisplayMetrics().widthPixels, dp(a, 600)), ViewGroup.LayoutParams.WRAP_CONTENT);
            // down to the edge of the screen, behind the bar of the system
            if (android.os.Build.VERSION.SDK_INT >= 30) { android.view.WindowManager.LayoutParams p = w.getAttributes(); p.setFitInsetsTypes(android.view.WindowInsets.Type.statusBars()); w.setAttributes(p); w.setDecorFitsSystemWindows(false); w.setNavigationBarColor(0); s.setOnApplyWindowInsetsListener((v, i) -> { v.setPadding(0, 0, 0, i.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom); return i; }); }
        } d.show(); return d;
    }
    static View rule(Context c) { View v = new View(c); v.setBackgroundColor(Dial.LINE); v.setMinimumHeight(dp(c, 1)); return v; }
    static LinearLayout.LayoutParams ruled(Context c) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)); p.topMargin = dp(c, 28); return p; }
}
