package com.freebuff.apexracer;

import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import java.util.HashMap;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

final class Renderer implements GLSurfaceView.Renderer {

    /** Data the HUD reads each frame. */
    static final class Snap {
        volatile float kmh, gear, time, bestLap, lapTime, nitro, countdown, speedFrac;
        volatile int lap, laps, place, total, state, mode, playerIdx;
        volatile float playerX, playerZ;
        volatile float[] rivalX = new float[8];
        volatile float[] rivalZ = new float[8];
        volatile int rivalCount;
        volatile Track track;
        volatile boolean onRoad;
        volatile boolean boostReady;
    }

    final Snap snap = new Snap();
    final Input input = new Input();

    private Shader shObj, shSky, shRoad, shShadow;
    private int texAsphalt, texGround, texCrowd, texChequer, texShadow, texWhite;
    private Mesh skyMesh, shadowQuad;
    private final Track[] tracks = new Track[Levels.TRACKS.length];
    private final TrackArt[] arts = new TrackArt[Levels.TRACKS.length];
    private final HashMap<Integer, CarModel> models = new HashMap<>();
    private final float[] proj = new float[16], view = new float[16], vp = new float[16];
    private final float[] model = new float[16], mvp = new float[16], tmp = new float[16];

    private int width = 1, height = 1;
    private long lastNanos;

    volatile Race race;
    volatile boolean paused;
    volatile int showcaseTrack;
    volatile int showcaseColor = Levels.CARS[0].color;

    private float camX, camY, camZ, orbit;
    private boolean snapCam;

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        // A new GL context means old buffer names are dead. Drop them and rebuild lazily.
        java.util.Arrays.fill(arts, null);
        models.clear();
        GLES30.glClearColor(0.7f, 0.8f, 0.9f, 1f);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthFunc(GLES30.GL_LEQUAL);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);

        shObj = new Shader(Shaders.OBJECT_VS, Shaders.OBJECT_FS);
        shSky = new Shader(Shaders.SKY_VS, Shaders.SKY_FS);
        shRoad = new Shader(Shaders.OBJECT_VS, Shaders.ROAD_FS);
        shShadow = new Shader(Shaders.SHADOW_VS, Shaders.SHADOW_FS);

        texAsphalt = Textures.asphalt();
        texGround = Textures.ground();
        texCrowd = Textures.crowd();
        texChequer = Textures.chequer();
        texShadow = Textures.shadow();
        texWhite = Textures.chequer();

        MeshBuilder sb = new MeshBuilder();
        sb.tri(new float[]{-1, -1, 0}, new float[]{3, -1, 0}, new float[]{-1, 3, 0}, 1, 1, 1, 0, 0, 0, 1, 0, 0, 1);
        skyMesh = new Mesh(sb);

        MeshBuilder qb = new MeshBuilder();
        qb.quad(new float[]{-1, 0, 1}, new float[]{1, 0, 1}, new float[]{1, 0, -1}, new float[]{-1, 0, -1},
                1, 1, 1, 0, 0, 0, 1, 1);
        shadowQuad = new Mesh(qb);
        snapCam = true;
        lastNanos = 0;
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int w, int h) {
        width = Math.max(1, w);
        height = Math.max(1, h);
        GLES30.glViewport(0, 0, width, height);
    }

    Track trackFor(int i) {
        int k = MathX.clamp(i, 0, Levels.TRACKS.length - 1);
        if (tracks[k] == null) tracks[k] = new Track(Levels.TRACKS[k]);
        return tracks[k];
    }

    TrackArt artFor(int i) {
        int k = MathX.clamp(i, 0, Levels.TRACKS.length - 1);
        if (arts[k] == null) arts[k] = new TrackArt(trackFor(k));
        return arts[k];
    }

    Track showcaseTrackObj() { return trackFor(showcaseTrack); }

    void setRace(Race r) {
        race = r;
        paused = false;
        snapCam = true;
        input.release();
    }

    void clearRace() { race = null; paused = false; }

    private CarModel modelFor(int color) {
        CarModel m = models.get(color);
        if (m == null) {
            m = new CarModel(color);
            models.put(color, m);
        }
        return m;
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0.016f : (now - lastNanos) / 1e9f;
        lastNanos = now;
        dt = MathX.clamp(dt, 0.001f, 0.05f);

        Race r = race;
        if (r != null && !paused) r.update(dt, input, false);

        Track t = r != null ? r.track : trackFor(showcaseTrack);
        TrackArt art = r != null ? artFor(indexOfTrack(r.track)) : artFor(showcaseTrack);

        GLES30.glClearColor(t.fogColor[0], t.fogColor[1], t.fogColor[2], 1f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        updateCamera(dt, r, t);
        float fovY = 62f;
        if (r != null) fovY += 9f * MathX.clamp(Math.abs(r.player.speed) / r.player.def.topSpeed, 0f, 1f);
        frameFov = fovY;
        Matrix.perspectiveM(proj, 0, fovY, width / (float) height, 0.35f, 3200f);
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);

        drawSky(t);
        drawScene(t, art, r);

        updateSnap(r, t);
    }

    private int indexOfTrack(Track t) {
        for (int i = 0; i < tracks.length; i++) {
            if (tracks[i] == t) return i;
        }
        return 0;
    }

    private void updateCamera(float dt, Race r, Track t) {
        if (r != null) {
            Car c = r.player;
            float fx = (float) Math.sin(c.yaw), fz = (float) Math.cos(c.yaw);
            float frac = MathX.clamp(Math.abs(c.speed) / Math.max(c.def.topSpeed, 1f), 0f, 1f);
            float back = 9.2f + frac * 1.8f;
            float tx = c.x - fx * back;
            float tz = c.z - fz * back;
            float ty = 3.45f + frac * 0.35f;
            if (snapCam) {
                camX = tx; camY = ty; camZ = tz;
                snapCam = false;
            }
            float k = Math.min(1f, dt * 8f);
            camX += (tx - camX) * k;
            camY += (ty - camY) * k;
            camZ += (tz - camZ) * k;
            camY = Math.max(camY, 1.1f);

            float shake = c.bump * 0.35f;
            float sx = (float) Math.sin(System.nanoTime() * 0.00004) * shake;
            float sy = (float) Math.cos(System.nanoTime() * 0.00005) * shake * 0.6f;

            Matrix.setLookAtM(view, 0,
                    camX + sx, camY + sy, camZ,
                    c.x + fx * 7.5f, 1.15f, c.z + fz * 7.5f,
                    0, 1, 0);
        } else {
            orbit += dt * 0.20f;
            Track st = t;
            float cx = st.px[0], cz = st.pz[0];
            float rad = 15.5f;
            camX = cx + (float) Math.cos(orbit) * rad;
            camZ = cz + (float) Math.sin(orbit) * rad;
            camY = 4.4f + (float) Math.sin(orbit * 0.7f) * 0.5f;
            Matrix.setLookAtM(view, 0, camX, camY, camZ, cx, 1.0f, cz, 0, 1, 0);
            snapCam = true;
        }
    }

    // ---------------------------------------------------------------- sky

    private void drawSky(Track t) {
        float rx = view[0], ry = view[1], rz = view[2];
        float ux = view[4], uy = view[5], uz = view[6];
        float fx = -view[8], fy = -view[9], fz = -view[10];

        shSky.use();
        shSky.f3("uRight", rx, ry, rz);
        shSky.f3("uUp", ux, uy, uz);
        shSky.f3("uFwd", fx, fy, fz);
        float tanY = (float) Math.tan(Math.toRadians(frameFov * 0.5));
        float tanX = tanY * (width / (float) height);
        shSky.f2("uTanFov", tanX, tanY);
        shSky.f3("uTop", t.skyTop[0], t.skyTop[1], t.skyTop[2]);
        shSky.f3("uBottom", t.skyBottom[0], t.skyBottom[1], t.skyBottom[2]);
        shSky.f3("uSunDir", t.sunDir[0], t.sunDir[1], t.sunDir[2]);
        shSky.f3("uSunColor", t.sunColor[0], t.sunColor[1], t.sunColor[2]);
        shSky.f3("uFogColor", t.fogColor[0], t.fogColor[1], t.fogColor[2]);

        GLES30.glDepthMask(false);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        Matrix.setIdentityM(model, 0);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        shSky.m4("uMVP", mvp);
        skyMesh.draw();
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthMask(true);
    }

    private float frameFov = 62f;

    // ---------------------------------------------------------------- scene

    private void useObjects(Track t) {
        shObj.use();
        shObj.f3("uCam", camX, camY, camZ);
        shObj.f3("uSunDir", t.sunDir[0], t.sunDir[1], t.sunDir[2]);
        shObj.f3("uSunColor", t.sunColor[0] * 0.95f, t.sunColor[1] * 0.95f, t.sunColor[2] * 0.95f);
        shObj.f3("uSkyColor", t.skyBottom[0] * 0.62f, t.skyBottom[1] * 0.62f, t.skyBottom[2] * 0.66f);
        shObj.f3("uGroundAmb", t.groundTint[0] * 0.34f, t.groundTint[1] * 0.34f, t.groundTint[2] * 0.34f);
        shObj.f3("uFogColor", t.fogColor[0], t.fogColor[1], t.fogColor[2]);
        shObj.f1("uFogDensity", t.fogDensity);
        shObj.f3("uTint", 1f, 1f, 1f);
        shObj.f1("uTexAmount", 0f);
        shObj.f1("uEmissive", 0f);
        shObj.f3("uEmissiveColor", 0f, 0f, 0f);
        shObj.f1("uAlpha", 1f);
        shObj.tex("uTex", texWhite, 0);
    }

    private void drawScene(Track t, TrackArt art, Race r) {
        // Ground
        useObjects(t);
        shObj.f3("uTint", t.groundTint[0] * 1.85f, t.groundTint[1] * 1.85f, t.groundTint[2] * 1.85f);
        shObj.f1("uTexAmount", 1f);
        shObj.tex("uTex", texGround, 0);
        Matrix.setIdentityM(model, 0);
        drawMesh(art.ground);

        // Mountains
        useObjects(t);
        shObj.f3("uTint", 0.75f, 0.80f, 0.90f);
        Matrix.setIdentityM(model, 0);
        drawMesh(art.mountains);

        // Road and kerbs
        shRoad.use();
        shRoad.f3("uCam", camX, camY, camZ);
        shRoad.f3("uSunDir", t.sunDir[0], t.sunDir[1], t.sunDir[2]);
        shRoad.f3("uSunColor", t.sunColor[0] * 0.95f, t.sunColor[1] * 0.95f, t.sunColor[2] * 0.95f);
        shRoad.f3("uSkyColor", t.skyBottom[0] * 0.62f, t.skyBottom[1] * 0.62f, t.skyBottom[2] * 0.66f);
        shRoad.f3("uGroundAmb", t.groundTint[0] * 0.34f, t.groundTint[1] * 0.34f, t.groundTint[2] * 0.34f);
        shRoad.f3("uFogColor", t.fogColor[0], t.fogColor[1], t.fogColor[2]);
        shRoad.f1("uFogDensity", t.fogDensity);
        shRoad.tex("uTex", texAsphalt, 0);
        shRoad.f1("uKind", 0f);
        Matrix.setIdentityM(model, 0);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        shRoad.m4("uMVP", mvp);
        shRoad.m4("uModel", model);
        art.road.draw();
        shRoad.f1("uKind", 1f);
        art.curb.draw();

        // Static structures
        useObjects(t);
        Matrix.setIdentityM(model, 0);
        drawMesh(art.walls);
        drawMesh(art.props);
        drawMesh(art.structures);

        useObjects(t);
        shObj.f1("uTexAmount", 1f);
        shObj.tex("uTex", texCrowd, 0);
        drawMesh(art.crowd);

        useObjects(t);
        shObj.f1("uTexAmount", 1f);
        shObj.tex("uTex", texChequer, 0);
        drawMesh(art.chequer);

        // Cars
        GLES30.glEnable(GLES30.GL_BLEND);
        drawShadows(t, r);
        GLES30.glDisable(GLES30.GL_BLEND);

        if (r != null) {
            for (Race.Rival rv : r.field) {
                CarModel cm = modelFor(rv.color);
                drawCar(cm, rv.x, rv.z, rv.yaw, 0, 0, rv.speed * 2f, 0, 0f);
            }
            Car c = r.player;
            float steerDeg = c.steerVis * 28f;
            float brake = input.brake;
            drawCar(modelFor(c.def.color), c.x, c.z, c.yaw, c.bodyRoll, c.bodyPitch,
                    c.wheelSpin, steerDeg, brake);
        } else {
            CarModel cm = modelFor(showcaseColor);
            int i = 3;
            float sx = t.px[i] + t.nx[i] * 3.2f;
            float sz = t.pz[i] + t.nz[i] * 3.2f;
            float yaw = (float) Math.atan2(t.tx[i], t.tz[i]);
            drawCar(cm, sx, sz, yaw, 0, 0, 0, 0, 0);
        }
    }

    private void drawShadows(Track t, Race r) {
        shShadow.use();
        shShadow.tex("uTex", texShadow, 0);
        shShadow.f1("uAlpha", 0.62f);
        if (r != null) {
            for (Race.Rival rv : r.field) drawShadowQuad(rv.x, rv.z, rv.yaw, 1.05f);
            drawShadowQuad(r.player.x, r.player.z, r.player.yaw, 1.05f);
        } else {
            int i = 3;
            drawShadowQuad(t.px[i] + t.nx[i] * 3.2f, t.pz[i] + t.nz[i] * 3.2f,
                    (float) Math.atan2(t.tx[i], t.tz[i]), 1.05f);
        }
    }

    private void drawShadowQuad(float x, float z, float yaw, float scale) {
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, 0.045f, z);
        Matrix.rotateM(model, 0, (float) Math.toDegrees(yaw), 0, 1, 0);
        Matrix.scaleM(model, 0, 1.25f * scale, 1f, 2.35f * scale);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        shShadow.m4("uMVP", mvp);
        GLES30.glDepthMask(false);
        shadowQuad.draw();
        GLES30.glDepthMask(true);
    }

    private void drawMesh(Mesh m) {
        if (m == null) return;
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        shObj.m4("uMVP", mvp);
        shObj.m4("uModel", model);
        m.draw();
    }

    private void drawCar(CarModel cm, float x, float z, float yaw, float rollDeg, float pitchDeg,
                         float wheelSpinRad, float steerDeg, float brake) {
        useObjects(race != null ? race.track : trackFor(showcaseTrack));
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, 0.02f, z);
        Matrix.rotateM(model, 0, (float) Math.toDegrees(yaw), 0, 1, 0);
        Matrix.rotateM(model, 0, pitchDeg, 1, 0, 0);
        Matrix.rotateM(model, 0, rollDeg, 0, 0, 1);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        shObj.m4("uMVP", mvp);
        shObj.m4("uModel", model);
        shObj.f1("uTexAmount", 0f);
        cm.body.draw();

        // Headlights
        shObj.f1("uEmissive", 1f);
        shObj.f3("uEmissiveColor", 0.92f, 0.94f, 1.0f);
        shObj.m4("uMVP", mvp);
        shObj.m4("uModel", model);
        cm.lights.draw();
        shObj.f3("uEmissiveColor", 1.0f + brake * 1.1f, 0.07f, 0.05f);
        cm.tail.draw();
        shObj.f1("uEmissive", 0f);

        // Wheels
        float[][] off = {
                {-0.87f, 0.35f, 1.33f, 1}, {0.87f, 0.35f, 1.33f, 1},
                {-0.87f, 0.35f, -1.33f, 0}, {0.87f, 0.35f, -1.33f, 0},
        };
        for (float[] o : off) {
            Matrix.setIdentityM(tmp, 0);
            Matrix.translateM(tmp, 0, x, 0.02f, z);
            Matrix.rotateM(tmp, 0, (float) Math.toDegrees(yaw), 0, 1, 0);
            Matrix.translateM(tmp, 0, o[0], o[1], o[2]);
            if (o[3] > 0) Matrix.rotateM(tmp, 0, steerDeg, 0, 1, 0);
            Matrix.rotateM(tmp, 0, (float) Math.toDegrees(wheelSpinRad), 1, 0, 0);
            Matrix.rotateM(tmp, 0, 90f, 0, 0, 1);
            Matrix.multiplyMM(mvp, 0, vp, 0, tmp, 0);
            shObj.m4("uMVP", mvp);
            shObj.m4("uModel", tmp);
            cm.wheel.draw();
        }
    }

    private void updateSnap(Race r, Track t) {
        Snap s = snap;
        s.track = t;
        if (r == null) {
            s.state = -1;
            s.rivalCount = 0;
            return;
        }
        Car c = r.player;
        s.kmh = c.kmh();
        s.gear = c.gear();
        s.speedFrac = MathX.clamp(Math.abs(c.speed) / c.def.topSpeed, 0f, 1f);
        s.time = r.time;
        s.lapTime = r.lapTime;
        s.bestLap = r.bestLap;
        s.nitro = c.nitro;
        s.countdown = r.countdown;
        s.lap = MathX.clamp(c.lap + 1, 1, r.laps);
        s.laps = r.laps;
        s.place = r.place;
        s.total = r.total;
        s.state = r.state;
        s.mode = r.mode;
        s.playerIdx = c.idx;
        s.playerX = c.x;
        s.playerZ = c.z;
        s.onRoad = !c.offRoad;
        s.boostReady = c.nitro > 0.2f;
        frameFov = 62f + 9f * s.speedFrac;
        int n = Math.min(r.field.length, 8);
        s.rivalCount = n;
        for (int i = 0; i < n; i++) {
            s.rivalX[i] = r.field[i].x;
            s.rivalZ[i] = r.field[i].z;
        }
    }
}
