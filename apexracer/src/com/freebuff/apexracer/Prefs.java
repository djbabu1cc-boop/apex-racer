package com.freebuff.apexracer;

import android.content.Context;
import android.content.SharedPreferences;

/** Saved progress. */
final class Prefs {
    private static SharedPreferences sp;

    static int coins;
    static int unlocked;       // number of career levels completed
    static int carsMask = 1;   // bit per car owned
    static int selectedCar;
    static int controls;       // 0 buttons, 1 tilt
    static int laps = 3;
    static int rivals = 5;
    static final float[] bestLap = new float[Levels.TRACKS.length];

    static void init(Context c) {
        sp = c.getSharedPreferences("apexracer", Context.MODE_PRIVATE);
        coins = sp.getInt("coins", 1200);
        unlocked = sp.getInt("unlocked", 0);
        carsMask = sp.getInt("cars", 1);
        selectedCar = MathX.clamp(sp.getInt("car", 0), 0, Levels.CARS.length - 1);
        controls = sp.getInt("controls", 0);
        laps = MathX.clamp(sp.getInt("laps", 3), 1, 5);
        rivals = MathX.clamp(sp.getInt("rivals", 5), 0, 7);
        for (int i = 0; i < bestLap.length; i++) bestLap[i] = sp.getFloat("best_" + i, 0f);
    }

    static void save() {
        if (sp == null) return;
        sp.edit()
                .putInt("coins", coins)
                .putInt("unlocked", unlocked)
                .putInt("cars", carsMask)
                .putInt("car", selectedCar)
                .putInt("controls", controls)
                .putInt("laps", laps)
                .putInt("rivals", rivals)
                .apply();
    }

    static void setBest(int track, float seconds) {
        if (track < 0 || track >= bestLap.length) return;
        if (bestLap[track] <= 0 || seconds < bestLap[track]) {
            bestLap[track] = seconds;
            if (sp != null) sp.edit().putFloat("best_" + track, seconds).apply();
        }
    }

    static boolean ownsCar(int i) { return (carsMask & (1 << i)) != 0; }

    static void ownCar(int i) {
        carsMask |= (1 << i);
        save();
    }
}
