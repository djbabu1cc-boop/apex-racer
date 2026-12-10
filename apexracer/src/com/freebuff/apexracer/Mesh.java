package com.freebuff.apexracer;

import android.opengl.GLES30;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/** Static indexed mesh with an interleaved vertex layout (12 floats per vertex). */
final class Mesh {
    static final int STRIDE = 12 * 4;
    private static final int[] VAO = new int[1];

    private int vao, vbo, ibo, count;

    Mesh(MeshBuilder b) {
        float[] verts = b.vertices();
        int[] inds = b.indices();
        count = inds.length;
        if (count == 0) return;

        GLES30.glGenVertexArrays(1, VAO, 0);
        vao = VAO[0];
        GLES30.glBindVertexArray(vao);

        int[] bufs = new int[2];
        GLES30.glGenBuffers(2, bufs, 0);
        vbo = bufs[0];
        ibo = bufs[1];

        FloatBuffer fb = ByteBuffer.allocateDirect(verts.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(verts).position(0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.length * 4, fb, GLES30.GL_STATIC_DRAW);

        IntBuffer ib = ByteBuffer.allocateDirect(inds.length * 4)
                .order(ByteOrder.nativeOrder()).asIntBuffer();
        ib.put(inds).position(0);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, inds.length * 4, ib, GLES30.GL_STATIC_DRAW);

        int offset = 0;
        int[] sizes = {3, 3, 2, 3, 1};
        for (int i = 0; i < sizes.length; i++) {
            GLES30.glEnableVertexAttribArray(i);
            GLES30.glVertexAttribPointer(i, sizes[i], GLES30.GL_FLOAT, false, STRIDE, offset);
            offset += sizes[i] * 4;
        }
        GLES30.glBindVertexArray(0);
    }

    void draw() {
        if (count == 0) return;
        GLES30.glBindVertexArray(vao);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, count, GLES30.GL_UNSIGNED_INT, 0);
        GLES30.glBindVertexArray(0);
    }
}
