package com.freebuff.apexracer;

/** Builds all static geometry for one track into a few meshes. */
final class TrackArt {
    Mesh road, curb, walls, props, mountains, crowd, chequer, ground, structures;

    TrackArt(Track t) {
        MeshBuilder shell = new MeshBuilder();
        buildRoad(t);
        buildCurbs(t);
        buildWalls(t);
        buildGround(t);
        buildProps(t);
        buildMountains(t);
        buildStands(t, shell);
        buildStartGate(t, shell);
        structures = new Mesh(shell);
    }

    private void buildRoad(Track t) {
        MeshBuilder b = new MeshBuilder();
        for (int i = 0; i < t.n; i++) {
            int j = (i + 1) % t.n;
            float v0 = t.sAt(i) / 9f;
            float v1 = t.sAt(j) / 9f;
            if (j == 0) v1 = t.length / 9f;
            float[] l0 = {t.px[i] - t.nx[i] * t.halfWidth, 0.02f, t.pz[i] - t.nz[i] * t.halfWidth};
            float[] r0 = {t.px[i] + t.nx[i] * t.halfWidth, 0.02f, t.pz[i] + t.nz[i] * t.halfWidth};
            float[] l1 = {t.px[j] - t.nx[j] * t.halfWidth, 0.02f, t.pz[j] - t.nz[j] * t.halfWidth};
            float[] r1 = {t.px[j] + t.nx[j] * t.halfWidth, 0.02f, t.pz[j] + t.nz[j] * t.halfWidth};
            b.quad(l1, r1, r0, l0, 1, 1, 1, 0.25f, 0, v1, 1, v0);
        }
        road = new Mesh(b);
    }

    private void buildCurbs(Track t) {
        MeshBuilder b = new MeshBuilder();
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < t.n; i++) {
                int j = (i + 1) % t.n;
                float v0 = t.sAt(i) / 2.6f, v1 = (j == 0 ? t.length : t.sAt(j)) / 2.6f;
                float inner = t.halfWidth;
                float outer = t.halfWidth + 0.95f;
                float[] a0 = {t.px[i] + t.nx[i] * inner * side, 0.055f, t.pz[i] + t.nz[i] * inner * side};
                float[] b0 = {t.px[i] + t.nx[i] * outer * side, 0.075f, t.pz[i] + t.nz[i] * outer * side};
                float[] a1 = {t.px[j] + t.nx[j] * inner * side, 0.055f, t.pz[j] + t.nz[j] * inner * side};
                float[] b1 = {t.px[j] + t.nx[j] * outer * side, 0.075f, t.pz[j] + t.nz[j] * outer * side};
                if (side > 0) b.quad(a1, b1, b0, a0, 1, 1, 1, 0.2f, 0, v1, 1, v0);
                else b.quad(b1, a1, a0, b0, 1, 1, 1, 0.2f, 0, v1, 1, v0);
            }
        }
        curb = new Mesh(b);
    }

    private void buildWalls(Track t) {
        MeshBuilder b = new MeshBuilder();
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < t.n; i++) {
                int j = (i + 1) % t.n;
                boolean red = (i / 5) % 2 == 0;
                float r = red ? 0.82f : 0.90f, g = red ? 0.18f : 0.90f, bl = red ? 0.16f : 0.92f;
                float off = t.wallOffset * side;
                float[] a0 = {t.px[i] + t.nx[i] * off, 0.05f, t.pz[i] + t.nz[i] * off};
                float[] a1 = {t.px[i] + t.nx[i] * off, 1.05f, t.pz[i] + t.nz[i] * off};
                float[] b0 = {t.px[j] + t.nx[j] * off, 0.05f, t.pz[j] + t.nz[j] * off};
                float[] b1 = {t.px[j] + t.nx[j] * off, 1.05f, t.pz[j] + t.nz[j] * off};
                if (side > 0) b.quad(b0, a0, a1, b1, r, g, bl, 0.35f, 0, 0, 1, 1);
                else b.quad(a0, b0, b1, a1, r, g, bl, 0.35f, 0, 0, 1, 1);
                if (i % 10 == 0) {
                    b.box(t.px[i] + t.nx[i] * (off + 0.25f * side), 0.55f, t.pz[i] + t.nz[i] * (off + 0.25f * side),
                            0.16f, 0.55f, 0.16f, 0.55f, 0.58f, 0.62f, 0.2f);
                }
            }
        }
        walls = new Mesh(b);
    }

    private void buildGround(Track t) {
        MeshBuilder b = new MeshBuilder();
        int seg = 48;
        float radius = 2600f;
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (Math.PI * 2 * i / seg);
            float a1 = (float) (Math.PI * 2 * (i + 1) / seg);
            float[] p0 = {0, 0, 0};
            float[] p1 = {(float) Math.cos(a0) * radius, 0, (float) Math.sin(a0) * radius};
            float[] p2 = {(float) Math.cos(a1) * radius, 0, (float) Math.sin(a1) * radius};
            b.tri(p0, p1, p2, 1, 1, 1, 0.04f,
                    (float) Math.cos(a0) * 60f, (float) Math.sin(a0) * 60f,
                    (float) Math.cos(a1) * 60f, (float) Math.sin(a1) * 60f,
                    (float) Math.cos(a0) * 60f, (float) Math.sin(a0) * 60f);
        }
        ground = new Mesh(b);
    }

    private void buildProps(Track t) {
        MeshBuilder b = new MeshBuilder();
        MathX.Rnd rnd = new MathX.Rnd(9876 + t.name.hashCode());

        for (int i = 0; i < t.n; i += 3) {
            for (int side = -1; side <= 1; side += 2) {
                if (rnd.f() > 0.55f) continue;
                float off = side * (t.wallOffset + 4f + rnd.range(0, 46));
                float x = t.posX(i, off) + rnd.range(-3, 3);
                float z = t.posZ(i, off) + rnd.range(-3, 3);
                if (t.sceneryStyle == 1) {
                    // Desert: rocks and cacti.
                    if (rnd.f() < 0.55f) {
                        float s = rnd.range(0.7f, 2.6f);
                        b.push();
                        b.translate(x, s * 0.45f, z);
                        b.rotateY(rnd.range(0, 360));
                        b.box(0, 0, 0, s * 0.9f, s * 0.45f, s * 0.8f, 0.58f, 0.46f, 0.34f, 0.15f);
                        b.pop();
                    } else {
                        float h = rnd.range(2.6f, 5.2f);
                        b.cylinderY(x, h * 0.5f, z, 0.28f, h, 7, 0.30f, 0.50f, 0.26f, 0.1f);
                        b.cylinderY(x + 0.55f, h * 0.62f, z, 0.18f, h * 0.5f, 6, 0.30f, 0.50f, 0.26f, 0.1f);
                    }
                } else if (t.sceneryStyle == 2) {
                    // Snow: pines with a snowy tip.
                    float h = rnd.range(6f, 13f);
                    b.cylinderY(x, h * 0.18f, z, 0.32f, h * 0.36f, 6, 0.30f, 0.22f, 0.16f, 0.1f);
                    b.coneY(x, h * 0.28f, z, h * 0.20f, h * 0.55f, 8, 0.10f, 0.26f, 0.16f, 0.1f);
                    b.coneY(x, h * 0.62f, z, h * 0.13f, h * 0.42f, 8, 0.92f, 0.95f, 0.98f, 0.25f);
                } else {
                    // Forest / park.
                    float h = rnd.range(5f, 12f);
                    b.cylinderY(x, h * 0.2f, z, 0.30f, h * 0.4f, 6, 0.26f, 0.18f, 0.12f, 0.05f);
                    b.coneY(x, h * 0.3f, z, h * 0.24f, h * 0.5f, 7, 0.13f, 0.34f, 0.16f, 0.12f);
                    b.coneY(x, h * 0.55f, z, h * 0.17f, h * 0.42f, 7, 0.17f, 0.42f, 0.20f, 0.12f);
                }
            }
        }
        // Infield decoration: a few structures.
        for (int i = 0; i < 10; i++) {
            float off = rnd.range(-t.halfWidth * 6, t.halfWidth * 6);
            int idx = rnd.irange(0, t.n - 1);
            float x = t.posX(idx, off);
            float z = t.posZ(idx, off);
            b.push();
            b.translate(x, 2.2f, z);
            b.rotateY(rnd.range(0, 360));
            b.box(0, 0, 0, rnd.range(3, 8), 2.2f, rnd.range(3, 7), 0.72f, 0.70f, 0.66f, 0.3f);
            b.pop();
        }
        props = new Mesh(b);
    }

    private void buildMountains(Track t) {
        MeshBuilder b = new MeshBuilder();
        MathX.Rnd rnd = new MathX.Rnd(4242);
        for (int i = 0; i < 46; i++) {
            float a = (float) (Math.PI * 2 * i / 46) + rnd.range(-0.03f, 0.03f);
            float r = rnd.range(1100, 1700);
            float x = (float) Math.cos(a) * r, z = (float) Math.sin(a) * r;
            float h = rnd.range(120, 300);
            float rad = h * rnd.range(1.1f, 2.0f);
            float shade = 0.55f + rnd.range(0f, 0.2f);
            b.push();
            b.translate(x, 0, z);
            b.rotateY(rnd.range(0, 360));
            b.coneY(0, 0, 0, rad, h, 6, 0.34f * shade, 0.42f * shade, 0.52f * shade, 0.05f);
            b.pop();
        }
        mountains = new Mesh(b);
    }

    private void buildStands(Track t, MeshBuilder shell) {
        MeshBuilder crowdB = new MeshBuilder();
        // A grandstand along the start straight, right hand side.
        int from = -28, to = 26;
        float off = t.halfWidth + 13f;
        for (int i = from; i <= to; i++) {
            int j = i + 1;
            int ia = t.wrap(i), ja = t.wrap(j);
            float v0 = (i - from) / 4f, v1 = (j - from) / 4f;
            for (int step = 0; step < 6; step++) {
                float base = 0.4f + step * 0.75f;
                float o0 = off + step * 1.9f;
                float o1 = o0 + 1.9f;
                float[] p0 = {t.px[ia] + t.nx[ia] * o0, base, t.pz[ia] + t.nz[ia] * o0};
                float[] p1 = {t.px[ja] + t.nx[ja] * o0, base, t.pz[ja] + t.nz[ja] * o0};
                float[] p2 = {t.px[ja] + t.nx[ja] * o1, base + 0.75f, t.pz[ja] + t.nz[ja] * o1};
                float[] p3 = {t.px[ia] + t.nx[ia] * o1, base + 0.75f, t.pz[ia] + t.nz[ia] * o1};
                // Front face is visible to the track (facing -normal).
                crowdB.quad(p1, p0, p3, p2, 1, 1, 1, 0.1f, v1, 0, v0, 1);
                shell.quad(p0, p1, p2, p3, 0.72f, 0.72f, 0.74f, 0.15f, 0, 0, 1, 1);
                shell.box((p0[0] + p2[0]) * 0.5f, base - 0.2f, (p0[2] + p2[2]) * 0.5f, 2.2f, 0.2f, 0.6f,
                        0.62f, 0.62f, 0.64f, 0.1f);
            }
            // Roof supports and roof.
            if (i % 6 == 0) {
                float oRoof = off + 11f;
                shell.cylinderY(t.px[ia] + t.nx[ia] * oRoof, 4.2f, t.pz[ia] + t.nz[ia] * oRoof, 0.16f, 8.4f, 6,
                        0.55f, 0.57f, 0.60f, 0.4f);
            }
        }
        crowd = new Mesh(crowdB);
    }

    private void buildStartGate(Track t, MeshBuilder structure) {
        MeshBuilder sign = new MeshBuilder();
        int i = 0;
        float w = t.halfWidth + 1.2f;
        float px0 = t.px[i] - t.nx[i] * w, pz0 = t.pz[i] - t.nz[i] * w;
        float px1 = t.px[i] + t.nx[i] * w, pz1 = t.pz[i] + t.nz[i] * w;
        structure.cylinderY(px0, 4.4f, pz0, 0.24f, 8.8f, 7, 0.42f, 0.44f, 0.48f, 0.5f);
        structure.cylinderY(px1, 4.4f, pz1, 0.24f, 8.8f, 7, 0.42f, 0.44f, 0.48f, 0.5f);

        // Banner slab across the road, with chequer texture on both faces.
        float mx = (px0 + px1) * 0.5f, mz = (pz0 + pz1) * 0.5f;
        float span = 2 * w;
        float y0 = 6.6f, y1 = 8.8f;
        // Build along the track normal so it faces the driver.
        float[] a = {px0, y0, pz0}, bb = {px1, y0, pz1}, cc = {px1, y1, pz1}, dd = {px0, y1, pz0};
        sign.quad(a, bb, cc, dd, 1, 1, 1, 0.4f, 0, 0, span / 4f, 1);
        float off = 0.18f;
        float[] a2 = {px0, y0, pz0}, b2 = {px1, y0, pz1}, c2 = {px1, y1, pz1}, d2 = {px0, y1, pz0};
        for (int k = 0; k < 3; k++) { a2[k] -= t.tx[i] * off; b2[k] -= t.tx[i] * off; }
        // Back face (facing the other way) uses the mirrored quad.
        sign.quad(b2, a2, d2, c2, 1, 1, 1, 0.4f, 0, 0, span / 4f, 1);
        structure.box(mx, (y0 + y1) * 0.5f, mz, span * 0.5f + 0.4f, (y1 - y0) * 0.5f + 0.2f, 0.5f,
                0.30f, 0.32f, 0.36f, 0.3f);

        // Start line painted on the road.
        float hw = t.halfWidth;
        float[] s0 = {t.px[0] - t.nx[0] * hw, 0.035f, t.pz[0] - t.nz[0] * hw};
        float[] s1 = {t.px[0] + t.nx[0] * hw, 0.035f, t.pz[0] + t.nz[0] * hw};
        float[] s2 = {t.px[1] + t.nx[1] * hw, 0.035f, t.pz[1] + t.nz[1] * hw};
        float[] s3 = {t.px[1] - t.nx[1] * hw, 0.035f, t.pz[1] - t.nz[1] * hw};
        sign.quad(s3, s2, s1, s0, 1, 1, 1, 0.3f, 0, 0, 3, 1);

        chequer = new Mesh(sign);
    }
}
