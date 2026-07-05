package com.tijon.epicascent.climb2;

public final class ClimbMovementProfile {
    public static final double CLIMB_SPEED = 0.055D;
    public static final double SIDE_SPEED = 0.05D;
    public static final double STEP_VERTICAL_DISTANCE = 0.36D;
    public static final double STEP_SIDE_DISTANCE = 0.36D;
    public static final int EVENT_STEP_FIRST_DELAY_TICKS = 13;
    public static final int EVENT_STEP_PERIOD_TICKS = 15;
    public static final int EVENT_STEP_MOVE_TICKS = 4;
    public static final double WALL_CORRECTION_LIMIT = 0.045D;
    public static final double MOUNT_CORRECTION_LIMIT = 0.085D;

    private ClimbMovementProfile() {
    }
}
