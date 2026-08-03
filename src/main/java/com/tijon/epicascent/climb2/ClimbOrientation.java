package com.tijon.epicascent.climb2;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class ClimbOrientation {
    private ClimbOrientation() {
    }

    public static float modelYawFacingWall(Vec3 wallNormal) {
        Direction directionToWall = directionToWall(wallNormal);
        return directionToWall == null ? 0.0F : yawForHorizontalVector(Vec3.atLowerCornerOf(directionToWall.getNormal()));
    }

    public static float modelYawFacingDirection(Vec3 direction) {
        return yawForHorizontalVector(direction);
    }

    public static float modelYawFacingDirection(Vec3 direction, float yawOffsetDegrees) {
        return Mth.wrapDegrees(yawForHorizontalVector(direction) + yawOffsetDegrees);
    }

    public static Direction normalDirection(Vec3 wallNormal) {
        Vec3 normal = normalizeHorizontal(wallNormal);
        if (normal.lengthSqr() < 1.0E-6D) {
            return null;
        }
        return Direction.getNearest((float) normal.x, 0.0F, (float) normal.z);
    }

    public static Direction directionToWall(Vec3 wallNormal) {
        Direction normal = normalDirection(wallNormal);
        return normal == null ? null : normal.getOpposite();
    }

    public static Vec3 normalFromDirection(Direction normalDirection) {
        return normalDirection == null ? Vec3.ZERO : Vec3.atLowerCornerOf(normalDirection.getNormal());
    }

    public static Vec3 directionVector(Direction direction) {
        return direction == null ? Vec3.ZERO : Vec3.atLowerCornerOf(direction.getNormal());
    }

    public static Vec3 wallRightAxis(Vec3 wallNormal) {
        Vec3 normal = normalizeHorizontal(wallNormal);
        Vec3 side = new Vec3(0.0D, 1.0D, 0.0D).cross(normal);
        return side.lengthSqr() < 1.0E-6D ? new Vec3(1.0D, 0.0D, 0.0D) : side.normalize();
    }

    public static Vec3 inputWorldVector(float playerYaw, double inputX, double inputY) {
        float yaw = playerYaw * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0D, Mth.cos(yaw));
        Vec3 right = new Vec3(forward.z, 0.0D, -forward.x);
        Vec3 wanted = forward.scale(inputY).add(right.scale(inputX));
        return wanted.lengthSqr() < 1.0E-6D ? Vec3.ZERO : wanted.normalize();
    }

    public static Vec3 ceilingInputWorldVector(float playerYaw, double inputX, double inputY) {
        float yaw = playerYaw * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0D, Mth.cos(yaw));
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        Vec3 wanted = forward.scale(inputY).add(right.scale(inputX));
        return wanted.lengthSqr() < 1.0E-6D ? Vec3.ZERO : wanted.normalize();
    }

    public static Vec3 normalizeHorizontal(Vec3 vector) {
        if (vector == null) {
            return Vec3.ZERO;
        }

        Vec3 horizontal = new Vec3(vector.x, 0.0D, vector.z);
        return horizontal.lengthSqr() < 1.0E-6D ? Vec3.ZERO : horizontal.normalize();
    }

    private static float yawForHorizontalVector(Vec3 direction) {
        Vec3 horizontal = normalizeHorizontal(direction);
        if (horizontal.lengthSqr() < 1.0E-6D) {
            return 0.0F;
        }
        return (float) (Mth.atan2(-horizontal.x, horizontal.z) * Mth.RAD_TO_DEG);
    }
}
