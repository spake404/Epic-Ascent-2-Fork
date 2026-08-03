package com.tijon.epicascent.climb2.action;

import com.tijon.epicascent.animation.EpicAscentAnimations;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;

public enum ClimbActionType {
    NONE,
    WALL_MOUNT,
    JUMP_WALL_MOUNT,
    WALL_MOUNT_IDLE_BRIDGE,
    WALL_DISMOUNT,
    WALL_TRANSFER_LEFT,
    WALL_TRANSFER_IDLE_BRIDGE,
    WALL_TRANSFER_RIGHT,
    WALL_TRANSFER_RIGHT_IDLE_BRIDGE,
    LEAP_UP,
    BACK_LEAP,
    DROP_DOWN,
    LEDGE_CLIMB_UP,
    LEDGE_DROP_DOWN,
    LEDGE_DROP_IDLE_BRIDGE,
    TRANSFER_TO_HANG,
    STAMINA_SLIP,
    STAMINA_FALL;

    public AssetAccessor<? extends StaticAnimation> animation() {
        return switch (this) {
            case WALL_MOUNT -> EpicAscentAnimations.WALL_MOUNT;
            case JUMP_WALL_MOUNT -> EpicAscentAnimations.JUMP_WALL_MOUNT;
            case WALL_MOUNT_IDLE_BRIDGE -> EpicAscentAnimations.WALL_MOUNT_IDLE_BRIDGE;
            case WALL_DISMOUNT -> EpicAscentAnimations.WALL_DISMOUNT;
            case WALL_TRANSFER_LEFT -> EpicAscentAnimations.WALL_TRANSFER_LEFT;
            case WALL_TRANSFER_IDLE_BRIDGE -> EpicAscentAnimations.WALL_TRANSFER_IDLE_BRIDGE;
            case WALL_TRANSFER_RIGHT -> EpicAscentAnimations.WALL_TRANSFER_RIGHT;
            case WALL_TRANSFER_RIGHT_IDLE_BRIDGE -> EpicAscentAnimations.WALL_TRANSFER_RIGHT_IDLE_BRIDGE;
            case LEAP_UP -> EpicAscentAnimations.CLIMB_LEAP_UP;
            case BACK_LEAP -> EpicAscentAnimations.CLIMB_BACK_LEAP;
            case DROP_DOWN -> EpicAscentAnimations.CLIMB_DROP_DOWN;
            case LEDGE_CLIMB_UP -> EpicAscentAnimations.LEDGE_CLIMB_UP;
            case LEDGE_DROP_DOWN -> EpicAscentAnimations.LEDGE_DROP_DOWN;
            case LEDGE_DROP_IDLE_BRIDGE -> EpicAscentAnimations.LEDGE_DROP_IDLE_BRIDGE;
            case TRANSFER_TO_HANG -> EpicAscentAnimations.TRANSFER_TO_HANG;
            case STAMINA_SLIP -> EpicAscentAnimations.STAMINA_SLIP;
            case STAMINA_FALL -> EpicAscentAnimations.STAMINA_FALL;
            case NONE -> null;
        };
    }

    public ClimbMovementControlMode movementControlMode() {
        return switch (this) {
            case WALL_MOUNT, JUMP_WALL_MOUNT, WALL_TRANSFER_LEFT, WALL_TRANSFER_RIGHT, LEAP_UP, BACK_LEAP, DROP_DOWN,
                LEDGE_CLIMB_UP, LEDGE_DROP_DOWN, TRANSFER_TO_HANG ->
                ClimbMovementControlMode.ROOT_MOTION;
            case WALL_MOUNT_IDLE_BRIDGE, WALL_DISMOUNT, WALL_TRANSFER_IDLE_BRIDGE, WALL_TRANSFER_RIGHT_IDLE_BRIDGE,
                LEDGE_DROP_IDLE_BRIDGE, STAMINA_SLIP, STAMINA_FALL -> ClimbMovementControlMode.CLEAR;
            case NONE -> ClimbMovementControlMode.PRESERVE;
        };
    }

    public boolean returnsToWall() {
        return switch (this) {
            case WALL_MOUNT, JUMP_WALL_MOUNT, WALL_MOUNT_IDLE_BRIDGE, WALL_TRANSFER_LEFT, WALL_TRANSFER_IDLE_BRIDGE,
                WALL_TRANSFER_RIGHT, WALL_TRANSFER_RIGHT_IDLE_BRIDGE, LEAP_UP, LEDGE_DROP_DOWN,
                BACK_LEAP,
                LEDGE_DROP_IDLE_BRIDGE -> true;
            default -> false;
        };
    }

}
