package com.tijon.epicascent.climb2;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ClimbGroundSupportDetector {
    private static final double FOOT_INSET = 0.06D;
    private static final double WALL_CLEARANCE = 0.08D;
    private static final double PROBE_DEPTH = 0.14D;
    private static final double TOP_TOLERANCE = 0.06D;

    private ClimbGroundSupportDetector() {
    }

    public static boolean hasSupport(ServerPlayer player, Vec3 wallNormal) {
        if (player == null) {
            return false;
        }

        AABB playerBox = player.getBoundingBox();
        Vec3 outward = ClimbOrientation.normalizeHorizontal(wallNormal).scale(WALL_CLEARANCE);
        AABB footProbe = new AABB(
            playerBox.minX + FOOT_INSET + outward.x,
            playerBox.minY - PROBE_DEPTH,
            playerBox.minZ + FOOT_INSET + outward.z,
            playerBox.maxX - FOOT_INSET + outward.x,
            playerBox.minY + TOP_TOLERANCE,
            playerBox.maxZ - FOOT_INSET + outward.z
        );

        double feetY = playerBox.minY;
        for (VoxelShape collision : player.level().getBlockCollisions(player, footProbe)) {
            for (AABB box : collision.toAabbs()) {
                if (!overlapsHorizontally(footProbe, box)) {
                    continue;
                }

                double topY = box.maxY;
                if (topY >= feetY - PROBE_DEPTH && topY <= feetY + TOP_TOLERANCE) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean overlapsHorizontally(AABB first, AABB second) {
        return first.maxX > second.minX
            && first.minX < second.maxX
            && first.maxZ > second.minZ
            && first.minZ < second.maxZ;
    }
}
