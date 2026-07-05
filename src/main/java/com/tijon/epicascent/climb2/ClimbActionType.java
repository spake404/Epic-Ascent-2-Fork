package com.tijon.epicascent.climb2;

import com.tijon.epicascent.compat.EpicAscentAnimations;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;

public enum ClimbActionType {
    NONE,
    WALL_MOUNT,
    WALL_DISMOUNT,
    LEAP_UP,
    DROP_DOWN,
    LEDGE_CLIMB_UP,
    LEDGE_DROP_DOWN;

    public AssetAccessor<? extends StaticAnimation> animation() {
        return switch (this) {
            case WALL_MOUNT -> EpicAscentAnimations.WALL_MOUNT;
            case WALL_DISMOUNT -> EpicAscentAnimations.WALL_DISMOUNT;
            case LEAP_UP -> EpicAscentAnimations.CLIMB_LEAP_UP;
            case DROP_DOWN -> EpicAscentAnimations.CLIMB_DROP_DOWN;
            case LEDGE_CLIMB_UP -> EpicAscentAnimations.LEDGE_CLIMB_UP;
            case LEDGE_DROP_DOWN -> EpicAscentAnimations.LEDGE_DROP_DOWN;
            case NONE -> null;
        };
    }

    public ClimbAnimationKey animationKey() {
        return switch (this) {
            case WALL_MOUNT -> ClimbAnimationKey.MOUNT;
            case WALL_DISMOUNT -> ClimbAnimationKey.DISMOUNT;
            case LEAP_UP -> ClimbAnimationKey.LEAP_UP;
            case DROP_DOWN -> ClimbAnimationKey.DROP_DOWN;
            case LEDGE_CLIMB_UP -> ClimbAnimationKey.LEDGE_CLIMB_UP;
            case LEDGE_DROP_DOWN -> ClimbAnimationKey.LEDGE_DROP_DOWN;
            case NONE -> ClimbAnimationKey.IDLE;
        };
    }

    public float staminaCost() {
        return switch (this) {
            case LEAP_UP, LEDGE_CLIMB_UP -> 2.0F;
            default -> 0.0F;
        };
    }

    public boolean takesOverVelocity() {
        return switch (this) {
            case LEDGE_CLIMB_UP, LEDGE_DROP_DOWN -> true;
            default -> false;
        };
    }

    public boolean returnsToWall() {
        return switch (this) {
            case WALL_MOUNT, LEAP_UP -> true;
            default -> false;
        };
    }
}
