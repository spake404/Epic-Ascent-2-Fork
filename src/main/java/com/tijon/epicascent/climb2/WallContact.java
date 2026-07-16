package com.tijon.epicascent.climb2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class WallContact {
    private final Direction directionToWall;
    private final Direction normalDirection;
    private final Vec3 wallNormal;
    private final Vec3 anchorPos;
    private final BlockPos wallBlock;
    private final AABB surfaceBox;
    private final double distance;
    private final double intentDot;
    private final double score;

    WallContact(
        Direction directionToWall,
        Vec3 anchorPos,
        BlockPos wallBlock,
        AABB surfaceBox,
        double distance,
        double intentDot,
        double score
    ) {
        this.directionToWall = directionToWall;
        this.normalDirection = directionToWall.getOpposite();
        this.wallNormal = ClimbOrientation.normalFromDirection(this.normalDirection);
        this.anchorPos = anchorPos;
        this.wallBlock = wallBlock;
        this.surfaceBox = surfaceBox;
        this.distance = distance;
        this.intentDot = intentDot;
        this.score = score;
    }

    public Direction directionToWall() {
        return directionToWall;
    }

    public Direction normalDirection() {
        return normalDirection;
    }

    public Vec3 wallNormal() {
        return wallNormal;
    }

    public Vec3 anchorPos() {
        return anchorPos;
    }

    public BlockPos wallBlock() {
        return wallBlock;
    }

    public AABB surfaceBox() {
        return surfaceBox;
    }

    public double distance() {
        return distance;
    }

    public double intentDot() {
        return intentDot;
    }

    public double score() {
        return score;
    }

    public float modelYaw() {
        return ClimbOrientation.modelYawFacingWall(wallNormal);
    }
}
