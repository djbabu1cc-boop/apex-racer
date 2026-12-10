package com.freebuff.apexracer;

import android.graphics.Bitmap;
import android.opengl.GLES30;
import android.opengl.GLUtils;

/** Small procedural textures, generated on the device. No image assets needed. */
final class Textures {
    private Textures() {}

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }

    private static float value(float x, float y, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = smooth(x - xi), fy = smooth(y - yi);
        float a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed);
        float c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
        return MathX.lerp(MathX.lerp(a, b, fx), MathX.lerp(c, d, fx), fy);
    }

    private static float fbm(float x, float y, int seed, int oct) {
        float sum = 0, amp = 0.5f, norm = 0;
        for (int i = 0; i < oct; i++) {
            sum += value(x, y, seed + i * 31) * amp;
            norm += amp;
            x *= 2.03f; y *= 2.03f; amp *= 0.5f;
        }
        return sum / norm;
    }

    private static int upload(int[] px, int w, int h, boolean repeat) {
        Bitmap bmp = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        int[] id = new int[1];
        GLES30.glGenTextures(1, id, 0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0]);
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0);
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        int wrap = repeat ? GLES30.GL_REPEAT : GLES30.GL_CLAMP_TO_EDGE;
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap);
        bmp.recycle();
        return id[0];
    }

    /** Dark asphalt with grain and worn patches. Grey scale, tinted in the shader. */
    static int asphalt() {
        int n = 256;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float u = x / (float) n * 12f, v = y / (float) n * 12f;
                float base = 0.30f + 0.10f * fbm(u * 2.0f, v * 2.0f, 7, 4);
                float grain = hash(x, y, 13) * 0.16f;
                float speck = fbm(u * 16f, v * 16f, 23, 2) > 0.62f ? 0.16f : 0f;
                float c = MathX.clamp(base + grain * 0.5f + speck, 0.05f, 0.95f);
                int g = (int) (c * 255);
                px[y * n + x] = 0xFF000000 | (g << 16) | (g << 8) | g;
            }
        }
        return upload(px, n, n, true);
    }

    /** Soft organic detail used for grass, sand and snow. Grey scale, tinted per track. */
    static int ground() {
        int n = 256;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float u = x / (float) n * 8f, v = y / (float) n * 8f;
                float a = fbm(u, v, 51, 5);
                float b = fbm(u * 9f, v * 9f, 77, 3);
                float c = 0.55f + (a - 0.5f) * 0.55f + (b - 0.5f) * 0.35f;
                c = MathX.clamp(c, 0f, 1f);
                int g = (int) (c * 255);
                px[y * n + x] = 0xFF000000 | (g << 16) | (g << 8) | g;
            }
        }
        return upload(px, n, n, true);
    }

    /** Crowd: coloured dots on dark seats, used on the grandstands. */
    static int crowd() {
        int n = 128;
        int[] px = new int[n * n];
        MathX.Rnd rnd = new MathX.Rnd(1234);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) px[y * n + x] = 0xFF23262B;
        }
        int[] cols = {0xFFE0523C, 0xFF3D7CC9, 0xFFE9C46A, 0xFFF2F2F2, 0xFF53B36A, 0xFFB45AC0, 0xFF2A2F3A};
        for (int i = 0; i < 900; i++) {
            int cx = rnd.irange(1, n - 2);
            int cy = rnd.irange(1, n - 2);
            int col = cols[rnd.irange(0, cols.length - 1)];
            for (int dy = 0; dy < 2; dy++) {
                for (int dx = 0; dx < 2; dx++) {
                    int xx = MathX.clamp(cx + dx, 0, n - 1);
                    int yy = MathX.clamp(cy + dy, 0, n - 1);
                    px[yy * n + xx] = col;
                }
            }
        }
        return upload(px, n, n, true);
    }

    /** Black and white chequer, used for start/finish banners. */
    static int chequer() {
        int n = 64;
        int[] px = new int[n * n];
        int sq = 8;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                boolean on = ((x / sq) + (y / sq)) % 2 == 0;
                int g = on ? 245 : 18;
                px[y * n + x] = 0xFF000000 | (g << 16) | (g << 8) | g;
            }
        }
        return upload(px, n, n, true);
    }

    /** Radial alpha blob for car contact shadows. */
    static int shadow() {
        int n = 64;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float dx = (x + 0.5f) / n * 2 - 1;
                float dy = (y + 0.5f) / n * 2 - 1;
                float d = (float) Math.sqrt(dx * dx * 1.0f + dy * dy * 1.6f);
                float a = MathX.clamp(1f - d, 0f, 1f);
                a = a * a * 0.85f;
                int al = (int) (a * 255);
                px[y * n + x] = (al << 24);
            }
        }
        return upload(px, n, n, false);
    }
}
