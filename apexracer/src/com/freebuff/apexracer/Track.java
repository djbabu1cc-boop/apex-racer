package com.freebuff.apexracer;

import java.util.ArrayList;

/** Closed centreline of a race track plus fast position lookup. */
final class Track {
    static final float SPACING = 2.0f;

    final String name;
    final float halfWidth;
    final float wallOffset;
    final float[] px, pz;       // centreline samples
    final float[] tx, tz;       // unit tangent
    final float[] nx, nz;       // unit right normal
    final float[] curv;         // signed curvature per sample
    final int n;
    final float length;

    // Palette / lighting for this track.
    final float[] skyTop, skyBottom, fogColor, sunDir, sunColor, groundTint;
    final float fogDensity;
    final int sceneryStyle; // 0 = forest, 1 = desert, 2 = snow

    Track(Levels.TrackDef def) {
        name = def.name;
        halfWidth = def.halfWidth;
        wallOffset = halfWidth + 1.4f;
        float[] cx = new float[64];
        float[] cz = new float[64];
        int count = def.controlCount;
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            double r = def.radius * (1
                    + def.a1 * Math.sin(def.k1 * a + def.p1)
                    + def.a2 * Math.sin(def.k2 * a + def.p2));
            cx[i] = (float) (Math.cos(a) * r * def.stretchX);
            cz[i] = (float) (Math.sin(a) * r * def.stretchZ);
        }

        // Dense Catmull-Rom sampling.
        ArrayList<float[]> dense = new ArrayList<>();
        int sub = 28;
        for (int i = 0; i < count; i++) {
            int i0 = (i - 1 + count) % count, i1 = i, i2 = (i + 1) % count, i3 = (i + 2) % count;
            for (int s = 0; s < sub; s++) {
                float t = s / (float) sub;
                dense.add(new float[]{catmull(cx[i0], cx[i1], cx[i2], cx[i3], t),
                        catmull(cz[i0], cz[i1], cz[i2], cz[i3], t)});
            }
        }
        // Arc length resample at a fixed spacing.
        ArrayList<float[]> pts = new ArrayList<>();
        float acc = 0;
        pts.add(dense.get(0));
        for (int i = 1; i <= dense.size(); i++) {
            float[] a = dense.get((i - 1) % dense.size());
            float[] b = dense.get(i % dense.size());
            float d = MathX.len2(b[0] - a[0], b[1] - a[1]);
            acc += d;
            while (acc >= SPACING) {
                acc -= SPACING;
                float back = acc / Math.max(d, 1e-5f);
                pts.add(new float[]{MathX.lerp(b[0], a[0], back), MathX.lerp(b[1], a[1], back)});
            }
        }
        n = pts.size();
        px = new float[n];
        pz = new float[n];
        for (int i = 0; i < n; i++) {
            px[i] = pts.get(i)[0];
            pz[i] = pts.get(i)[1];
        }
        tx = new float[n];
        tz = new float[n];
        nx = new float[n];
        nz = new float[n];
        curv = new float[n];
        float total = 0;
        for (int i = 0; i < n; i++) {
            int a = (i - 1 + n) % n, b = (i + 1) % n;
            float dx = px[b] - px[a], dz = pz[b] - pz[a];
            float l = MathX.len2(dx, dz);
            if (l < 1e-5f) l = 1f;
            tx[i] = dx / l;
            tz[i] = dz / l;
            nx[i] = tz[i];
            nz[i] = -tx[i];
            total += MathX.len2(px[b] - px[i], pz[b] - pz[i]);
        }
        length = total;
        for (int i = 0; i < n; i++) {
            int a = (i - 1 + n) % n, b = (i + 1) % n;
            float cross = tx[a] * tz[b] - tz[a] * tx[b];
            float dot = tx[a] * tx[b] + tz[a] * tz[b];
            curv[i] = (float) Math.atan2(cross, dot);
        }

        skyTop = def.skyTop;
        skyBottom = def.skyBottom;
        fogColor = def.fogColor;
        sunDir = def.sunDir;
        sunColor = def.sunColor;
        groundTint = def.groundTint;
        fogDensity = def.fogDensity;
        sceneryStyle = def.sceneryStyle;
    }

    private static float catmull(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5f * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    int wrap(int i) {
        int m = i % n;
        return m < 0 ? m + n : m;
    }

    float x(int i) { return px[wrap(i)]; }
    float z(int i) { return pz[wrap(i)]; }

    /** Nearest sample to a point, searching near a hint to stay cheap. */
    int nearest(float x, float z, int hint) {
        int best = 0;
        float bestD = Float.MAX_VALUE;
        if (hint < 0) {
            for (int i = 0; i < n; i++) {
                float d = (px[i] - x) * (px[i] - x) + (pz[i] - z) * (pz[i] - z);
                if (d < bestD) { bestD = d; best = i; }
            }
            return best;
        }
        int from = hint - 18, to = hint + 18;
        for (int i = from; i <= to; i++) {
            int k = wrap(i);
            float d = (px[k] - x) * (px[k] - x) + (pz[k] - z) * (pz[k] - z);
            if (d < bestD) { bestD = d; best = k; }
        }
        // If still far away (a jump or reset), do a full search.
        if (bestD > 60 * 60) return nearest(x, z, -1);
        return best;
    }

    float lateral(int i, float x, float z) {
        int k = wrap(i);
        return (x - px[k]) * nx[k] + (z - pz[k]) * nz[k];
    }

    float sAt(int i) { return wrap(i) * SPACING; }

    /** Point on the centreline with an offset to the right. */
    float posX(int i, float offset) { return px[wrap(i)] + nx[wrap(i)] * offset; }
    float posZ(int i, float offset) { return pz[wrap(i)] + nz[wrap(i)] * offset; }

    /** Smoothed curvature ahead, used by the AI to pick a safe speed. */
    float curveAhead(int i, int span) {
        float sum = 0;
        for (int k = 1; k <= span; k++) sum += Math.abs(curv[wrap(i + k)]);
        return sum / span;
    }

    /** Tightest corner in the next few samples (radians of turn per 4 m). */
    float curveMaxAhead(int i, int span) {
        float m = 0;
        for (int k = 0; k <= span; k++) m = Math.max(m, Math.abs(curv[wrap(i + k)]));
        return m;
    }
}
