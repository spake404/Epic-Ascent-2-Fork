package com.tijon.epicascent.climb2;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class LedgeDetector {
    private static final double HEAD_PROBE_HEIGHT = 1.90D;
    private static final double HEAD_PROBE_RADIUS = 0.19D;
    private static final double HEAD_PROBE_FORWARD = 0.34D;

    private LedgeDetector() {
    }

    public static boolean canStartClimbUp(Player player, WallContact lowerContact) {
        return canStartClimbUp(player, player.position(), lowerContact);
    }

    public static boolean canStartClimbUp(Player player, Vec3 basePos, WallContact lowerContact) {
        if (lowerContact == null || lowerContact.wallNormal().lengthSqr() < 1.0E-6D) {
            return false;
        }

        Direction directionToWall = lowerContact.directionToWall();
        Vec3 towardWall = ClimbOrientation.directionVector(directionToWall);
        if (towardWall.lengthSqr() < 1.0E-6D) {
            return false;
        }

        Vec3 headCenter = basePos
            .add(0.0D, HEAD_PROBE_HEIGHT, 0.0D)
            .add(towardWall.scale(HEAD_PROBE_FORWARD));
        AABB headProbe = new AABB(
            headCenter.x - HEAD_PROBE_RADIUS,
            headCenter.y - HEAD_PROBE_RADIUS,
            headCenter.z - HEAD_PROBE_RADIUS,
            headCenter.x + HEAD_PROBE_RADIUS,
            headCenter.y + HEAD_PROBE_RADIUS,
            headCenter.z + HEAD_PROBE_RADIUS
        );
        return !player.level().getBlockCollisions(player, headProbe).iterator().hasNext();
    }
}
