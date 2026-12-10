package com.freebuff.apexracer;

/** Shared control state between the UI thread and the render thread. */
final class Input {
    volatile float throttle;
    volatile float brake;
    volatile float steerBtn;
    volatile float tilt;
    volatile boolean boost;
    volatile int controlMode; // 0 = buttons, 1 = tilt, 2 = auto throttle

    float steer() {
        return MathX.clamp(steerBtn + tilt, -1f, 1f);
    }

    void release() {
        throttle = 0;
        brake = 0;
        steerBtn = 0;
        tilt = 0;
        boost = false;
    }
}
