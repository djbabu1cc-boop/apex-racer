package com.freebuff.apexracer;

/** Builds the car meshes: body, glass, lights and a reusable wheel. */
final class CarModel {
    final Mesh body;
    final Mesh lights;
    final Mesh tail;
    final Mesh wheel;

    private static final int RING = 14;

    CarModel(int color) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;

        MeshBuilder mb = new MeshBuilder();

        float[][] sections = {
                // z, halfWidth, yBottom, yTop, squareness
                {-2.16f, 0.66f, 0.36f, 0.84f, 3.2f},
                {-2.05f, 0.80f, 0.32f, 0.92f, 3.6f},
                {-1.45f, 0.84f, 0.30f, 0.95f, 4.0f},
                {-0.45f, 0.84f, 0.29f, 0.93f, 4.4f},
                {0.45f, 0.83f, 0.29f, 0.89f, 4.4f},
                {1.25f, 0.79f, 0.30f, 0.81f, 3.8f},
                {1.75f, 0.71f, 0.32f, 0.73f, 3.4f},
                {2.02f, 0.58f, 0.35f, 0.65f, 3.0f},
                {2.16f, 0.42f, 0.39f, 0.57f, 2.6f},
        };

        float[][] rings = new float[sections.length][];
        for (int s = 0; s < sections.length; s++) {
            rings[s] = ring(sections[s][0], sections[s][1], sections[s][2], sections[s][3], sections[s][4], RING);
        }
        mb.loft(rings, RING, r, g, b, 0.85f, true);

        // Roof and cabin glass.
        float[][] cabin = {
                {-1.34f, 0.60f, 0.90f, 1.02f, 3.4f},
                {-0.95f, 0.65f, 0.92f, 1.26f, 3.0f},
                {-0.30f, 0.66f, 0.93f, 1.34f, 2.6f},
                {0.30f, 0.64f, 0.93f, 1.31f, 2.6f},
                {0.80f, 0.58f, 0.91f, 1.06f, 3.0f},
        };
        float[][] crings = new float[cabin.length][];
        for (int s = 0; s < cabin.length; s++) {
            crings[s] = ring(cabin[s][0], cabin[s][1], cabin[s][2], cabin[s][3], cabin[s][4], 12);
        }
        mb.loft(crings, 12, 0.06f, 0.07f, 0.10f, 1.0f, true);
        mb.box(0, 1.335f, -0.25f, 0.56f, 0.03f, 0.55f, r * 0.92f, g * 0.92f, b * 0.92f, 0.9f);
        // Dark tail panel and front grille hide the open ends of the body.
        mb.box(0, 0.68f, -2.23f, 0.70f, 0.28f, 0.03f, 0.10f, 0.10f, 0.12f, 0.35f);
        mb.box(0, 0.55f, 2.19f, 0.44f, 0.14f, 0.02f, 0.10f, 0.10f, 0.12f, 0.35f);

        // Front splitter and rear diffuser.
        mb.box(0, 0.26f, 2.12f, 0.70f, 0.05f, 0.12f, 0.10f, 0.10f, 0.11f, 0.35f);
        mb.box(0, 0.28f, -2.18f, 0.68f, 0.07f, 0.08f, 0.10f, 0.10f, 0.11f, 0.35f);
        // Side skirts.
        mb.box(0.80f, 0.24f, 0f, 0.05f, 0.08f, 1.20f, 0.10f, 0.10f, 0.11f, 0.35f);
        mb.box(-0.80f, 0.24f, 0f, 0.05f, 0.08f, 1.20f, 0.10f, 0.10f, 0.11f, 0.35f);
        // Mirrors.
        mb.box(0.80f, 0.96f, 0.48f, 0.13f, 0.06f, 0.10f, r, g, b, 0.85f);
        mb.box(-0.80f, 0.96f, 0.48f, 0.13f, 0.06f, 0.10f, r, g, b, 0.85f);
        // Rear wing.
        mb.box(0.52f, 1.03f, -1.96f, 0.045f, 0.13f, 0.09f, 0.12f, 0.12f, 0.13f, 0.5f);
        mb.box(-0.52f, 1.03f, -1.96f, 0.045f, 0.13f, 0.09f, 0.12f, 0.12f, 0.13f, 0.5f);
        mb.box(0, 1.17f, -2.00f, 0.80f, 0.035f, 0.19f, 0.11f, 0.11f, 0.12f, 0.75f);
        // Exhausts.
        mb.cylinderY(0.32f, 0.32f, -2.20f, 0.065f, 0.14f, 6, 0.55f, 0.55f, 0.58f, 0.9f);
        mb.cylinderY(-0.32f, 0.32f, -2.20f, 0.065f, 0.14f, 6, 0.55f, 0.55f, 0.58f, 0.9f);
        // Number plate.
        mb.box(0, 0.62f, -2.27f, 0.20f, 0.08f, 0.02f, 0.92f, 0.92f, 0.88f, 0.2f);

        body = new Mesh(mb);

        // Lights.
        MeshBuilder hl = new MeshBuilder();
        quadZ(hl, 0.36f, 0.60f, 2.17f, 0.17f, 0.07f, true);
        quadZ(hl, -0.36f, 0.60f, 2.17f, 0.17f, 0.07f, true);
        quadZ(hl, 0.40f, 0.74f, 2.09f, 0.10f, 0.025f, true);
        quadZ(hl, -0.40f, 0.74f, 2.09f, 0.10f, 0.025f, true);
        lights = new Mesh(hl);

        MeshBuilder tl = new MeshBuilder();
        quadZ(tl, 0.44f, 0.80f, -2.27f, 0.24f, 0.08f, false);
        quadZ(tl, -0.44f, 0.80f, -2.27f, 0.24f, 0.08f, false);
        tail = new Mesh(tl);

        // One wheel, axle along X, centred at the origin.
        MeshBuilder wb = new MeshBuilder();
        wb.push();
        wb.rotateZ(90);
        wb.cylinderY(0, 0, 0, 0.35f, 0.26f, 16, 0.055f, 0.055f, 0.065f, 0.05f);
        wb.pop();
        wb.push();
        wb.rotateZ(90);
        wb.cylinderY(0, 0.005f, 0, 0.215f, 0.28f, 12, 0.66f, 0.68f, 0.72f, 0.85f);
        wb.pop();
        wheel = new Mesh(wb);
    }

    private static void quadZ(MeshBuilder mb, float cx, float cy, float cz, float hw, float hh, boolean front) {
        if (front) {
            mb.quad(new float[]{cx - hw, cy - hh, cz}, new float[]{cx + hw, cy - hh, cz},
                    new float[]{cx + hw, cy + hh, cz}, new float[]{cx - hw, cy + hh, cz},
                    1, 0.98f, 0.92f, 0.9f, 0, 0, 1, 1);
        } else {
            mb.quad(new float[]{cx + hw, cy - hh, cz}, new float[]{cx - hw, cy - hh, cz},
                    new float[]{cx - hw, cy + hh, cz}, new float[]{cx + hw, cy + hh, cz},
                    1, 0.1f, 0.08f, 0.7f, 0, 0, 1, 1);
        }
    }

    private static float[] ring(float z, float hw, float y0, float y1, float n, int pts) {
        float cy = (y0 + y1) * 0.5f;
        float hh = (y1 - y0) * 0.5f;
        float[] out = new float[pts * 3];
        float exp = 2f / n;
        for (int i = 0; i < pts; i++) {
            double a = Math.PI * 2 * i / pts;
            float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
            float px = (float) Math.signum(cs) * (float) Math.pow(Math.abs(cs), exp) * hw;
            float py = (float) Math.signum(sn) * (float) Math.pow(Math.abs(sn), exp) * hh;
            out[i * 3] = px;
            out[i * 3 + 1] = cy + py;
            out[i * 3 + 2] = z;
        }
        return out;
    }
}
