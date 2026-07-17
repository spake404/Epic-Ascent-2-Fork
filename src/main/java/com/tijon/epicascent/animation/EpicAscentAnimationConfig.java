package com.tijon.epicascent.animation;

import com.tijon.epicascent.config.EpicAscentClientConfig;

public final class EpicAscentAnimationConfig {
    public static final float WALL_MOUNT_PLAY_SPEED = 1.5F;
    public static final float WALL_MOUNT_ANIMATION_DURATION = 1.2667F;
    public static final float WALL_MOUNT_MOVE_START = 0.05F;
    public static final float WALL_MOUNT_MOVE_END = 0.95F;
    public static final float WALL_MOUNT_IDLE_ALIGN_START = WALL_MOUNT_MOVE_START;
    public static final float WALL_MOUNT_IDLE_ALIGN_END = WALL_MOUNT_MOVE_END;
    public static final float WALL_MOUNT_IDLE_BRIDGE_DURATION = 0.15F;
    public static final float CLIMB_MOVE_PLAY_SPEED = 1.25F;
    public static final float CLIMB_IDLE_TRANSITION = 0.2F;
    public static final float WALL_TRANSFER_IDLE_BRIDGE_DURATION = 0.15F;
    public static final float LEDGE_HANG_IDLE_TRANSITION = 0.15F;
    public static final float LEDGE_DROP_IDLE_BRIDGE_DURATION = 0.25F;
    public static final float CLIMB_HEAD_YAW_LIMIT = 90.0F;
    public static final float STEP_MOVE_EVENT_TIME = 0.35F;
    public static final float STEP_PLAY_SPEED = 1.0F;
    public static final float LEAP_UP_ANIMATION_DURATION = 1.3F;
    public static final float DROP_DOWN_ANIMATION_DURATION = 1.5F;
    public static final float WALL_TRANSFER_ANIMATION_DURATION = 1.5F;
    public static final float WALL_TRANSFER_RIGHT_ANIMATION_DURATION = 1.6667F;
    public static final float WALL_TRANSFER_MOVE_START = 0.60F;
    public static final float WALL_TRANSFER_MOVE_END = 1.00F;
    public static final float LEDGE_DROP_IDLE_ALIGN_START = 0.90F;
    public static final float LEDGE_DROP_IDLE_ALIGN_END = 1.10F;
    public static final float LEDGE_DROP_CONTACT_TIME = 1.10F;
    public static final float LEDGE_DROP_PULL_END_TIME = 1.25F;
    public static final float LEDGE_CLIMB_ENTRY_BELOW_TOP = 1.70F;
    public static final float LEDGE_CLIMB_ENTRY_ALIGN_DURATION = 0.15F;
    public static final float LEDGE_HANG_IDLE_ROOT_BASE_X = 0.0F;
    public static final float LEDGE_HANG_IDLE_ROOT_BASE_Y = 0F;
    public static final float LEDGE_HANG_IDLE_ROOT_BASE_Z = 0F;

    private EpicAscentAnimationConfig() {
    }

    public static float dropDownDistance() {
        return EpicAscentClientConfig.dropDownDistance();
    }

    public static float dropDownMoveStart() {
        return EpicAscentClientConfig.dropDownMoveStart();
    }

    public static float dropDownMoveEnd() {
        return EpicAscentClientConfig.dropDownMoveEnd();
    }

    public static float dropDownFallEndProgress() {
        return EpicAscentClientConfig.dropDownFallEndProgress();
    }

    public static float dropDownFallDistanceFraction() {
        return EpicAscentClientConfig.dropDownFallDistanceFraction();
    }

    public static float dropDownBrakeEndProgress() {
        return EpicAscentClientConfig.dropDownBrakeEndProgress();
    }

    public static float leapUpMoveStart() {
        return EpicAscentClientConfig.leapUpMoveStart();
    }

    public static float leapUpMoveEnd() {
        return EpicAscentClientConfig.leapUpMoveEnd();
    }

    public static float leapUpStartSpeed() {
        return EpicAscentClientConfig.leapUpStartSpeed();
    }

    public static float leapUpEndSpeed() {
        return EpicAscentClientConfig.leapUpEndSpeed();
    }

    public static float leapUpEaseOutCubicDistance() {
        return EpicAscentClientConfig.leapUpEaseOutCubicDistance();
    }

    public static float leapUpQuadraticDecayDistance() {
        return EpicAscentClientConfig.leapUpQuadraticDecayDistance();
    }

    public static float leapUpWallStickSpeed() {
        return EpicAscentClientConfig.leapUpWallStickSpeed();
    }
}
