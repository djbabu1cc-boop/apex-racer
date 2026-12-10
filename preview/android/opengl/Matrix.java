package android.opengl;

/** Minimal desktop stand-in for the Android Matrix helpers used by MeshBuilder. */
public final class Matrix {
    public static void setIdentityM(float[] m, int off) {
        for (int i = 0; i < 16; i++) m[off + i] = 0;
        m[off] = 1; m[off + 5] = 1; m[off + 10] = 1; m[off + 15] = 1;
    }

    public static void multiplyMM(float[] r, int ro, float[] a, int ao, float[] b, int bo) {
        float[] t = new float[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float s = 0;
                for (int k = 0; k < 4; k++) {
                    s += a[ao + k * 4 + row] * b[bo + col * 4 + k];
                }
                t[col * 4 + row] = s;
            }
        }
        System.arraycopy(t, 0, r, ro, 16);
    }

    public static void multiplyMV(float[] r, int ro, float[] m, int mo, float[] v, int vo) {
        float x = v[vo], y = v[vo + 1], z = v[vo + 2], w = v[vo + 3];
        for (int i = 0; i < 4; i++) {
            r[ro + i] = m[mo + i] * x + m[mo + 4 + i] * y + m[mo + 8 + i] * z + m[mo + 12 + i] * w;
        }
    }

    public static void translateM(float[] m, int off, float x, float y, float z) {
        float[] t = new float[16];
        setIdentityM(t, 0);
        t[12] = x; t[13] = y; t[14] = z;
        multiplyMM(m, off, m, off, t, 0);
    }

    public static void scaleM(float[] m, int off, float x, float y, float z) {
        float[] t = new float[16];
        setIdentityM(t, 0);
        t[0] = x; t[5] = y; t[10] = z;
        multiplyMM(m, off, m, off, t, 0);
    }

    public static void rotateM(float[] m, int off, float a, float x, float y, float z) {
        float[] t = new float[16];
        setIdentityM(t, 0);
        float rad = (float) Math.toRadians(a);
        float c = (float) Math.cos(rad), s = (float) Math.sin(rad);
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len < 1e-6f) return;
        x /= len; y /= len; z /= len;
        float nc = 1 - c;
        t[0] = x * x * nc + c;
        t[1] = x * y * nc + z * s;
        t[2] = x * z * nc - y * s;
        t[4] = y * x * nc - z * s;
        t[5] = y * y * nc + c;
        t[6] = y * z * nc + x * s;
        t[8] = z * x * nc + y * s;
        t[9] = z * y * nc - x * s;
        t[10] = z * z * nc + c;
        multiplyMM(m, off, m, off, t, 0);
    }
}
