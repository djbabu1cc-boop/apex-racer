package com.freebuff.apexracer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Offline software renderer used to check the 3D scene without a device.
 * It consumes the same MeshBuilder geometry as the Android build and
 * re-implements the lighting/road/sky shading math.
 */
public class Preview {

    static final int W = 1280, H = 720;
    static float[] depth = new float[W * H];
    static int drawnTris, drawnPix;
    static final boolean FLAT = Boolean.getBoolean("flat");
    static int[] color = new int[W * H];

    static float[] cam = new float[3];
    static float[] fwd = new float[3], right = new float[3], up = new float[3];
    static float tanY, tanX;
    static Track track;
    static float[] sunDir, sunColor, skyBottom, fogColor, groundTint;
    static float fogDensity;

    public static void main(String[] args) throws Exception {
        int trackIdx = args.length > 0 ? Integer.parseInt(args[0]) : 0;
        int at = args.length > 1 ? Integer.parseInt(args[1]) : 60;
        float lateral = args.length > 2 ? Float.parseFloat(args[2]) : 2.4f;
        String out = args.length > 3 ? args[3] : "preview.png";

        track = new Track(Levels.TRACKS[trackIdx]);
        skyTop = track.skyTop;
        TrackArt art = new TrackArt(track);
        CarModel car = new CarModel(Levels.CARS[Math.min(1, Levels.CARS.length - 1)].color);

        sunDir = track.sunDir;
        sunColor = track.sunColor;
        skyBottom = track.skyBottom;
        fogColor = track.fogColor;
        groundTint = track.groundTint;
        fogDensity = track.fogDensity;

        // Chase camera, same numbers as Renderer.updateCamera.
        float px = track.posX(at, lateral), pz = track.posZ(at, lateral);
        float yaw = (float) Math.atan2(track.tx[at], track.tz[at]);
        float fx = (float) Math.sin(yaw), fz = (float) Math.cos(yaw);
        cam[0] = px - fx * 9.6f;
        cam[1] = 3.6f;
        cam[2] = pz - fz * 9.6f;
        float lx = px + fx * 7.5f, lz = pz + fz * 7.5f;
        if (args.length > 4) {
            float ang = (float) Math.toRadians(Float.parseFloat(args[4]));
            cam[0] = px + (float) Math.sin(ang) * 7.5f;
            cam[1] = 2.3f;
            cam[2] = pz + (float) Math.cos(ang) * 7.5f;
            lx = px; lz = pz;
            lookAt(cam[0], cam[1], cam[2], lx, 0.85f, lz);
        } else {
            lookAt(cam[0], cam[1], cam[2], lx, 1.15f, lz);
        }

        float fovY = 66f;
        tanY = (float) Math.tan(Math.toRadians(fovY * 0.5));
        tanX = tanY * W / (float) H;

        for (int i = 0; i < W * H; i++) depth[i] = Float.MAX_VALUE;
        drawSky();

        float[] m = new float[16];
        android.opengl.Matrix.setIdentityM(m, 0);
        draw(art.ground, m, TEX_GROUND, 1f, new float[]{groundTint[0]*1.85f, groundTint[1]*1.85f, groundTint[2]*1.85f}, 0f);
        draw(art.mountains, m, TEX_NONE, 0f, new float[]{0.75f, 0.80f, 0.90f}, 0f);
        drawRoad(art.road, false);
        drawRoad(art.curb, true);
        draw(art.walls, m, TEX_NONE, 0f, WHITE, 0f);
        draw(art.props, m, TEX_NONE, 0f, WHITE, 0f);
        draw(art.structures, m, TEX_NONE, 0f, WHITE, 0f);
        draw(art.crowd, m, TEX_CROWD, 1f, WHITE, 0f);
        draw(art.chequer, m, TEX_CHEQUER, 1f, WHITE, 0f);

        // A car 8 m ahead of the camera position.
        float carYaw = yaw;
        drawCar(car, px, pz, carYaw, 0);

        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, W, H, color, 0, W);
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out + " tris=" + drawnTris + " px=" + drawnPix);
    }

    static final float[] WHITE = {1, 1, 1};

    static void lookAt(float ex, float ey, float ez, float cx, float cy, float cz) {
        float dx = cx - ex, dy = cy - ey, dz = cz - ez;
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        fwd[0] = dx / l; fwd[1] = dy / l; fwd[2] = dz / l;
        // right = normalize(cross(fwd, worldUp))
        float rx = fwd[1] * 0 - fwd[2] * 1;
        float ry = fwd[2] * 0 - fwd[0] * 0;
        float rz = fwd[0] * 1 - fwd[1] * 0;
        rx = -rx; ry = -ry; rz = -rz; // cross(up, fwd)
        float rl = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        right[0] = rx / rl; right[1] = ry / rl; right[2] = rz / rl;
        up[0] = fwd[1] * right[2] - fwd[2] * right[1];
        up[1] = fwd[2] * right[0] - fwd[0] * right[2];
        up[2] = fwd[0] * right[1] - fwd[1] * right[0];
    }

    // ------------------------------------------------------------ sky

    static float hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }

    static float vnoise(float x, float y) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = hash(xi, yi), b = hash(xi + 1, yi), c = hash(xi, yi + 1), d = hash(xi + 1, yi + 1);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
    }

    static void drawSky() {
        float[] sd = normalize(sunDir);
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                float ndcX = (x + 0.5f) / W * 2 - 1;
                float ndcY = 1 - (y + 0.5f) / H * 2;
                float dx = fwd[0] + right[0] * ndcX * tanX + up[0] * ndcY * tanY;
                float dy = fwd[1] + right[1] * ndcX * tanX + up[1] * ndcY * tanY;
                float dz = fwd[2] + right[2] * ndcX * tanX + up[2] * ndcY * tanY;
                float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                dx /= l; dy /= l; dz /= l;

                float h = Math.max(0, Math.min(1, dy));
                float[] col = mix(skyBottom, skyTop, (float) Math.pow(h, 0.55));
                col = mix(fogColor, col, smooth(-0.06f, 0.12f, dy));
                if (dy > 0.015f) {
                    float ux = dx / (dy + 0.30f) * 1.5f;
                    float uz = dz / (dy + 0.30f) * 1.5f;
                    float n = vnoise(ux * 1.1f, uz * 1.1f) * 0.55f
                            + vnoise(ux * 2.7f, uz * 2.7f) * 0.3f
                            + vnoise(ux * 6.3f, uz * 6.3f) * 0.15f;
                    n = smooth(0.52f, 0.86f, n) * smooth(0.015f, 0.30f, dy);
                    col = mix(col, mix(new float[]{0.97f, 0.97f, 1f}, sunColor, 0.30f), n * 0.85f);
                }
                float sdDot = Math.max(0, dx * sd[0] + dy * sd[1] + dz * sd[2]);
                float disc = (float) Math.pow(sdDot, 1400.0) * 14f;
                float glow = (float) Math.pow(sdDot, 16.0) * 0.20f;
                col[0] += sunColor[0] * (disc + glow);
                col[1] += sunColor[1] * (disc + glow);
                col[2] += sunColor[2] * (disc + glow);
                color[y * W + x] = rgb(col);
            }
        }
    }

    static float[] skyTop;

    // ------------------------------------------------------------ draw

    static final int TEX_NONE = 0, TEX_GROUND = 1, TEX_CROWD = 2, TEX_CHEQUER = 3, TEX_ASPHALT = 4;

    static void draw(Mesh mesh, float[] model, int tex, float amount, float[] tint, float emissive) {
        if (mesh == null) return;
        for (int i = 0; i + 2 < mesh.indices.length; i += 3) {
            tri(mesh.verts, mesh.indices[i], mesh.indices[i + 1], mesh.indices[i + 2],
                    model, tex, amount, tint, emissive, false);
        }
    }

    static void drawRoad(Mesh mesh, boolean curb) {
        if (mesh == null) return;
        for (int i = 0; i + 2 < mesh.indices.length; i += 3) {
            tri(mesh.verts, mesh.indices[i], mesh.indices[i + 1], mesh.indices[i + 2],
                    IDENT, curb ? TEX_CROWD + 99 : TEX_ASPHALT, 0f, WHITE, 0f, true);
        }
    }

    static final float[] IDENT;

    static {
        IDENT = new float[16];
        android.opengl.Matrix.setIdentityM(IDENT, 0);
        skyTop = new float[]{0f, 0f, 0f};
    }

    static void drawCar(CarModel cm, float x, float z, float yaw, float roll) {
        float[] m = new float[16];
        android.opengl.Matrix.setIdentityM(m, 0);
        android.opengl.Matrix.translateM(m, 0, x, 0.02f, z);
        android.opengl.Matrix.rotateM(m, 0, (float) Math.toDegrees(yaw), 0, 1, 0);
        android.opengl.Matrix.rotateM(m, 0, roll, 0, 0, 1);
        draw(cm.body, m, TEX_NONE, 0f, WHITE, 0f);
        draw(cm.lights, m, TEX_NONE, 0f, WHITE, 1f);
        float[][] off = {{-0.87f, 0.35f, 1.33f}, {0.87f, 0.35f, 1.33f}, {-0.87f, 0.35f, -1.33f}, {0.87f, 0.35f, -1.33f}};
        for (float[] o : off) {
            float[] w = new float[16];
            android.opengl.Matrix.setIdentityM(w, 0);
            android.opengl.Matrix.translateM(w, 0, x, 0.02f, z);
            android.opengl.Matrix.rotateM(w, 0, (float) Math.toDegrees(yaw), 0, 1, 0);
            android.opengl.Matrix.translateM(w, 0, o[0], o[1], o[2]);
            android.opengl.Matrix.rotateM(w, 0, 90f, 0, 0, 1);
            draw(cm.wheel, w, TEX_NONE, 0f, WHITE, 0f);
        }
    }

    // ------------------------------------------------------------ raster

    static final float NEAR = 0.35f;

    static void tri(float[] verts, int ia, int ib, int ic, float[] m,
                    int tex, float amount, float[] tint, float emissive, boolean road) {
        float[][] in = {
                vertex(verts, ia, m),
                vertex(verts, ib, m),
                vertex(verts, ic, m),
        };
        float[][] poly = new float[4][];
        int n = clipNear(in, poly);
        if (n < 3) return;
        drawnTris++;
        for (int i = 1; i + 1 < n; i++) raster(poly[0], poly[i], poly[i + 1], tex, amount, tint, emissive, road);
    }

    // x,y,viewZ, world xyz, normal xyz, u,v, r,g,b, shine
    static float[] vertex(float[] verts, int i, float[] m) {
        int o = i * 12;
        float wx = m[0] * verts[o] + m[4] * verts[o + 1] + m[8] * verts[o + 2] + m[12];
        float wy = m[1] * verts[o] + m[5] * verts[o + 1] + m[9] * verts[o + 2] + m[13];
        float wz = m[2] * verts[o] + m[6] * verts[o + 1] + m[10] * verts[o + 2] + m[14];
        float nx = m[0] * verts[o + 3] + m[4] * verts[o + 4] + m[8] * verts[o + 5];
        float ny = m[1] * verts[o + 3] + m[5] * verts[o + 4] + m[9] * verts[o + 5];
        float nz = m[2] * verts[o + 3] + m[6] * verts[o + 4] + m[10] * verts[o + 5];
        float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nl < 1e-6f) nl = 1;
        float dx = wx - cam[0], dy = wy - cam[1], dz = wz - cam[2];
        float zc = dx * fwd[0] + dy * fwd[1] + dz * fwd[2];
        float xc = dx * right[0] + dy * right[1] + dz * right[2];
        float yc = dx * up[0] + dy * up[1] + dz * up[2];
        return new float[]{
                xc, yc, zc,
                wx, wy, wz,
                nx / nl, ny / nl, nz / nl,
                verts[o + 6], verts[o + 7],
                verts[o + 8], verts[o + 9], verts[o + 10], verts[o + 11]
        };
    }

    static int clipNear(float[][] in, float[][] out) {
        int n = 0;
        for (int i = 0; i < 3; i++) {
            float[] cur = in[i];
            float[] nxt = in[(i + 1) % 3];
            boolean cin = cur[2] >= NEAR;
            boolean nin = nxt[2] >= NEAR;
            if (cin) out[n++] = cur;
            if (cin != nin) {
                float t = (NEAR - cur[2]) / (nxt[2] - cur[2]);
                float[] r = new float[15];
                for (int k = 0; k < 15; k++) r[k] = cur[k] + (nxt[k] - cur[k]) * t;
                r[2] = NEAR;
                out[n++] = r;
            }
        }
        return n;
    }

    static void raster(float[] p0, float[] p1, float[] p2,
                       int tex, float amount, float[] tint, float emissive, boolean road) {
        float x0 = (p0[0] / (p0[2] * tanX) * 0.5f + 0.5f) * W;
        float y0 = (0.5f - p0[1] / (p0[2] * tanY) * 0.5f) * H;
        float x1 = (p1[0] / (p1[2] * tanX) * 0.5f + 0.5f) * W;
        float y1 = (0.5f - p1[1] / (p1[2] * tanY) * 0.5f) * H;
        float x2 = (p2[0] / (p2[2] * tanX) * 0.5f + 0.5f) * W;
        float y2 = (0.5f - p2[1] / (p2[2] * tanY) * 0.5f) * H;

        float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
        if (Math.abs(area) < 1e-6f) return;
        int minX = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2))));
        int maxX = Math.min(W - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int minY = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2))));
        int maxY = Math.min(H - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
        if (maxX < minX || maxY < minY) return;

        float inv0 = 1f / p0[2], inv1 = 1f / p1[2], inv2 = 1f / p2[2];
        float[][] v = new float[3][];
        for (int y = minY; y <= maxY; y++) {
            float py = y + 0.5f;
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f;
                float b0 = ((x1 - px) * (y2 - py) - (x2 - px) * (y1 - py)) / area;
                float b1 = ((x2 - px) * (y0 - py) - (x0 - px) * (y2 - py)) / area;
                float b2 = 1 - b0 - b1;
                if (b0 < -0.0001f || b1 < -0.0001f || b2 < -0.0001f) continue;

                float iw = b0 * inv0 + b1 * inv1 + b2 * inv2;
                if (iw <= 1e-6f) continue;
                float z = 1f / iw;
                int o = y * W + x;
                if (z >= depth[o]) continue;
                depth[o] = z;

                float s0 = b0 * inv0 * z, s1 = b1 * inv1 * z, s2 = b2 * inv2 * z;
                v[0] = p0; v[1] = p1; v[2] = p2;
                float[] c = shade(v, s0, s1, s2, tex, amount, tint, emissive, road);
                color[o] = rgb(c);
                drawnPix++;
            }
        }
    }

    static float[] shade(float[][] v, float a0, float a1, float a2,
                         int tex, float amount, float[] tint, float emissive, boolean road) {
        float nX = v[0][6] * a0 + v[1][6] * a1 + v[2][6] * a2;
        float nY = v[0][7] * a0 + v[1][7] * a1 + v[2][7] * a2;
        float nZ = v[0][8] * a0 + v[1][8] * a1 + v[2][8] * a2;
        float nl = (float) Math.sqrt(nX * nX + nY * nY + nZ * nZ);
        if (nl < 1e-5f) nl = 1;
        nX /= nl; nY /= nl; nZ /= nl;

        float wx = v[0][3] * a0 + v[1][3] * a1 + v[2][3] * a2;
        float wy = v[0][4] * a0 + v[1][4] * a1 + v[2][4] * a2;
        float wz = v[0][5] * a0 + v[1][5] * a1 + v[2][5] * a2;
        float u = v[0][9] * a0 + v[1][9] * a1 + v[2][9] * a2;
        float vv = v[0][10] * a0 + v[1][10] * a1 + v[2][10] * a2;
        float cr = v[0][11] * a0 + v[1][11] * a1 + v[2][11] * a2;
        float cg = v[0][12] * a0 + v[1][12] * a1 + v[2][12] * a2;
        float cb = v[0][13] * a0 + v[1][13] * a1 + v[2][13] * a2;
        float shine = v[0][14] * a0 + v[1][14] * a1 + v[2][14] * a2;

        float[] base;
        if (road) {
            if (tex == TEX_CROWD + 99) {
                float s = (vv - (float) Math.floor(vv)) >= 0.5f ? 1 : 0;
                base = s == 1 ? new float[]{0.90f, 0.90f, 0.88f} : new float[]{0.80f, 0.13f, 0.11f};
            } else {
                float[] as = asphalt(u * 3f, vv);
                base = new float[]{as[0] * 0.42f, as[1] * 0.42f, as[2] * 0.46f};
                float wear = 1f - 0.14f * (1 - smooth(0f, 0.16f, Math.abs(u - 0.5f)));
                base[0] *= wear; base[1] *= wear; base[2] *= wear;
                float aa = 0.001f;
                float e = Math.min(u, 1 - u);
                float edge = 1 - smooth(0.012f - aa, 0.014f + aa, e);
                float dash = ((vv * 0.85f) % 1f) >= 0.55f ? 1 : 0;
                float cx = Math.abs(u - 0.5f);
                float center = (1 - smooth(0.005f, 0.008f + aa, cx)) * dash;
                float mark = Math.min(1, edge + center);
                base[0] += (0.88f - base[0]) * mark * 0.92f;
                base[1] += (0.88f - base[1]) * mark * 0.92f;
                base[2] += (0.84f - base[2]) * mark * 0.92f;
            }
        } else {
            base = new float[]{cr * tint[0], cg * tint[1], cb * tint[2]};
            if (amount > 0.001f) {
                float[] t = sample(tex, u, vv);
                base[0] *= 1 + (t[0] - 1) * amount;
                base[1] *= 1 + (t[1] - 1) * amount;
                base[2] *= 1 + (t[2] - 1) * amount;
            }
        }

        if (FLAT) return base;
        float[] sd = normalize(sunDir);
        float ndl = Math.max(0, nX * sd[0] + nY * sd[1] + nZ * sd[2]);
        float hemi = 0.5f + 0.5f * nY;
        float[] amb = new float[]{
                groundTint[0] * 0.34f + (skyBottom[0] * 0.62f - groundTint[0] * 0.34f) * hemi,
                groundTint[1] * 0.34f + (skyBottom[1] * 0.62f - groundTint[1] * 0.34f) * hemi,
                groundTint[2] * 0.34f + (skyBottom[2] * 0.66f - groundTint[2] * 0.34f) * hemi,
        };
        float vx = cam[0] - wx, vy = cam[1] - wy, vz = cam[2] - wz;
        float vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        vx /= vl; vy /= vl; vz /= vl;
        if (nX * vx + nY * vy + nZ * vz < 0) { nX = -nX; nY = -nY; nZ = -nZ; }
        float hx = sd[0] + vx, hy = sd[1] + vy, hz = sd[2] + vz;
        float hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
        hx /= hl; hy /= hl; hz /= hl;
        float ndh = Math.max(0, nX * hx + nY * hy + nZ * hz);
        float shin = 10f + 120f * shine;
        float spec = (float) Math.pow(ndh, shin) * (0.04f + 0.95f * shine);
        float ndv = Math.max(0, nX * vx + nY * vy + nZ * vz);
        float fres = (float) Math.pow(1 - ndv, 4) * (0.05f + 0.4f * shine);

        float[] out = new float[3];
        for (int i = 0; i < 3; i++) {
            float sunI = sunColor[i] * 0.95f;
            float specI = sunColor[i] * spec * ndl + sunColor[i] * fres;
            out[i] = base[i] * (amb[i] + sunI * ndl) + specI;
        }
        if (emissive > 0) {
            out[0] = 0.92f * emissive + out[0] * (1 - emissive);
            out[1] = 0.94f * emissive + out[1] * (1 - emissive);
            out[2] = 1.0f * emissive + out[2] * (1 - emissive);
        }
        float d = (float) Math.sqrt((cam[0] - wx) * (cam[0] - wx) + (cam[1] - wy) * (cam[1] - wy) + (cam[2] - wz) * (cam[2] - wz));
        float fog = (float) (1 - Math.exp(-Math.pow(d * fogDensity, 2)));
        fog = Math.max(0, Math.min(1, fog));
        for (int i = 0; i < 3; i++) out[i] = out[i] + (fogColor[i] - out[i]) * fog;
        return out;
    }

    static float[] sample(int tex, float u, float v) {
        if (tex == TEX_GROUND) return groundTex(u, v);
        if (tex == TEX_CROWD) return crowdTex(u, v);
        if (tex == TEX_CHEQUER) return chequerTex(u, v);
        if (tex == TEX_ASPHALT) return asphalt(u, v);
        return WHITE.clone();
    }

    static float[] groundTex(float u, float v) {
        float a = fbm(u * 8f, v * 8f, 51, 5);
        float b = fbm(u * 72f, v * 72f, 77, 3);
        float c = clamp(0.55f + (a - 0.5f) * 0.55f + (b - 0.5f) * 0.35f);
        return new float[]{c, c, c};
    }

    static float[] crowdTex(float u, float v) {
        int x = (int) (u * 128) & 127, y = (int) (v * 128) & 127;
        float h = hash(x / 2, y / 2);
        if (h > 0.72f) {
            float k = hash(x / 2 + 7, y / 2 + 3);
            if (k < 0.2f) return new float[]{0.88f, 0.32f, 0.24f};
            if (k < 0.4f) return new float[]{0.24f, 0.49f, 0.79f};
            if (k < 0.6f) return new float[]{0.91f, 0.77f, 0.42f};
            if (k < 0.8f) return new float[]{0.95f, 0.95f, 0.95f};
            return new float[]{0.33f, 0.70f, 0.42f};
        }
        return new float[]{0.137f, 0.149f, 0.169f};
    }

    static float[] chequerTex(float u, float v) {
        boolean on = (((int) (u * 64)) / 8 + ((int) (v * 64)) / 8) % 2 == 0;
        float g = on ? 0.96f : 0.07f;
        return new float[]{g, g, g};
    }

    static float[] asphalt(float u, float v) {
        float c = 0.30f + 0.10f * fbm(u * 24f, v * 24f, 7, 4)
                + hash((int) (u * 256), (int) (v * 256)) * 0.08f;
        c = clamp(c);
        return new float[]{c, c, c};
    }

    static float fbm(float x, float y, int seed, int oct) {
        float sum = 0, amp = 0.5f, norm = 0;
        for (int i = 0; i < oct; i++) {
            sum += vnoise(x + seed * 3.7f, y - seed * 1.3f) * amp;
            norm += amp;
            x *= 2.03f; y *= 2.03f; amp *= 0.5f;
        }
        return sum / norm;
    }

    static float[] normalize(float[] a) {
        float l = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        if (l < 1e-6f) l = 1;
        return new float[]{a[0] / l, a[1] / l, a[2] / l};
    }

    static float[] mix(float[] a, float[] b, float t) {
        t = clamp(t);
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    static float smooth(float e0, float e1, float x) {
        float t = clamp((x - e0) / (e1 - e0));
        return t * t * (3 - 2 * t);
    }

    static float clamp(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }

    static int rgb(float[] c) {
        int r = (int) (Math.min(1, Math.max(0, c[0])) * 255);
        int g = (int) (Math.min(1, Math.max(0, c[1])) * 255);
        int b = (int) (Math.min(1, Math.max(0, c[2])) * 255);
        return (r << 16) | (g << 8) | b;
    }
}
