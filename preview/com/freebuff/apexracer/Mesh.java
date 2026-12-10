package com.freebuff.apexracer;

/** Desktop stand-in that keeps the CPU-side vertex data instead of uploading to GL. */
final class Mesh {
    final float[] verts;
    final int[] indices;

    Mesh(MeshBuilder b) {
        verts = b.vertices();
        indices = b.indices();
    }

    void draw() { }

    void release() { }
}
