package com.tijon.epicascent.climb2;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class LedgeDropDetector {
    private static final double INPUT_DEADZONE = 0.25D;
    private static final double INPUT_DEADZONE_SQR = INPUT_DEADZONE * INPUT_DEADZONE;
    private static final double EDGE_PROBE_DISTANCE = 0.68D;
    private static final double EDGE_SUPPORT_RADIUS = 0.18D;
    private static final double SUPPORT_PROBE_DEPTH = 0.12D;
    private static final double[] WALL_OUTSIDE_OFFSETS = {0.20D, 0.34D, 0.48D};
    private static final double[] WALL_DROP_OFFSETS = {0.65D, 0.95D, 1.25D, 1.55D};
    private static final double[] WALL_SIDE_OFFSETS = {0.0D, -0.25D, 0.25D};

    private LedgeDropDetector() {
    }

    public static WallContact findDropContact(ServerPlayer player, float inputX, float inputY) {
        if (player == null) {
            return null;
        }

        if (!player.onGround()) {
            return null;
        }

        if (!player.isShiftKeyDown()) {
            return null;
        }

        double inputMagnitudeSqr = inputX * inputX + inputY * inputY;
        if (inputMagnitudeSqr < INPUT_DEADZONE_SQR) {
            return null;
        }

        Vec3 outward = ClimbOrientation.inputWorldVector(player.getYRot(), inputX, inputY);
        Direction outwardDirection = horizontalDirection(outward);
        if (outwardDirection == null) {
            return null;
        }

        Vec3 axisOutward = ClimbOrientation.directionVector(outwardDirection);
        Vec3 edgeProbe = player.position().add(axisOutward.scale(EDGE_PROBE_DISTANCE));
        if (hasSupport(player, edgeProbe)) {
            return null;
        }

        Vec3 normal = ClimbOrientation.normalFromDirection(outwardDirection);
        if (normal.lengthSqr() < 1.0E-6D) {
            return null;
        }

        Vec3 side = ClimbOrientation.wallRightAxis(normal);
        for (double sideOffset : WALL_SIDE_OFFSETS) {
            for (double outsideOffset : WALL_OUTSIDE_OFFSETS) {
                for (double drop : WALL_DROP_OFFSETS) {
                    Vec3 hangingProbe = player.position()
                        .add(axisOutward.scale(outsideOffset))
                        .add(side.scale(sideOffset))
                        .add(0.0D, -drop, 0.0D);
                    WallContact contact = WallContactSolver.findForNormal(player, hangingProbe, normal);
                    if (contact != null) {
                        return contact;
                    }
                }
            }
        }

        return null;
    }

    private static boolean hasSupport(ServerPlayer player, Vec3 feetCenter) {
        AABB probe = new AABB(
            feetCenter.x - EDGE_SUPPORT_RADIUS,
            feetCenter.y - SUPPORT_PROBE_DEPTH,
            feetCenter.z - EDGE_SUPPORT_RADIUS,
            feetCenter.x + EDGE_SUPPORT_RADIUS,
            feetCenter.y + 0.02D,
            feetCenter.z + EDGE_SUPPORT_RADIUS
        );
        return player.level().getBlockCollisions(player, probe).iterator().hasNext();
    }

    private static Direction horizontalDirection(Vec3 vector) {
        Vec3 horizontal = ClimbOrientation.normalizeHorizontal(vector);
        if (horizontal.lengthSqr() < 1.0E-6D) {
            return null;
        }

        return Direction.getNearest((float) horizontal.x, 0.0F, (float) horizontal.z);
    }
}
