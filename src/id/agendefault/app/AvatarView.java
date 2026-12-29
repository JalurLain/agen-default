package id.agendefault.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/**
 * Avatar animasi native Canvas (v14.0): idle bernapas + berkedip,
 * mulut bergerak saat bicara/streaming, tangan melambai saat menyapa,
 * ekspresi idle/bicara/senang/berpikir. Native murni, tanpa library.
 */
public class AvatarView extends View {
    public static final int IDLE = 0, TALKING = 1, WAVE = 2, HAPPY = 3, THINKING = 4;
    private int state = WAVE;
    private long stateSince = SystemClock.uptimeMillis();
    private String gesture = ""; private long gestureSince = 0;
    private String expression = "";
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public AvatarView(Context ctx) {
        super(ctx);
        setContentDescription("Avatar Agen Default");
    }

    public void setState(int s) {
        if (s != state) { state = s; stateSince = SystemClock.uptimeMillis(); }
        invalidate();
    }
    public int getState() { return state; }
    /** Gerakan diperintah agen sendiri: lambai/angguk/geleng/tunjuk. */
    public void playGesture(String g) {
        gesture = g == null ? "" : g; gestureSince = SystemClock.uptimeMillis();
        if ("lambai".equals(gesture)) setState(WAVE);
        invalidate();
    }
    /** Ekspresi diperintah agen: senyum/kaget/berpikir/netral. */
    public void playExpression(String e) {
        expression = e == null ? "" : e; gestureSince = SystemClock.uptimeMillis();
        if ("senyum".equals(expression)) setState(HAPPY);
        else if ("berpikir".equals(expression)) setState(THINKING);
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        postInvalidateOnAnimation();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        long now = SystemClock.uptimeMillis();
        float t = now / 1000f;
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f;
        long gAge = now - gestureSince;
        if (gAge > 2600) { gesture = ""; expression = ""; }
        if ("geleng".equals(gesture)) cx += (float) Math.sin(t * 10.0) * w * 0.045f;
        float breathe = (float) Math.sin(t * 2.0) * h * 0.012f;
        float cy = h * 0.52f + breathe;
        if ("angguk".equals(gesture)) cy += Math.abs((float) Math.sin(t * 7.0)) * h * 0.045f;
        float r = Math.min(w, h) * 0.30f;

        // Lingkaran latar
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(217, 119, 87));
        c.drawCircle(cx, h / 2f, Math.min(w, h) * 0.48f, p);
        p.setColor(Color.rgb(190, 90, 60));
        c.drawCircle(cx, h / 2f, Math.min(w, h) * 0.44f, p);

        // Badan / baju
        p.setColor(Color.rgb(120, 150, 110));
        RectF body = new RectF(cx - r * 0.95f, cy + r * 0.75f, cx + r * 0.95f, h * 0.98f);
        c.drawRoundRect(body, r * 0.5f, r * 0.5f, p);

        // Tangan kiri diam, kanan melambai saat WAVE/HAPPY
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * 0.28f);
        p.setColor(Color.rgb(255, 205, 170));
        c.drawLine(cx - r * 0.85f, cy + r * 0.95f, cx - r * 1.25f, cy + r * 1.45f, p);
        boolean waving = state == WAVE || state == HAPPY || "lambai".equals(gesture);
        float waveAng = waving ? (float) Math.sin(t * 9.0) * 0.55f : 0.15f;
        float handX = cx + r * (1.05f + (float) Math.sin(waveAng) * 0.55f);
        float handY = cy + r * (waving ? -0.55f - (float) Math.cos(waveAng) * 0.25f : 1.45f);
        if ("tunjuk".equals(gesture)) { handX = cx + r * 1.55f; handY = cy + r * 0.55f; }
        c.drawLine(cx + r * 0.85f, cy + r * 0.95f, handX, handY, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(handX, handY, r * 0.20f, p);
        c.drawCircle(cx - r * 1.25f, cy + r * 1.45f, r * 0.20f, p);

        // Rambut panjang cokelat gelap
        p.setColor(Color.rgb(62, 39, 35));
        c.drawOval(new RectF(cx - r * 1.12f, cy - r * 1.25f, cx + r * 1.12f, cy + r * 1.05f), p);

        // Wajah
        p.setColor(Color.rgb(255, 220, 185));
        c.drawOval(new RectF(cx - r * 0.82f, cy - r * 0.95f, cx + r * 0.82f, cy + r * 0.85f), p);
        // Poni
        p.setColor(Color.rgb(62, 39, 35));
        Path bangs = new Path();
        bangs.moveTo(cx - r * 0.85f, cy - r * 0.35f);
        bangs.quadTo(cx, cy - r * 1.35f, cx + r * 0.85f, cy - r * 0.35f);
        bangs.quadTo(cx + r * 0.4f, cy - r * 0.72f, cx, cy - r * 0.55f);
        bangs.quadTo(cx - r * 0.4f, cy - r * 0.72f, cx - r * 0.85f, cy - r * 0.35f);
        bangs.close();
        c.drawPath(bangs, p);

        // Mata amber + kedip tiap ~3,4 detik
        float blinkPhase = (now % 3400) / 3400f;
        float eyeOpen = blinkPhase > 0.96f ? 0.12f : 1f;
        if (state == HAPPY) eyeOpen = 0.35f;
        if ("kaget".equals(expression)) eyeOpen = 1.35f;
        float eyeY = cy - r * 0.08f;
        float look = state == THINKING ? r * 0.10f : 0f;
        for (int side = -1; side <= 1; side += 2) {
            float ex = cx + side * r * 0.36f;
            p.setColor(Color.WHITE);
            c.drawOval(new RectF(ex - r * 0.17f, eyeY - r * 0.20f * eyeOpen,
                    ex + r * 0.17f, eyeY + r * 0.20f * eyeOpen), p);
            if (eyeOpen > 0.3f) {
                p.setColor(Color.rgb(217, 119, 6));
                c.drawCircle(ex + look, eyeY, r * 0.11f, p);
                p.setColor(Color.rgb(30, 20, 15));
                c.drawCircle(ex + look, eyeY, r * 0.055f, p);
                p.setColor(Color.WHITE);
                c.drawCircle(ex + look + r * 0.04f, eyeY - r * 0.05f, r * 0.03f, p);
            }
            // Alis: naik saat senang, miring saat berpikir
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * 0.07f);
            p.setColor(Color.rgb(62, 39, 35));
            float browY = eyeY - r * (state == HAPPY ? 0.38f : 0.30f);
            float tilt = state == THINKING ? side * r * 0.06f : 0f;
            c.drawLine(ex - r * 0.16f, browY + tilt, ex + r * 0.16f, browY - tilt, p);
            p.setStyle(Paint.Style.FILL);
        }

        // Pipi merona
        p.setColor(Color.argb(110, 244, 114, 182));
        c.drawOval(new RectF(cx - r * 0.72f, cy + r * 0.22f, cx - r * 0.38f, cy + r * 0.42f), p);
        c.drawOval(new RectF(cx + r * 0.38f, cy + r * 0.22f, cx + r * 0.72f, cy + r * 0.42f), p);

        // Mulut: bicara membuka-menutup, senang senyum lebar, berpikir kecil miring
        float mouthY = cy + r * 0.42f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * 0.08f);
        p.setColor(Color.rgb(160, 60, 60));
        if ("kaget".equals(expression)) {
            p.setStyle(Paint.Style.FILL); p.setColor(Color.rgb(120, 40, 45));
            c.drawOval(new RectF(cx - r * 0.16f, mouthY - r * 0.20f, cx + r * 0.16f, mouthY + r * 0.20f), p);
        } else if (state == TALKING) {
            float open = 0.10f + Math.abs((float) Math.sin(t * 11.0)) * 0.22f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.rgb(120, 40, 45));
            c.drawOval(new RectF(cx - r * 0.20f, mouthY - r * open,
                    cx + r * 0.20f, mouthY + r * open), p);
            p.setColor(Color.rgb(244, 114, 182));
            c.drawOval(new RectF(cx - r * 0.12f, mouthY + r * open * 0.25f,
                    cx + r * 0.12f, mouthY + r * open * 0.9f), p);
        } else if (state == HAPPY || state == WAVE) {
            RectF smile = new RectF(cx - r * 0.30f, mouthY - r * 0.22f,
                    cx + r * 0.30f, mouthY + r * 0.28f);
            c.drawArc(smile, 15, 150, false, p);
        } else if (state == THINKING) {
            c.drawLine(cx - r * 0.14f, mouthY + r * 0.04f, cx + r * 0.16f, mouthY - r * 0.04f, p);
            // Titik pikir melayang
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            for (int i = 0; i < 3; i++) {
                float bob = (float) Math.sin(t * 4 + i) * r * 0.05f;
                c.drawCircle(cx + r * (0.75f + i * 0.28f), cy - r * (1.05f + i * 0.18f) + bob,
                        r * (0.07f + i * 0.025f), p);
            }
        } else {
            RectF smile = new RectF(cx - r * 0.22f, mouthY - r * 0.16f,
                    cx + r * 0.22f, mouthY + r * 0.20f);
            c.drawArc(smile, 20, 140, false, p);
        }
        p.setStyle(Paint.Style.FILL);

        // WAVE/HAPPY otomatis kembali idle sesudah 3 detik
        if ((state == WAVE || state == HAPPY) && now - stateSince > 3000) state = IDLE;
        postInvalidateOnAnimation();
    }
}
