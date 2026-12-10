package com.freebuff.apexracer;

/** Player car: arcade physics with a stable scalar speed model. */
final class Car {
    final Levels.CarDef def;

    float x, z, yaw, speed;
    float steerVis;
    float wheelSpin;
    float bodyRoll, bodyPitch;
    float nitro = 1f;
    int idx;
    float lateral;
    boolean offRoad;
    boolean hitWall;
    float bump;
    int lap;
    float lastS;
    float progress;

    Car(Levels.CarDef def) {
        this.def = def;
    }

    void placeAt(Track t, float s, float lane) {
        int i = MathX.clamp((int) (s / Track.SPACING), 0, t.n - 1);
        idx = i;
        float f = s / Track.SPACING - i;
        int j = (i + 1) % t.n;
        x = MathX.lerp(t.posX(i, lane), t.posX(j, lane), f);
        z = MathX.lerp(t.posZ(i, lane), t.posZ(j, lane), f);
        yaw = (float) Math.atan2(t.tx[i], t.tz[i]);
        speed = 0;
        lastS = s;
        lap = -1;   // the first line crossing only starts lap 1
        progress = -t.length + s;
        steerVis = 0;
    }

    void update(float dt, Input in, Track t) {
        float throttle = in.throttle;
        float brake = in.brake;
        float steer = in.steer();
        boolean boosting = in.boost && nitro > 0.01f;

        if (boosting) nitro = MathX.clamp(nitro - dt * 0.30f, 0f, 1f);
        else nitro = MathX.clamp(nitro + dt * 0.045f, 0f, 1f);

        float top = def.topSpeed * (boosting ? 1.16f : 1f);
        float engine = def.accel * (boosting ? 1.55f : 1f);
        float sp = Math.abs(speed) / Math.max(top, 1f);
        if (throttle > 0.01f) {
            speed += engine * (1 - MathX.clamp(sp, 0f, 1f)) * throttle * dt;
        } else {
            speed -= Math.signum(speed) * 2.2f * dt;
            if (Math.abs(speed) < 0.2f) speed = 0;
        }
        if (brake > 0.01f) {
            if (speed > 0.3f) speed -= 19f * brake * dt;
            else speed = Math.max(-9f, speed - 7f * brake * dt);
        }
        speed -= speed * 0.055f * dt;
        if (offRoad) {
            speed -= speed * 1.15f * dt;
        }
        speed = MathX.clamp(speed, -9f, top);

        // Steering.
        float steerScale = def.grip * (offRoad ? 0.72f : 1f);
        steerVis += (steer - steerVis) * Math.min(1f, dt * 9f);
        float grip = MathX.clamp(Math.abs(speed) / 5f, 0f, 1f);
        float turn = 2.15f / (1f + Math.abs(speed) * 0.033f);
        float dir = speed >= 0 ? 1f : -1f;
        yaw += steerVis * turn * grip * dir * steerScale * dt;
        // Cornering scrub.
        speed -= Math.abs(steerVis) * Math.abs(speed) * 0.0009f * Math.abs(speed) * dt;

        bump = Math.max(0f, bump - dt * 2f);

        x += Math.sin(yaw) * speed * dt;
        z += Math.cos(yaw) * speed * dt;
        wheelSpin += speed * dt / 0.36f;

        int i = t.nearest(x, z, idx);
        idx = i;
        lateral = t.lateral(i, x, z);
        offRoad = Math.abs(lateral) > t.halfWidth + 1.3f;

        float limit = t.wallOffset - 0.75f;
        hitWall = false;
        if (Math.abs(lateral) > limit) {
            float over = Math.abs(lateral) - limit;
            float sign = Math.signum(lateral);
            x -= t.nx[i] * over * sign;
            z -= t.nz[i] * over * sign;
            speed *= 0.72f;
            float trackYaw = (float) Math.atan2(t.tx[i], t.tz[i]);
            yaw += MathX.wrapAngle(trackYaw - yaw) * 0.12f;
            lateral = t.lateral(i, x, z);
            hitWall = true;
            bump = 1f;
        }

        float s = i * Track.SPACING;
        if (lastS > t.length * 0.8f && s < t.length * 0.2f && speed > 0) lap++;
        if (lastS < t.length * 0.2f && s > t.length * 0.8f && lap > -1) lap--;
        lastS = s;
        progress = lap * t.length + s;

        float targetRoll = -steerVis * MathX.clamp(Math.abs(speed) / def.topSpeed, 0f, 1f) * 5.2f;
        bodyRoll += (targetRoll - bodyRoll) * Math.min(1f, dt * 6f);
        float targetPitch = MathX.clamp((throttle > 0.1f ? -1.2f : 0f) + (brake > 0.1f ? 2.0f : 0f), -2f, 2f);
        bodyPitch += (targetPitch - bodyPitch) * Math.min(1f, dt * 5f);
    }

    float kmh() { return Math.abs(speed) * 3.6f; }

    int gear() {
        float v = Math.abs(speed);
        if (v < 0.5f) return 1;
        return MathX.clamp((int) (v / (def.topSpeed * 0.78f) * 6f) + 1, 1, 6);
    }

    float padX() { return x; }
    float padZ() { return z; }
}
