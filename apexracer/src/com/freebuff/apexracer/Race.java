package com.freebuff.apexracer;

/** One race session: player, rivals, timing, standings. */
final class Race {
    static final int MODE_CAREER = 0, MODE_QUICK = 1, MODE_TIME = 2;

    static final class Rival {
        float s, lane, laneTarget, speed, x, z, yaw, px, pz;
        float skill;
        int color;
        int lap;
        float progress;
        boolean finished;
    }

    final Track track;
    final int mode;
    final int laps;
    final int levelIndex;
    final Car player;
    final Rival[] field;

    int state; // 0 countdown, 1 racing, 2 finished
    float countdown = 3.8f;
    float time, lapTime, bestLap, lastLap;
    int place = 1;
    int total = 1;
    boolean newBest;

    private int prevLap;
    private boolean finished;

    Race(Track track, Levels.CarDef playerCar, int laps, int rivals, int mode, int levelIndex, int[] rivalColors) {
        this.track = track;
        this.laps = Math.max(1, laps);
        this.mode = mode;
        this.levelIndex = levelIndex;
        this.player = new Car(playerCar);
        float plen = track.length;
        player.placeAt(track, plen - 42f, 0f);
        field = new Rival[Math.max(0, rivals)];
        for (int i = 0; i < field.length; i++) {
            Rival r = new Rival();
            r.s = plen - 36f + i * 5.2f;
            r.lane = (i % 2 == 0) ? 2.8f : -2.8f;
            r.laneTarget = r.lane;
            r.skill = 0.84f + (i * 0.012f) + ((i * 7919) % 100) / 3000f;
            r.skill = MathX.clamp(r.skill, 0.84f, 0.91f);
            r.color = rivalColors[i % rivalColors.length];
            int idx = MathX.clamp((int) (r.s / Track.SPACING), 0, track.n - 1);
            r.x = track.posX(idx, r.lane);
            r.z = track.posZ(idx, r.lane);
            r.px = r.x;
            r.pz = r.z;
            r.yaw = (float) Math.atan2(track.tx[idx], track.tz[idx]);
            r.lap = -1;
            field[i] = r;
        }
        total = field.length + 1;
        prevLap = player.lap;
        player.progress = -track.length + player.lastS;
    }

    void update(float dt, Input in, boolean frozen) {
        if (state == 0) {
            countdown -= dt;
            if (countdown <= 0) {
                state = 1;
                countdown = 0;
                prevLap = player.lap;
            }
        }
        if (state == 1) {
            time += dt;
            lapTime += dt;
        }

        if (!frozen) {
            if (state == 1) {
                player.update(dt, in, track);
            }
            updateRivals(dt);
            collide();
        }

        if (player.lap != prevLap) {
            // The first crossing is the start of lap 1, not a completed lap.
            if (state == 1 && player.lap > prevLap && player.lap >= 1) {
                lastLap = lapTime;
                if (bestLap <= 0 || lapTime < bestLap) {
                    bestLap = lapTime;
                    newBest = true;
                }
            }
            lapTime = 0;
            prevLap = player.lap;
        }

        if (state == 1 && player.lap >= laps && !finished) {
            finished = true;
            state = 2;
        }

        computeStandings();
    }

    private void updateRivals(float dt) {
        if (state == 0) {
            for (Rival r : field) {
                r.speed = 0;
                int idx = MathX.clamp((int) (r.s / Track.SPACING), 0, track.n - 1);
                r.px = r.x;
                r.pz = r.z;
                r.x = track.posX(idx, r.lane);
                r.z = track.posZ(idx, r.lane);
            }
            return;
        }
        float topOfPlayer = player.def.topSpeed;
        for (Rival r : field) {
            int idx = MathX.clamp((int) (r.s / Track.SPACING), 0, track.n - 1);
            float ahead = track.curveMaxAhead(idx + 2, 12);
            float radius = (2f * Track.SPACING) / Math.max(0.006f, ahead);
            float cornerSpeed = (float) Math.sqrt(10.5f * radius);
            float target = Math.min(cornerSpeed, topOfPlayer * r.skill);

            // Gentle rubber banding keeps the pack close.
            float diff = r.progress - player.progress;
            if (diff < -160) target *= 1.05f;
            else if (diff > 160) target *= 0.94f;

            if (r.speed < target) r.speed = Math.min(target, r.speed + 9.5f * dt);
            else r.speed = Math.max(target, r.speed - 16f * dt);

            // Racing line: aim for the inside of the corner.
            float c = track.curv[idx];
            float bias = -Math.signum(c) * track.halfWidth * 0.55f;
            r.laneTarget = MathX.clamp(bias, -track.halfWidth + 2.2f, track.halfWidth - 2.2f);
            r.lane += (r.laneTarget - r.lane) * Math.min(1f, dt * 1.6f);

            r.s += r.speed * dt;
            while (r.s >= track.length) { r.s -= track.length; r.lap++; }
            while (r.s < 0) { r.s += track.length; r.lap--; }
            if (r.lap < 0) r.lap = 0;
            int i2 = MathX.clamp((int) (r.s / Track.SPACING), 0, track.n - 1);
            float f = r.s / Track.SPACING - i2;
            int j2 = (i2 + 1) % track.n;
            r.px = r.x;
            r.pz = r.z;
            r.x = MathX.lerp(track.posX(i2, r.lane), track.posX(j2, r.lane), f);
            r.z = MathX.lerp(track.posZ(i2, r.lane), track.posZ(j2, r.lane), f);
            float dx = r.x - r.px, dz = r.z - r.pz;
            if (dx * dx + dz * dz > 1e-6f) {
                float nyaw = (float) Math.atan2(dx, dz);
                r.yaw += MathX.wrapAngle(nyaw - r.yaw) * Math.min(1f, dt * 8f);
            }
            r.progress = r.lap * track.length + r.s;
            r.finished = r.lap >= laps;
        }
    }

    private void collide() {
        // Player against rivals.
        for (Rival r : field) {
            float dx = player.x - r.x, dz = player.z - r.z;
            float d2 = dx * dx + dz * dz;
            if (d2 < 2.9f * 2.9f && d2 > 1e-4f) {
                float d = (float) Math.sqrt(d2);
                float push = (2.9f - d) * 0.5f;
                player.x += dx / d * push;
                player.z += dz / d * push;
                r.lane = MathX.clamp(r.lane - Math.signum(dz * 0) - (dx / d) * 0.9f,
                        -track.halfWidth + 1.6f, track.halfWidth - 1.6f);
                player.speed *= 0.97f;
                r.speed *= 0.97f;
                player.bump = Math.max(player.bump, 0.5f);
            }
        }
        // Rivals against each other.
        for (int i = 0; i < field.length; i++) {
            for (int j = i + 1; j < field.length; j++) {
                Rival a = field[i], b = field[j];
                float dx = a.x - b.x, dz = a.z - b.z;
                if (dx * dx + dz * dz < 2.6f * 2.6f) {
                    if (a.speed > b.speed) a.speed *= 0.985f;
                    else b.speed *= 0.985f;
                }
            }
        }
    }

    private void computeStandings() {
        int better = 0;
        for (Rival r : field) {
            if (r.progress > player.progress) better++;
        }
        place = better + 1;
    }

    int rankOf(Rival r) {
        int better = 1;
        if (player.progress > r.progress) better++;
        for (Rival o : field) {
            if (o != r && o.progress > r.progress) better++;
        }
        return better;
    }

    boolean isFinished() { return finished; }

    int coins(int base) {
        int placeBonus = Math.max(0, (total - place)) * 80;
        int lapBonus = bestLap > 0 && bestLap < 40 ? 150 : 0;
        return base + placeBonus + lapBonus;
    }
}
