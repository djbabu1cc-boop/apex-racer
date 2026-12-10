package com.freebuff.apexracer;

/** Cars, tracks and career levels. */
final class Levels {
    private Levels() {}

    static final class CarDef {
        final String name;
        final String tag;
        final float topSpeed;   // m/s
        final float accel;      // m/s^2 at low speed
        final float grip;       // 1.0 = neutral, lower = more slide
        final int color;
        final int cost;

        CarDef(String name, String tag, float topSpeed, float accel, float grip, int color, int cost) {
            this.name = name; this.tag = tag; this.topSpeed = topSpeed; this.accel = accel;
            this.grip = grip; this.color = color; this.cost = cost;
        }
    }

    static final CarDef[] CARS = {
            new CarDef("Falcon GT", "Balanced", 62f, 9.6f, 1.00f, 0xFF2E6BE6, 0),
            new CarDef("Viper RS", "Fast", 67f, 10.3f, 0.96f, 0xFFD63B2F, 3500),
            new CarDef("Nova X", "Grip", 70f, 10.8f, 0.99f, 0xFF2FA36B, 8000),
            new CarDef("Phantom Z", "Very fast", 75f, 11.5f, 0.92f, 0xFFE8E8EE, 16000),
            new CarDef("Apex One", "Hyper", 80f, 12.2f, 0.90f, 0xFFE0A32F, 28000),
    };

    static final class TrackDef {
        final String name;
        final float radius, a1, k1, p1, a2, k2, p2, stretchX, stretchZ, halfWidth;
        final float[] skyTop, skyBottom, fogColor, sunDir, sunColor, groundTint;
        final float fogDensity;
        final int sceneryStyle;
        final int controlCount;

        TrackDef(String name, float radius, float a1, float k1, float p1, float a2, float k2, float p2,
                 float stretchX, float stretchZ, float halfWidth,
                 float[] skyTop, float[] skyBottom, float[] fogColor, float[] sunDir,
                 float[] sunColor, float[] groundTint, float fogDensity, int sceneryStyle, int controlCount) {
            this.name = name;
            this.radius = radius; this.a1 = a1; this.k1 = k1; this.p1 = p1;
            this.a2 = a2; this.k2 = k2; this.p2 = p2;
            this.stretchX = stretchX; this.stretchZ = stretchZ; this.halfWidth = halfWidth;
            this.skyTop = skyTop; this.skyBottom = skyBottom; this.fogColor = fogColor;
            this.sunDir = sunDir; this.sunColor = sunColor; this.groundTint = groundTint;
            this.fogDensity = fogDensity; this.sceneryStyle = sceneryStyle; this.controlCount = controlCount;
        }
    }

    private static float[] c(float r, float g, float b) { return new float[]{r, g, b}; }

    private static final float[] DAY_TOP = c(0.16f, 0.42f, 0.82f);
    private static final float[] DAY_BOT = c(0.72f, 0.85f, 0.96f);
    private static final float[] DAY_FOG = c(0.74f, 0.85f, 0.95f);

    static final TrackDef[] TRACKS = {
            new TrackDef("Harbour Loop", 210, 0.20f, 2, 0.6f, 0.10f, 3, 1.9f, 1.15f, 0.92f, 8.5f,
                    DAY_TOP, DAY_BOT, DAY_FOG, c(0.42f, 0.62f, 0.90f), c(1.25f, 1.15f, 1.02f),
                    c(0.42f, 0.66f, 0.32f), 0.0019f, 0, 14),
            new TrackDef("Desert Rush", 250, 0.26f, 3, 1.4f, 0.12f, 2, 0.2f, 1.05f, 1.22f, 9.0f,
                    c(0.22f, 0.44f, 0.80f), c(0.96f, 0.82f, 0.62f), c(0.94f, 0.83f, 0.66f),
                    c(0.55f, 0.68f, 0.88f), c(1.30f, 1.10f, 0.86f), c(0.98f, 0.82f, 0.58f),
                    0.0022f, 1, 15),
            new TrackDef("Alpine Pass", 270, 0.22f, 2, 2.6f, 0.14f, 5, 0.7f, 1.10f, 1.00f, 8.0f,
                    c(0.10f, 0.32f, 0.72f), c(0.80f, 0.88f, 0.96f), c(0.82f, 0.89f, 0.96f),
                    c(0.30f, 0.70f, 0.90f), c(1.05f, 1.10f, 1.18f), c(0.90f, 0.94f, 0.98f),
                    0.0030f, 2, 16),
            new TrackDef("Sunset Speedway", 300, 0.16f, 2, 0.2f, 0.08f, 4, 1.1f, 1.25f, 0.90f, 9.5f,
                    c(0.20f, 0.22f, 0.52f), c(0.98f, 0.55f, 0.34f), c(0.92f, 0.58f, 0.42f),
                    c(0.85f, 0.35f, 0.30f), c(1.30f, 0.78f, 0.52f), c(0.36f, 0.52f, 0.30f),
                    0.0018f, 0, 15),
            new TrackDef("Neon Bay", 235, 0.30f, 3, 3.1f, 0.10f, 5, 0.4f, 1.00f, 1.05f, 8.5f,
                    c(0.10f, 0.14f, 0.34f), c(0.42f, 0.45f, 0.72f), c(0.30f, 0.36f, 0.62f),
                    c(0.20f, 0.55f, 0.95f), c(0.95f, 0.95f, 1.10f), c(0.28f, 0.34f, 0.36f),
                    0.0026f, 0, 16),
            new TrackDef("Grand Circuit", 340, 0.18f, 2, 1.0f, 0.12f, 3, 2.4f, 1.18f, 1.02f, 10.0f,
                    c(0.14f, 0.40f, 0.80f), c(0.76f, 0.88f, 0.96f), c(0.78f, 0.88f, 0.95f),
                    c(0.40f, 0.72f, 0.92f), c(1.28f, 1.20f, 1.05f), c(0.38f, 0.60f, 0.34f),
                    0.0016f, 0, 18),
    };

    static final class Level {
        final String name;
        final int track;
        final int laps;
        final int rivals;
        final int needPlace;
        final int reward;

        Level(String name, int track, int laps, int rivals, int needPlace, int reward) {
            this.name = name; this.track = track; this.laps = laps;
            this.rivals = rivals; this.needPlace = needPlace; this.reward = reward;
        }
    }

    static final Level[] CAREER = {
            new Level("Rookie Run", 0, 2, 3, 3, 400),
            new Level("City Sprint", 4, 2, 4, 3, 500),
            new Level("Sand Storm", 1, 2, 5, 3, 600),
            new Level("Mountain Climb", 2, 2, 5, 3, 700),
            new Level("Night Shift", 4, 3, 5, 2, 900),
            new Level("Coastal Dash", 0, 3, 6, 2, 1100),
            new Level("Heat Haze", 1, 3, 6, 2, 1300),
            new Level("Frozen Line", 2, 3, 6, 2, 1500),
            new Level("Redline", 3, 3, 7, 1, 1900),
            new Level("Proving Ground", 5, 3, 7, 1, 2300),
            new Level("Apex Masters", 5, 4, 7, 1, 3000),
            new Level("Champion Final", 3, 4, 7, 1, 5000),
    };

    static final int RIVAL_COLORS[] = {
            0xFFD63B2F, 0xFF2FA36B, 0xFFE0A32F, 0xFF8E44AD,
            0xFF16A3B8, 0xFFEE7B2E, 0xFFC9D2DC,
    };
}
