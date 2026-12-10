package com.freebuff.apexracer;

import android.opengl.GLES30;

import java.util.HashMap;

final class Shader {
    final int id;
    private final HashMap<String, Integer> cache = new HashMap<>();

    Shader(String vs, String fs) {
        int v = compile(GLES30.GL_VERTEX_SHADER, vs);
        int f = compile(GLES30.GL_FRAGMENT_SHADER, fs);
        id = GLES30.glCreateProgram();
        GLES30.glAttachShader(id, v);
        GLES30.glAttachShader(id, f);
        GLES30.glLinkProgram(id);
        int[] ok = new int[1];
        GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            throw new RuntimeException("Program link error: " + GLES30.glGetProgramInfoLog(id));
        }
        GLES30.glDeleteShader(v);
        GLES30.glDeleteShader(f);
    }

    private static int compile(int type, String src) {
        int s = GLES30.glCreateShader(type);
        GLES30.glShaderSource(s, src);
        GLES30.glCompileShader(s);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            throw new RuntimeException("Shader compile error: " + GLES30.glGetShaderInfoLog(s) + "\n" + src);
        }
        return s;
    }

    int loc(String name) {
        Integer i = cache.get(name);
        if (i == null) {
            i = GLES30.glGetUniformLocation(id, name);
            cache.put(name, i);
        }
        return i;
    }

    void use() { GLES30.glUseProgram(id); }
    void m4(String n, float[] m) { GLES30.glUniformMatrix4fv(loc(n), 1, false, m, 0); }
    void f1(String n, float a) { GLES30.glUniform1f(loc(n), a); }
    void f2(String n, float a, float b) { GLES30.glUniform2f(loc(n), a, b); }
    void f3(String n, float a, float b, float c) { GLES30.glUniform3f(loc(n), a, b, c); }
    void f4(String n, float a, float b, float c, float d) { GLES30.glUniform4f(loc(n), a, b, c, d); }
    void i1(String n, int a) { GLES30.glUniform1i(loc(n), a); }

    void tex(String name, int texId, int unit) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId);
        GLES30.glUniform1i(loc(name), unit);
    }
}
