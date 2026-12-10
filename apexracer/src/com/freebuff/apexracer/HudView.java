package com.freebuff.apexracer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** Race HUD and touch controls, drawn with Canvas on top of the 3D view. */
final class HudView extends View {
    interface Listener { void onPausePressed(); }

    private final Renderer.Snap snap;
    private final Input input;
    private Listener listener;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    private static final int ACCENT = 0xFFFF6B1A;
    private static final int CYAN = 0xFF23D6F2;
    private static final int WHITE = 0xFFF3F7FB;

    private boolean gas, brake, left, right, nitro;
    private boolean paused;

    private Track mapTrack;
    private float mapMinX, mapMinZ, mapScale;
    private int mapW, mapH;

    HudView(Context c, Renderer.Snap snap, Input input) {
        super(c);
        this.snap = snap;
        this.input = input;
        text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        small.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        label.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        label.setLetterSpacing(0.12f);
        input.controlMode = Prefs.controls;
        setClickable(true);
    }

    void setListener(Listener l) { listener = l; }

    void setPaused(boolean p) {
        paused = p;
        input.release();
        gas = brake = left = right = nitro = false;
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (snap.state < 0 || paused) return;
        int w = getWidth(), h = getHeight();
        float d = dp(1);

        // Top bar.
        paint.setShader(null);
        paint.setColor(0x77000710);
        c.drawRect(0, 0, w, dp(56), paint);

        text.setColor(ACCENT);
        text.setTextSize(dp(19));
        c.drawText("P" + snap.place + "/" + snap.total, dp(58), dp(26), text);

        small.setColor(0xFFB9C8D6);
        small.setTextSize(dp(11));
        c.drawText("POSITION", dp(58), dp(42), small);

        small.setColor(WHITE);
        small.setTextSize(dp(17));
        c.drawText("LAP " + snap.lap + "/" + snap.laps, dp(170), dp(27), small);
        small.setColor(0xFFB9C8D6);
        small.setTextSize(dp(11));
        c.drawText("LAP TIME " + fmt(snap.lapTime), dp(170), dp(42), small);

        // Timer, right side.
        text.setColor(WHITE);
        text.setTextSize(dp(20));
        String tm = fmt(snap.time);
        float tw = text.measureText(tm);
        c.drawText(tm, w - tw - dp(18), dp(26), text);
        small.setColor(0xFFB9C8D6);
        small.setTextSize(dp(11));
        String best = snap.bestLap > 0 ? "BEST " + fmt(snap.bestLap) : "NO BEST LAP";
        c.drawText(best, w - small.measureText(best) - dp(18), dp(42), small);

        drawMinimap(c, w, h, d);
        drawSpeedo(c, w, h, d);
        drawPads(c, w, h, d);

        // Pause button.
        paint.setColor(0x66000710);
        c.drawCircle(dp(28), dp(28), dp(17), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.4f));
        paint.setColor(0x44FFFFFF);
        c.drawCircle(dp(28), dp(28), dp(17), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(WHITE);
        c.drawRect(dp(24), dp(21), dp(26.5f), dp(35), paint);
        c.drawRect(dp(30), dp(21), dp(32.5f), dp(35), paint);

        // Countdown / status messages.
        if (snap.state == 0) {
            int n = (int) Math.ceil(snap.countdown - 0.8f);
            String msg = n > 0 ? String.valueOf(n) : "GO!";
            text.setTextSize(dp(n > 0 ? 92 : 78));
            text.setColor(n > 0 ? WHITE : ACCENT);
            float mw = text.measureText(msg);
            c.drawText(msg, w * 0.5f - mw * 0.5f, h * 0.44f, text);
            small.setColor(0xCCFFFFFF);
            small.setTextSize(dp(13));
            String hint = Prefs.controls == 1 ? "TILT TO STEER  \u00b7  TAP GAS" : "HOLD GAS ON THE RIGHT";
            c.drawText(hint, w * 0.5f - small.measureText(hint) * 0.5f, h * 0.44f + dp(30), small);
        }
        if (!snap.onRoad && snap.state == 1) {
            small.setColor(0xFFFFC24B);
            small.setTextSize(dp(13));
            String msg = "OFF TRACK";
            c.drawText(msg, w * 0.5f - small.measureText(msg) * 0.5f, h * 0.62f, small);
        }
    }

    private void drawMinimap(Canvas c, int w, int h, float d) {
        Track t = snap.track;
        if (t == null) return;
        float size = dp(104);
        float cx = w - size - dp(18);
        float cy = dp(58);
        paint.setColor(0x77000710);
        rect.set(cx, cy, cx + size, cy + size);
        c.drawRoundRect(rect, dp(10), dp(10), paint);

        if (mapTrack != t) {
            mapTrack = t;
            float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
            for (int i = 0; i < t.n; i++) {
                minX = Math.min(minX, t.px[i]); maxX = Math.max(maxX, t.px[i]);
                minZ = Math.min(minZ, t.pz[i]); maxZ = Math.max(maxZ, t.pz[i]);
            }
            float spanX = Math.max(1, maxX - minX), spanZ = Math.max(1, maxZ - minZ);
            mapMinX = minX; mapMinZ = minZ;
            mapScale = Math.min(size - dp(24), size - dp(24)) / Math.max(spanX, spanZ);
            mapW = (int) spanX;
            mapH = (int) spanZ;
        }
        float ox = cx + size * 0.5f - (mapMinX + mapW * 0.5f) * mapScale;
        float oy = cy + size * 0.5f - (mapMinZ + mapH * 0.5f) * mapScale;
        path.reset();
        for (int i = 0; i <= t.n; i += 3) {
            int k = i % t.n;
            float x = ox + t.px[k] * mapScale;
            float y = oy + t.pz[k] * mapScale;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(3.2f));
        paint.setColor(0x55FFFFFF);
        c.drawPath(path, paint);
        paint.setStrokeWidth(dp(1.4f));
        paint.setColor(0x99FFFFFF);
        c.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(0xFFFF4B3E);
        for (int i = 0; i < snap.rivalCount; i++) {
            c.drawCircle(ox + snap.rivalX[i] * mapScale, oy + snap.rivalZ[i] * mapScale, dp(2.6f), paint);
        }
        paint.setColor(CYAN);
        c.drawCircle(ox + snap.playerX * mapScale, oy + snap.playerZ * mapScale, dp(4f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.5f));
        paint.setColor(0x88000000);
        c.drawCircle(ox + snap.playerX * mapScale, oy + snap.playerZ * mapScale, dp(4f), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawSpeedo(Canvas c, int w, int h, float d) {
        float cx = w * 0.5f;
        float cy = h - dp(52);
        float r = dp(56);
        paint.setColor(0x77000710);
        c.drawCircle(cx, cy, r + dp(6), paint);

        rect.set(cx - r, cy - r, cx + r, cy + r);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(9));
        paint.setColor(0x33FFFFFF);
        c.drawArc(rect, 135, 270, false, paint);
        paint.setColor(snap.speedFrac > 0.85f ? 0xFFFF3B30 : ACCENT);
        c.drawArc(rect, 135, 270 * MathX.clamp(snap.speedFrac, 0f, 1f), false, paint);
        paint.setStyle(Paint.Style.FILL);

        text.setColor(WHITE);
        text.setTextSize(dp(34));
        String kmh = String.valueOf((int) snap.kmh);
        c.drawText(kmh, cx - text.measureText(kmh) * 0.5f, cy + dp(4), text);
        small.setColor(0xFFB9C8D6);
        small.setTextSize(dp(10));
        c.drawText("KM/H", cx - small.measureText("KM/H") * 0.5f, cy + dp(20), small);
        small.setColor(ACCENT);
        small.setTextSize(dp(11));
        String g = "GEAR " + (int) snap.gear;
        c.drawText(g, cx - small.measureText(g) * 0.5f, cy + dp(38), small);

        // Nitro bar.
        float bw = dp(96), bh = dp(7);
        float bx = cx - bw * 0.5f, by = cy - dp(76);
        rect.set(bx, by, bx + bw, by + bh);
        paint.setColor(0x55000000);
        c.drawRoundRect(rect, bh * 0.5f, bh * 0.5f, paint);
        rect.set(bx, by, bx + bw * MathX.clamp(snap.nitro, 0f, 1f), by + bh);
        paint.setColor(CYAN);
        c.drawRoundRect(rect, bh * 0.5f, bh * 0.5f, paint);
    }

    private void drawPads(Canvas c, int w, int h, float d) {
        boolean tilt = input.controlMode == 1;
        float cy = h - dp(78);
        if (!tilt) {
            drawPad(c, dp(92), cy, dp(52), left);
            drawPad(c, dp(212), cy, dp(52), right);
            drawArrow(c, dp(92), cy, dp(13), -1, left ? 0xFFFFFFFF : 0xCCFFFFFF);
            drawArrow(c, dp(212), cy, dp(13), 1, right ? 0xFFFFFFFF : 0xCCFFFFFF);
        } else {
            small.setColor(0x88FFFFFF);
            small.setTextSize(dp(11));
            c.drawText("TILT", dp(78), cy, small);
        }
        drawPedal(c, w - dp(92), cy, dp(56), gas, "GAS", 0xFFFFB03A);
        drawPedal(c, w - dp(92), cy - dp(94), dp(36), nitro, "N2O", CYAN);
        drawPedal(c, w - dp(200), cy + dp(8), dp(42), brake, "BRK", 0xFFFF5A4A);
    }

    private void drawPedal(Canvas c, float x, float y, float r, boolean on, String lbl, int color) {
        paint.setShader(null);
        paint.setColor(on ? 0x44FFFFFF : 0x22000000);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2f));
        paint.setColor(on ? color : 0x55FFFFFF);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.FILL);
        small.setColor(on ? 0xFFFFFFFF : 0xCCFFFFFF);
        small.setTextSize(dp(r > dp(45) ? 13 : 11));
        c.drawText(lbl, x - small.measureText(lbl) * 0.5f, y + dp(4), small);
    }

    private void drawPad(Canvas c, float x, float y, float r, boolean on) {
        paint.setShader(null);
        paint.setColor(on ? 0x33FF6B1A : 0x28000000);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.6f));
        paint.setColor(on ? 0xCCFFFFFF : 0x44FFFFFF);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawArrow(Canvas c, float x, float y, float s, int dir, int color) {
        path.reset();
        path.moveTo(x + dir * s, y);
        path.lineTo(x - dir * s * 0.7f, y - s);
        path.lineTo(x - dir * s * 0.7f, y + s);
        path.close();
        paint.setColor(color);
        c.drawPath(path, paint);
    }

    private String fmt(float sec) {
        if (sec <= 0) return "0:00.00";
        int m = (int) (sec / 60);
        float s = sec - m * 60;
        return String.format(java.util.Locale.US, "%d:%05.2f", m, s);
    }

    // --------------------------------------------------------------- touch

    private int controlAt(float x, float y) {
        int w = getWidth(), h = getHeight();
        float cy = h - dp(78);
        if (dist(x, y, w - dp(92), cy - dp(94)) < dp(46)) return 5;   // nitro
        if (dist(x, y, w - dp(200), cy + dp(8)) < dp(50)) return 3; // brake
        if (dist(x, y, w - dp(92), cy) < dp(66)) return 4;   // gas
        if (input.controlMode != 1) {
            if (dist(x, y, dp(92), cy) < dp(62)) return 1;
            if (dist(x, y, dp(212), cy) < dp(62)) return 2;
        }
        if (x < dp(56) && y < dp(56)) return 6; // pause
        return 0;
    }

    private float dist(float x, float y, float cx, float cy) {
        float dx = x - cx, dy = y - cy;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private void applyState() {
        input.throttle = gas ? 1f : 0f;
        input.brake = brake ? 1f : 0f;
        if (input.controlMode == 2) input.throttle = 1f;
        float st = 0;
        if (left) st -= 1f;
        if (right) st += 1f;
        input.steerBtn = st;
        input.boost = nitro;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (snap.state < 0) return false;
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int i = e.getActionIndex();
            if (controlAt(e.getX(i), e.getY(i)) == 6) {
                if (listener != null) listener.onPausePressed();
                return true;
            }
        }
        int count = e.getPointerCount();
        boolean l = false, r = false, g = false, b = false, n = false;
        for (int i = 0; i < count; i++) {
            int ctl = controlAt(e.getX(i), e.getY(i));
            if (ctl == 1) l = true;
            else if (ctl == 2) r = true;
            else if (ctl == 3) b = true;
            else if (ctl == 4) g = true;
            else if (ctl == 5) n = true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            l = r = g = b = n = false;
        }
        left = l; right = r; gas = g; brake = b; nitro = n;
        applyState();
        invalidate();
        return true;
    }
}
