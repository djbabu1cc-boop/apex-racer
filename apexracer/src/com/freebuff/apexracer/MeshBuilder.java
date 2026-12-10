package com.freebuff.apexracer;

import android.opengl.Matrix;

import java.util.ArrayList;

/**
 * Builds interleaved meshes: position(3), normal(3), uv(2), color(3), shine(1).
 * A small transform stack makes it easy to place parts of a model.
 */
final class MeshBuilder {
    private final ArrayList<Float> v = new ArrayList<>();
    private final ArrayList<Integer> idx = new ArrayList<>();

    private final float[] m = new float[16];
    private final ArrayList<float[]> stack = new ArrayList<>();
    private float[] p = new float[3];
    private float[] n = new float[3];

    MeshBuilder() { Matrix.setIdentityM(m, 0); }

    void push() {
        stack.add(m.clone());
    }

    void pop() {
        float[] prev = stack.remove(stack.size() - 1);
        System.arraycopy(prev, 0, m, 0, 16);
    }

    void translate(float x, float y, float z) { Matrix.translateM(m, 0, x, y, z); }
    void rotateY(float deg) { Matrix.rotateM(m, 0, deg, 0, 1, 0); }
    void rotateX(float deg) { Matrix.rotateM(m, 0, deg, 1, 0, 0); }
    void rotateZ(float deg) { Matrix.rotateM(m, 0, deg, 0, 0, 1); }
    void scale(float s) { Matrix.scaleM(m, 0, s, s, s); }

    int vertCount() { return v.size() / 12; }
    int triCount() { return idx.size() / 3; }
    boolean isEmpty() { return idx.isEmpty(); }

    float[] vertices() {
        float[] a = new float[v.size()];
        for (int i = 0; i < a.length; i++) a[i] = v.get(i);
        return a;
    }

    int[] indices() {
        int[] a = new int[idx.size()];
        for (int i = 0; i < a.length; i++) a[i] = idx.get(i);
        return a;
    }

    private void xform(float[] src) {
        Matrix.multiplyMV(p, 0, m, 0, new float[]{src[0], src[1], src[2], 1}, 0);
    }

    private float[] tp(float x, float y, float z) {
        float[] out = new float[4];
        Matrix.multiplyMV(out, 0, m, 0, new float[]{x, y, z, 1}, 0);
        return new float[]{out[0], out[1], out[2]};
    }

    private float[] tn(float x, float y, float z) {
        float[] out = new float[4];
        Matrix.multiplyMV(out, 0, m, 0, new float[]{x, y, z, 0}, 0);
        float len = (float) Math.sqrt(out[0] * out[0] + out[1] * out[1] + out[2] * out[2]);
        if (len < 1e-6f) len = 1f;
        return new float[]{out[0] / len, out[1] / len, out[2] / len};
    }

    void vertex(float[] pos, float[] nor, float u, float vv, float r, float g, float b, float shine) {
        v.add(pos[0]); v.add(pos[1]); v.add(pos[2]);
        v.add(nor[0]); v.add(nor[1]); v.add(nor[2]);
        v.add(u); v.add(vv);
        v.add(r); v.add(g); v.add(b);
        v.add(shine);
    }

    /** Quad p0->p1->p2->p3 (counter clockwise seen from the outside). */
    void quad(float[] p0, float[] p1, float[] p2, float[] p3,
              float r, float g, float b, float shine,
              float u0, float v0, float u1, float v1) {
        float ax = p1[0] - p0[0], ay = p1[1] - p0[1], az = p1[2] - p0[2];
        float bx = p3[0] - p0[0], by = p3[1] - p0[1], bz = p3[2] - p0[2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-8f) return;
        nx /= l; ny /= l; nz /= l;

        float[] nrm = tn(nx, ny, nz);
        int base = vertCount();
        vertex(tp(p0[0], p0[1], p0[2]), nrm, u0, v0, r, g, b, shine);
        vertex(tp(p1[0], p1[1], p1[2]), nrm, u1, v0, r, g, b, shine);
        vertex(tp(p2[0], p2[1], p2[2]), nrm, u1, v1, r, g, b, shine);
        vertex(tp(p3[0], p3[1], p3[2]), nrm, u0, v1, r, g, b, shine);
        idx.add(base); idx.add(base + 1); idx.add(base + 2);
        idx.add(base); idx.add(base + 2); idx.add(base + 3);
    }

    void tri(float[] p0, float[] p1, float[] p2, float r, float g, float b, float shine,
             float u0, float v0, float u1, float v1, float u2, float v2) {
        float ax = p1[0] - p0[0], ay = p1[1] - p0[1], az = p1[2] - p0[2];
        float bx = p2[0] - p0[0], by = p2[1] - p0[1], bz = p2[2] - p0[2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-8f) return;
        nx /= l; ny /= l; nz /= l;
        float[] nrm = tn(nx, ny, nz);
        int base = vertCount();
        vertex(tp(p0[0], p0[1], p0[2]), nrm, u0, v0, r, g, b, shine);
        vertex(tp(p1[0], p1[1], p1[2]), nrm, u1, v1, r, g, b, shine);
        vertex(tp(p2[0], p2[1], p2[2]), nrm, u2, v2, r, g, b, shine);
        idx.add(base); idx.add(base + 1); idx.add(base + 2);
    }

    void box(float cx, float cy, float cz, float hx, float hy, float hz,
             float r, float g, float b, float shine) {
        float x0 = cx - hx, x1 = cx + hx, y0 = cy - hy, y1 = cy + hy, z0 = cz - hz, z1 = cz + hz;
        quad(new float[]{x0, y0, z1}, new float[]{x1, y0, z1}, new float[]{x1, y1, z1}, new float[]{x0, y1, z1}, r, g, b, shine, 0, 0, 1, 1);
        quad(new float[]{x1, y0, z0}, new float[]{x0, y0, z0}, new float[]{x0, y1, z0}, new float[]{x1, y1, z0}, r, g, b, shine, 0, 0, 1, 1);
        quad(new float[]{x1, y0, z1}, new float[]{x1, y0, z0}, new float[]{x1, y1, z0}, new float[]{x1, y1, z1}, r, g, b, shine, 0, 0, 1, 1);
        quad(new float[]{x0, y0, z0}, new float[]{x0, y0, z1}, new float[]{x0, y1, z1}, new float[]{x0, y1, z0}, r, g, b, shine, 0, 0, 1, 1);
        quad(new float[]{x0, y1, z1}, new float[]{x1, y1, z1}, new float[]{x1, y1, z0}, new float[]{x0, y1, z0}, r, g, b, shine, 0, 0, 1, 1);
        quad(new float[]{x0, y0, z0}, new float[]{x1, y0, z0}, new float[]{x1, y0, z1}, new float[]{x0, y0, z1}, r, g, b, shine, 0, 0, 1, 1);
    }

    void boxRotY(float cx, float cy, float cz, float hx, float hy, float hz, float deg,
                 float r, float g, float b, float shine) {
        push();
        translate(cx, cy, cz);
        rotateY(deg);
        box(0, 0, 0, hx, hy, hz, r, g, b, shine);
        pop();
    }

    void cylinderY(float cx, float cy, float cz, float radius, float height, int seg,
                   float r, float g, float b, float shine) {
        float y0 = cy - height * 0.5f, y1 = cy + height * 0.5f;
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (Math.PI * 2 * i / seg);
            float a1 = (float) (Math.PI * 2 * (i + 1) / seg);
            float x0 = (float) Math.cos(a0) * radius, z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius, z1 = (float) Math.sin(a1) * radius;
            float cr = (float) Math.cos((a0 + a1) * 0.5f), cz0 = (float) Math.sin((a0 + a1) * 0.5f);
            float[] n = tn(cr, 0, cz0);
            int base = vertCount();
            vertex(tp(cx + x0, y0, cz + z0), n, 0, 0, r, g, b, shine);
            vertex(tp(cx + x1, y0, cz + z1), n, 1, 0, r, g, b, shine);
            vertex(tp(cx + x1, y1, cz + z1), n, 1, 1, r, g, b, shine);
            vertex(tp(cx + x0, y1, cz + z0), n, 0, 1, r, g, b, shine);
            idx.add(base); idx.add(base + 1); idx.add(base + 2);
            idx.add(base); idx.add(base + 2); idx.add(base + 3);
        }
        float[] up = tn(0, 1, 0);
        int topBase = vertCount();
        vertex(tp(cx, y1, cz), up, 0.5f, 0.5f, r, g, b, shine);
        for (int i = 0; i < seg; i++) {
            float a = (float) (Math.PI * 2 * i / seg);
            vertex(tp(cx + (float) Math.cos(a) * radius, y1, cz + (float) Math.sin(a) * radius), up, 0, 0, r, g, b, shine);
        }
        for (int i = 0; i < seg; i++) {
            idx.add(topBase);
            idx.add(topBase + 1 + i);
            idx.add(topBase + 1 + ((i + 1) % seg));
        }
    }

    void coneY(float cx, float cy, float cz, float radius, float height, int seg,
               float r, float g, float b, float shine) {
        float apexY = cy + height;
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (Math.PI * 2 * i / seg);
            float a1 = (float) (Math.PI * 2 * (i + 1) / seg);
            float x0 = (float) Math.cos(a0) * radius, z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius, z1 = (float) Math.sin(a1) * radius;
            tri(new float[]{cx + x0, cy, cz + z0}, new float[]{cx, apexY, cz}, new float[]{cx + x1, cy, cz + z1},
                    r, g, b, shine, 0, 0, 0.5f, 1, 1, 0);
        }
    }

    /** Adds a closed tube from a list of rings. Each ring has the same point count. */
    void loft(float[][] rings, int ringPts, float r, float g, float b, float shine, boolean caps) {
        for (int s = 0; s + 1 < rings.length; s++) {
            float[] a = rings[s], c = rings[s + 1];
            for (int i = 0; i < ringPts; i++) {
                int j = (i + 1) % ringPts;
                float[] p0 = {a[i * 3], a[i * 3 + 1], a[i * 3 + 2]};
                float[] p1 = {a[j * 3], a[j * 3 + 1], a[j * 3 + 2]};
                float[] p2 = {c[j * 3], c[j * 3 + 1], c[j * 3 + 2]};
                float[] p3 = {c[i * 3], c[i * 3 + 1], c[i * 3 + 2]};
                quad(p0, p1, p2, p3, r, g, b, shine, 0, 0, 1, 1);
            }
        }
        if (caps) {
            cap(rings[0], ringPts, r * 0.7f, g * 0.7f, b * 0.7f, shine, false);
            cap(rings[rings.length - 1], ringPts, r * 0.7f, g * 0.7f, b * 0.7f, shine, true);
        }
    }

    private void cap(float[] ring, int pts, float r, float g, float b, float shine, boolean flip) {
        float cx = 0, cy = 0, cz = 0;
        for (int i = 0; i < pts; i++) {
            cx += ring[i * 3]; cy += ring[i * 3 + 1]; cz += ring[i * 3 + 2];
        }
        cx /= pts; cy /= pts; cz /= pts;
        int center = vertCount();
        vertex(tp(cx, cy, cz), tn(0, flip ? 1 : -1, 0), 0.5f, 0.5f, r, g, b, shine);
        for (int i = 0; i < pts; i++) {
            vertex(tp(ring[i * 3], ring[i * 3 + 1], ring[i * 3 + 2]), tn(0, flip ? 1 : -1, 0), 0, 0, r, g, b, shine);
        }
        for (int i = 0; i < pts; i++) {
            int a = center + 1 + i;
            int bb = center + 1 + ((i + 1) % pts);
            if (flip) { idx.add(center); idx.add(bb); idx.add(a); }
            else { idx.add(center); idx.add(a); idx.add(bb); }
        }
    }

    /** A flat disc, useful for shadows, wheels and light glows. */
    void discY(float cx, float cy, float cz, float radius, int seg, float r, float g, float b, float shine) {
        float[] up = tn(0, 1, 0);
        int center = vertCount();
        vertex(tp(cx, cy, cz), up, 0.5f, 0.5f, r, g, b, shine);
        for (int i = 0; i < seg; i++) {
            float a = (float) (Math.PI * 2 * i / seg);
            vertex(tp(cx + (float) Math.cos(a) * radius, cy, cz + (float) Math.sin(a) * radius), up, 0.5f + 0.5f * (float) Math.cos(a), 0.5f + 0.5f * (float) Math.sin(a), r, g, b, shine);
        }
        for (int i = 0; i < seg; i++) {
            idx.add(center);
            idx.add(center + 1 + i);
            idx.add(center + 1 + ((i + 1) % seg));
        }
    }
}
