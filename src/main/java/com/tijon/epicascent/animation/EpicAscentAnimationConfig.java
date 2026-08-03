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
    public static final float JUMP_WALL_MOUNT_ANIMATION_DURATION = 0.8333F;
    public static final float JUMP_WALL_MOUNT_ROOT_ALIGN_START =
        JUMP_WALL_MOUNT_ANIMATION_DURATION - WALL_MOUNT_IDLE_BRIDGE_DURATION;
    public static final float JUMP_WALL_MOUNT_PLAY_SPEED = 2.25F;
    public static final float CLIMB_MOVE_PLAY_SPEED = 1.25F;
    public static final float CLIMB_IDLE_TRANSITION = 0.2F;
    public static final float WALL_TRANSFER_IDLE_BRIDGE_DURATION = 0.15F;
    public static final float LEDGE_HANG_IDLE_TRANSITION = 0.15F;
    public static final float LEDGE_DROP_IDLE_BRIDGE_DURATION = 0.25F;
    public static final float CLIMB_HEAD_YAW_LIMIT = 90.0F;
    public static final float LEAP_UP_ANIMATION_DURATION = 1.3F;
    public static final float BACK_LEAP_ANIMATION_DURATION = 3.0167F;
    public static final float BACK_LEAP_IDLE_ALIGN_START = 2.75F;
    public static final double BACK_LEAP_ROOT_VERTICAL_DISTANCE = 1.664946D;
    public static final double BACK_LEAP_TARGET_HEIGHT_OFFSET = 0.20D;
    public static final float BACK_LEAP_WALL_VISUAL_OFFSET = -0.10F;
    // climb_back_leap is exported on a 24fps grid: BACK_LEAP_ANIMATION_DURATION (3.0167s) == 72.4 frames.
    // The exhausted-grab moment picked by animation review is frame 52.
    public static final float BACK_LEAP_TOTAL_FRAMES = BACK_LEAP_ANIMATION_DURATION * 24.0F;
    public static final float BACK_LEAP_SLIP_TRIGGER_FRAME = 52.0F;
    public static final float BACK_LEAP_SLIP_TRIGGER_TIME =
        BACK_LEAP_ANIMATION_DURATION * (BACK_LEAP_SLIP_TRIGGER_FRAME / BACK_LEAP_TOTAL_FRAMES);
    public static final float STAMINA_SLIP_ANIMATION_DURATION = 2.7667F;
    public static final float STAMINA_FALL_ANIMATION_DURATION = 0.8667F;
    public static final float STAMINA_SLIP_ROOT_ENTRY_BLEND_DURATION = 0.20F;
    public static final float STAMINA_FALL_ROOT_ENTRY_BLEND_DURATION = 0.35F;
    public static final float STAMINA_SLIP_ROOT_VISUAL_OFFSET_Y = 0.50F;
    public static final float STAMINA_SLIP_ROOT_VISUAL_OFFSET_Z = BACK_LEAP_WALL_VISUAL_OFFSET;
    public static final double WALL_STAMINA_FALL_MIN_GROUND_DISTANCE = 5.0D;
    public static final float TRANSFER_TO_HANG_ANIMATION_DURATION = 2.3667F;
    public static final float TRANSFER_TO_HANG_IDLE_ALIGN_START = 1.80F;
    public static final float TRANSFER_TO_HANG_ROOT_HEIGHT_OFFSET = 0.20F;
    public static final double TRANSFER_TO_HANG_REFERENCE_HEAD_GAP = 0.40D;
    public static final float TRANSFER_TO_HANG_ROOT_FADE_IN_START = 0.10F;
    public static final float TRANSFER_TO_HANG_ROOT_FADE_IN_END = 0.55F;
    public static final double TRANSFER_TO_HANG_ROOT_SIDE_DISTANCE = -0.399797D;
    public static final double TRANSFER_TO_HANG_ROOT_VERTICAL_DISTANCE = -0.002918D;
    public static final double TRANSFER_TO_HANG_ROOT_OUTWARD_DISTANCE = 0.479980D;
    public static final float CEILING_ROOT_CENTER_X = 0.0F;
    public static final float CEILING_ROOT_CENTER_Z = 0.0F;
    public static final float MONKEYBARS_ROOT_BASE_X = CEILING_ROOT_CENTER_X;
    public static final float MONKEYBARS_ROOT_BASE_Y = 0.317104F;
    public static final float MONKEYBARS_ROOT_BASE_Z = CEILING_ROOT_CENTER_Z;
    public static final float MONKEYBARS_PLAY_SPEED = 1.0F;
    public static final float MONKEYBARS_FACING_OFFSET_DEGREES = 180.0F;
    public static final float CEILING_HEAD_YAW_LIMIT = 30.0F;
    public static final float CEILING_HANG_IDLE_ROOT_BASE_X = CEILING_ROOT_CENTER_X;
    public static final float CEILING_HANG_IDLE_ROOT_BASE_Y = 0.317011F;
    public static final float CEILING_HANG_IDLE_ROOT_BASE_Z = CEILING_ROOT_CENTER_Z;
    public static final float CEILING_HANG_IDLE_TRANSITION = 0.12F;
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
