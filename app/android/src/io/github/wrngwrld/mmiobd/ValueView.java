package io.github.wrngwrld.mmiobd;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** as on the MMI: the name, the number, a bar and the highest so far */
final class ValueView extends View {
    final Reading what; private final double to; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private Double value, most;
    ValueView(Context c, Reading what, double to) { super(c); this.what = what; this.to = to; }
    void show(Double v, Double m) { value = v; most = m; setContentDescription(Text.name(what) + " " + Text.number(what, v) + " " + Text.unit(what)); invalidate(); }
    private float sp(float x) { return android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, x, getResources().getDisplayMetrics()); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) sp(to > 0 ? 88 : 66)); }
    private void fit(String s, float size, float room) { p.setTextSize(size); float w = p.measureText(s); if (w > room) p.setTextSize(size * room / w); }
    @Override protected void onDraw(Canvas g) {
        float w = getWidth(); String n = Text.number(what, value), u = Text.unit(what), name = Text.name(what); p.setTypeface(Typeface.DEFAULT); p.setColor(Dial.FAINT); fit(name, sp(14), w); g.drawText(name, 0, sp(14), p);
        p.setTextSize(sp(13)); float uw = p.measureText(u) + sp(5); p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); p.setColor(0xFFFFFFFF); fit(n, sp(36), w - uw); g.drawText(n, 0, sp(50), p); float x = p.measureText(n) + sp(5);
        p.setTypeface(Typeface.DEFAULT); p.setColor(Dial.FAINT); p.setTextSize(sp(13)); g.drawText(u, x, sp(50), p); if (to <= 0) return;
        float y = sp(60), h = sp(3); p.setColor(Dial.LINE); g.drawRect(0, y, w, y + h, p); if (value != null) { p.setColor(Dial.ACCENT); g.drawRect(0, y, (float) (w * Math.max(0, Math.min(1, value / to))), y + h, p); }
        if (most != null) { p.setColor(Dial.FAINT); p.setTextSize(sp(12)); g.drawText("max. " + Text.number(what, most), 0, sp(80), p); }
    }
}
