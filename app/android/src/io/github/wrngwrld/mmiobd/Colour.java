package io.github.wrngwrld.mmiobd;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.InputFilter;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.Locale;
import java.util.function.Consumer;

/** One's own colour: hue, saturation and brightness, or its number. The car follows while the finger moves; Cancel puts the old one back */
final class Colour {
    private static final class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int what; private final float[] hsv; private final Runnable moved;
        Bar(Activity a, int what, float[] hsv, Runnable moved) { super(a); this.what = what; this.hsv = hsv; this.moved = moved; }
        private float at() { return what == 0 ? hsv[0] / 360 : hsv[what]; }
        private int with(float x) { float[] c = hsv.clone(); c[what] = what == 0 ? x * 360 : x; if (what == 0) { c[1] = 1; c[2] = 1; } return Color.HSVToColor(c); }
        @Override protected void onDraw(Canvas g) {
            float d = getResources().getDisplayMetrics().density, r = 14 * d, y = getHeight() / 2f, w = getWidth(); int[] c = new int[what == 0 ? 7 : 2]; for (int i = 0; i < c.length; i++) c[i] = with(i / (c.length - 1f));
            p.setStyle(Paint.Style.FILL); p.setShader(new LinearGradient(r, 0, w - r, 0, c, null, Shader.TileMode.CLAMP)); g.drawRoundRect(0, y - r, w, y + r, r, r, p); p.setShader(null);
            float x = r + at() * (w - 2 * r); p.setColor(with(at())); g.drawCircle(x, y, r - d, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(Color.WHITE); g.drawCircle(x, y, r - 1.5f * d, p);
        }
        @SuppressWarnings("ClickableViewAccessibility") @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true); float r = 14 * getResources().getDisplayMetrics().density, x = Math.max(0, Math.min(1, (e.getX() - r) / (getWidth() - 2 * r))); hsv[what] = what == 0 ? Math.min(359.9f, x * 360) : x; moved.run(); return true;
        }
    }
    static String hex(int c) { return String.format(Locale.ROOT, "#%06x", c & 0xFFFFFF); }
    static void ask(Activity a, String was, Consumer<String> to) {
        float[] hsv = new float[3]; Color.colorToHSV(Color.parseColor(was), hsv); LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); int in = Ui.dp(a, 24); l.setPadding(in, Ui.dp(a, 12), in, 0); EditText number = new EditText(a); View[] bars = new View[3]; boolean[] quiet = { false };
        Runnable moved = () -> { String c = hex(Color.HSVToColor(hsv)); for (View b : bars) b.invalidate(); quiet[0] = true; number.setText(c); quiet[0] = false; to.accept(c); }; String[] what = { Text.of("Farbton", "Hue"), Text.of("Sättigung", "Saturation"), Text.of("Helligkeit", "Brightness") };
        for (int i = 0; i < 3; i++) { l.addView(Ui.text(a, what[i], 14, Controls.SOFT), Ui.wide(Ui.dp(a, 10))); bars[i] = new Bar(a, i, hsv, moved); bars[i].setContentDescription(what[i]); l.addView(bars[i], new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 44))); }
        number.setText(was); number.setSingleLine(); number.setTextColor(Color.WHITE); number.setFilters(new InputFilter[] { new InputFilter.LengthFilter(7) }); number.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); l.addView(number, Ui.wide(Ui.dp(a, 10)));
        number.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int x, int y, int z) { } @Override public void onTextChanged(CharSequence s, int x, int y, int z) { }
            @Override public void afterTextChanged(android.text.Editable s) { if (quiet[0] || !s.toString().matches("#[0-9a-fA-F]{6}")) return; Color.colorToHSV(Color.parseColor(s.toString()), hsv); for (View b : bars) b.invalidate(); to.accept(s.toString().toLowerCase(Locale.ROOT)); }
        });
        AlertDialog d = new AlertDialog.Builder(a).setTitle(Text.of("Eigene Farbe", "Own colour")).setView(l).setPositiveButton(Text.of("Fertig", "Done"), null).setNegativeButton(Text.of("Abbrechen", "Cancel"), (x, i) -> to.accept(was)).setOnCancelListener(x -> to.accept(was)).create();
        if (d.getWindow() != null) d.getWindow().setDimAmount(0.2f); d.show(); if (d.getWindow() != null) d.getWindow().setGravity(android.view.Gravity.BOTTOM);
    }
}
