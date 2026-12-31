package io.github.wrngwrld.mmiobd;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** the intake air, large */
final class Dial extends View {
    static final int ACCENT = 0xFFF50021, FAINT = 0xFF9A9A9A, LINE = 0xFF2A2A2A;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private Double value, most; private float drawn = Float.NaN;
    Dial(Context c) { super(c); }
    void show(Double v, Double m) { value = v; most = m; if (v == null) drawn = Float.NaN; setContentDescription(Text.name(Reading.INTAKE) + " " + Text.number(Reading.INTAKE, v) + " °C"); invalidate(); }
    @Override protected void onMeasure(int w, int h) { int s = Math.min(MeasureSpec.getSize(w), (int) (300 * getResources().getDisplayMetrics().density)); setMeasuredDimension(s, s); }
    private static float part(double v, double end) { return (float) Math.max(0, Math.min(1, v / end)); }
    @Override protected void onDraw(Canvas g) {
        float s = getWidth(), c = s / 2, w = s * 0.024f, r = c - s * 0.045f; double end = most != null && most > 60 ? 100 : 60;
        p.setStyle(Paint.Style.FILL); p.setShader(new RadialGradient(c, c, c, 0x3DF50021, 0x00F50021, Shader.TileMode.CLAMP)); g.drawCircle(c, c, c, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(w); p.setColor(0xFF333333); g.drawArc(c - r, c - r, c + r, c + r, 140, 260, false, p);
        if (value != null) {
            float to = part(value, end); drawn = Float.isNaN(drawn) ? to : drawn + (to - drawn) * 0.25f; if (Math.abs(to - drawn) > 0.0005f) postInvalidateOnAnimation(); else drawn = to; float a = Math.max(0.3f, 260 * drawn);
            p.setColor(0x30F50021); p.setStrokeWidth(w * 2.6f); g.drawArc(c - r, c - r, c + r, c + r, 140, a, false, p); p.setColor(ACCENT); p.setStrokeWidth(w); g.drawArc(c - r, c - r, c + r, c + r, 140, a, false, p);
        }
        if (most != null) { g.save(); g.rotate(-130 + 260 * part(most, end), c, c); p.setColor(0xFFFFFFFF); p.setStrokeWidth(s * 0.013f); g.drawLine(c, c - r - s * 0.024f, c, c - r + s * 0.024f, p); g.restore(); }
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setColor(0xFFFFFFFF); p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); p.setTextSize(s * 0.32f); g.drawText(Text.number(Reading.INTAKE, value), c, c + s * 0.09f, p);
        p.setTypeface(Typeface.DEFAULT); p.setTextSize(s * 0.068f); p.setColor(FAINT); g.drawText("°C", c, c + s * 0.2f, p); p.setColor(0xFFFFFFFF); g.drawText(Text.name(Reading.INTAKE), c, s * 0.93f, p);
    }
}
