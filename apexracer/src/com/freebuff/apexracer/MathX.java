package com.freebuff.apexracer;

final class MathX {
    private MathX() {}

    static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }
    static double clamp(double v, double a, double b) { return v < a ? a : (v > b ? b : v); }
    static int clamp(int v, int a, int b) { return v < a ? a : (v > b ? b : v); }
    static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    static float smoothstep(float e0, float e1, float x) {
        float t = clamp((x - e0) / (e1 - e0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }
    static float len2(float x, float y) { return (float) Math.sqrt(x * x + y * y); }

    // Deterministic pseudo random helper.
    static final class Rnd {
        long s;
        Rnd(long seed) { s = seed == 0 ? 0x9E3779B97F4A7C15L : seed; }
        long next() {
            s ^= s << 13; s ^= s >>> 7; s ^= s << 17;
            return s;
        }
        float f() { return (float) ((next() >>> 11) / (double) (1L << 53)); }
        float range(float a, float b) { return a + (b - a) * f(); }
        int irange(int a, int b) { return a + (int) (f() * (b - a + 1)); }
    }

    static float wrapAngle(float a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    static int color(int r, int g, int b) { return 0xFF000000 | (r << 16) | (g << 8) | b; }
}
