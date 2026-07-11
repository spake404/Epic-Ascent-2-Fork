package com.tijon.epicascent.climb2.action;

public enum ClimbMovementControlMode {
    PRESERVE,
    CLEAR,
    TARGET_CORRECTION,
    ROOT_MOTION,
    DISCRETE_STEP;

    public boolean clearsVelocityOnStart() {
        return this != PRESERVE;
    }
}
