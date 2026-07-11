package com.tijon.epicascent.climb2.action;

import com.tijon.epicascent.animation.EpicAscentAnimations;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;

public enum ClimbActionType {
    NONE,
    WALL_MOUNT,
    WALL_DISMOUNT,
    LEAP_UP,
    DROP_DOWN,
    LEDGE_CLIMB_UP,
    LEDGE_DROP_DOWN,
    STEP_UP,
    STEP_DOWN,
    STEP_LEFT,
    STEP_RIGHT,
    STEP_UP_LEFT,
    STEP_UP_RIGHT,
    STEP_DOWN_LEFT,
    STEP_DOWN_RIGHT;

    public AssetAccessor<? extends StaticAnimation> animation() {
        return switch (this) {
            case WALL_MOUNT -> EpicAscentAnimations.WALL_MOUNT;
            case WALL_DISMOUNT -> EpicAscentAnimations.WALL_DISMOUNT;
            case LEAP_UP -> EpicAscentAnimations.CLIMB_LEAP_UP;
            case DROP_DOWN -> EpicAscentAnimations.CLIMB_DROP_DOWN;
            case LEDGE_CLIMB_UP -> EpicAscentAnimations.LEDGE_CLIMB_UP;
            case LEDGE_DROP_DOWN -> EpicAscentAnimations.LEDGE_DROP_DOWN;
            case STEP_UP -> EpicAscentAnimations.CLIMB_UP_STEP;
            case STEP_DOWN -> EpicAscentAnimations.CLIMB_DOWN_STEP;
            case STEP_LEFT -> EpicAscentAnimations.CLIMB_LEFT_STEP;
            case STEP_RIGHT -> EpicAscentAnimations.CLIMB_RIGHT_STEP;
            case STEP_UP_LEFT -> EpicAscentAnimations.CLIMB_UP_LEFT_STEP;
            case STEP_UP_RIGHT -> EpicAscentAnimations.CLIMB_UP_RIGHT_STEP;
            case STEP_DOWN_LEFT -> EpicAscentAnimations.CLIMB_DOWN_LEFT_STEP;
            case STEP_DOWN_RIGHT -> EpicAscentAnimations.CLIMB_DOWN_RIGHT_STEP;
            case NONE -> null;
        };
    }

    public ClimbMovementControlMode movementControlMode() {
        return switch (this) {
            case WALL_MOUNT -> ClimbMovementControlMode.TARGET_CORRECTION;
            case LEAP_UP, LEDGE_CLIMB_UP, LEDGE_DROP_DOWN -> ClimbMovementControlMode.ROOT_MOTION;
            case STEP_UP, STEP_DOWN, STEP_LEFT, STEP_RIGHT,
                STEP_UP_LEFT, STEP_UP_RIGHT, STEP_DOWN_LEFT, STEP_DOWN_RIGHT ->
                ClimbMovementControlMode.DISCRETE_STEP;
            case WALL_DISMOUNT, DROP_DOWN -> ClimbMovementControlMode.CLEAR;
            case NONE -> ClimbMovementControlMode.PRESERVE;
        };
    }

    public boolean returnsToWall() {
        return switch (this) {
            case WALL_MOUNT, LEAP_UP, LEDGE_DROP_DOWN, STEP_UP, STEP_DOWN, STEP_LEFT, STEP_RIGHT,
                STEP_UP_LEFT, STEP_UP_RIGHT, STEP_DOWN_LEFT, STEP_DOWN_RIGHT -> true;
            default -> false;
        };
    }

    public boolean isStepMove() {
        return switch (this) {
            case STEP_UP, STEP_DOWN, STEP_LEFT, STEP_RIGHT,
                STEP_UP_LEFT, STEP_UP_RIGHT, STEP_DOWN_LEFT, STEP_DOWN_RIGHT -> true;
            default -> false;
        };
    }

    public double stepInputX() {
        return switch (this) {
            case STEP_LEFT, STEP_UP_LEFT, STEP_DOWN_LEFT -> -1.0D;
            case STEP_RIGHT, STEP_UP_RIGHT, STEP_DOWN_RIGHT -> 1.0D;
            default -> 0.0D;
        };
    }

    public double stepInputY() {
        return switch (this) {
            case STEP_UP, STEP_UP_LEFT, STEP_UP_RIGHT -> 1.0D;
            case STEP_DOWN, STEP_DOWN_LEFT, STEP_DOWN_RIGHT -> -1.0D;
            default -> 0.0D;
        };
    }
}
