package com.tijon.epicascent.climb2;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class WallCornerTransferSolver {
    private static final double TRANSFER_SIDE_DISTANCE = 0.50D;
    private static final double TRANSFER_ALONG_DISTANCE = 0.55D;
    private static final double PERPENDICULAR_DOT_LIMIT = 0.1D;

    private WallCornerTransferSolver() {
    }

    public static WallContact findLeftInnerCorner(ServerPlayer player, ClimbSession session) {
        Vec3 currentNormal = ClimbOrientation.normalizeHorizontal(session.wallNormal);
        if (currentNormal.lengthSqr() < 1.0E-6D) {
            return null;
        }

        Vec3 left = ClimbOrientation.wallRightAxis(currentNormal).scale(-1.0D);
        Vec3 targetNormal = left.scale(-1.0D);
        Vec3 targetProbePos = player.position()
            .add(left.scale(TRANSFER_SIDE_DISTANCE))
            .add(currentNormal.scale(TRANSFER_ALONG_DISTANCE));
        WallContact target = WallContactSolver.findForNormal(player, targetProbePos, targetNormal);
        if (target == null) {
            return null;
        }

        double normalDot = Math.abs(currentNormal.dot(target.wallNormal()));
        return normalDot <= PERPENDICULAR_DOT_LIMIT && hasTransferWallHeight(player, target)
            ? target
            : null;
    }

    public static WallContact findRightInnerCorner(ServerPlayer player, ClimbSession session) {
        Vec3 currentNormal = ClimbOrientation.normalizeHorizontal(session.wallNormal);
        if (currentNormal.lengthSqr() < 1.0E-6D) {
            return null;
        }

        Vec3 right = ClimbOrientation.wallRightAxis(currentNormal);
        Vec3 targetNormal = right.scale(-1.0D);
        Vec3 targetProbePos = player.position()
            .add(right.scale(TRANSFER_SIDE_DISTANCE))
            .add(currentNormal.scale(TRANSFER_ALONG_DISTANCE));
        WallContact target = WallContactSolver.findForNormal(player, targetProbePos, targetNormal);
        if (target == null) {
            return null;
        }

        double normalDot = Math.abs(currentNormal.dot(target.wallNormal()));
        return normalDot <= PERPENDICULAR_DOT_LIMIT && hasTransferWallHeight(player, target)
            ? target
            : null;
    }

    private static boolean hasTransferWallHeight(ServerPlayer player, WallContact target) {
        LowWallClimbDetector.HeightClass heightClass = LowWallClimbDetector
            .classifyAt(player, target, target.anchorPos())
            .heightClass();
        return heightClass == LowWallClimbDetector.HeightClass.TWO_BLOCK
            || heightClass == LowWallClimbDetector.HeightClass.TALL;
    }
}
