package com.tijon.epicascent.climb2;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CeilingContactSolver {
    private static final double SUPPORT_MARGIN = 0.02D;
    private static final double MAX_HORIZONTAL_REACH = 0.24D;
    private static final double MAX_SURFACE_STEP = 0.55D;

    private CeilingContactSolver() {
    }

    public static CeilingContact fromSurface(
        Player player,
        BlockPos blockPos,
        AABB surfaceBox,
        Vec3 desiredPosition,
        double clearance
    ) {
        if (player == null || blockPos == null || surfaceBox == null || desiredPosition == null) {
            return null;
        }

        double minX = surfaceBox.minX + SUPPORT_MARGIN;
        double maxX = surfaceBox.maxX - SUPPORT_MARGIN;
        double minZ = surfaceBox.minZ + SUPPORT_MARGIN;
        double maxZ = surfaceBox.maxZ - SUPPORT_MARGIN;
        if (minX > maxX || minZ > maxZ) {
            return null;
        }

        double targetX = Mth.clamp(desiredPosition.x, minX, maxX);
        double targetZ = Mth.clamp(desiredPosition.z, minZ, maxZ);
        double horizontalReach = Math.hypot(targetX - desiredPosition.x, targetZ - desiredPosition.z);
        if (horizontalReach > MAX_HORIZONTAL_REACH) {
            return null;
        }

        double targetY = surfaceBox.minY - player.getBbHeight() - clearance;
        Vec3 anchor = new Vec3(targetX, targetY, targetZ);
        return isBodyClearAt(player, anchor)
            ? new CeilingContact(blockPos.immutable(), surfaceBox.minY, clearance, anchor)
            : null;
    }

    public static CeilingContact findAt(
        Player player,
        Vec3 desiredPosition,
        double expectedSurfaceY,
        double clearance
    ) {
        if (player == null || desiredPosition == null) {
            return null;
        }

        int centerX = Mth.floor(desiredPosition.x);
        int centerZ = Mth.floor(desiredPosition.z);
        int centerY = Mth.floor(expectedSurfaceY);
        CeilingContact best = null;
        double bestScore = Double.POSITIVE_INFINITY;

        for (int blockX = centerX - 1; blockX <= centerX + 1; blockX++) {
            for (int blockZ = centerZ - 1; blockZ <= centerZ + 1; blockZ++) {
                for (int blockY = centerY - 1; blockY <= centerY + 1; blockY++) {
                    BlockPos blockPos = new BlockPos(blockX, blockY, blockZ);
                    BlockState state = player.level().getBlockState(blockPos);
                    VoxelShape shape = state.getCollisionShape(player.level(), blockPos, CollisionContext.of(player));
                    if (shape.isEmpty()) {
                        continue;
                    }

                    for (AABB localBox : shape.toAabbs()) {
                        AABB surfaceBox = localBox.move(blockX, blockY, blockZ);
                        double surfaceDelta = Math.abs(surfaceBox.minY - expectedSurfaceY);
                        if (surfaceDelta > MAX_SURFACE_STEP) {
                            continue;
                        }

                        CeilingContact contact = fromSurface(player, blockPos, surfaceBox, desiredPosition, clearance);
                        if (contact == null) {
                            continue;
                        }

                        double score = contact.anchorPos().distanceToSqr(desiredPosition)
                            + surfaceDelta * surfaceDelta * 0.001D;
                        if (score < bestScore) {
                            bestScore = score;
                            best = contact;
                        }
                    }
                }
            }
        }

        return best;
    }

    public static CeilingContact findStored(
        Player player,
        BlockPos supportBlock,
        double expectedSurfaceY,
        Vec3 desiredPosition,
        double clearance
    ) {
        if (player == null || supportBlock == null || desiredPosition == null) {
            return null;
        }

        BlockState state = player.level().getBlockState(supportBlock);
        VoxelShape shape = state.getCollisionShape(player.level(), supportBlock, CollisionContext.of(player));
        CeilingContact best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (AABB localBox : shape.toAabbs()) {
            AABB surfaceBox = localBox.move(supportBlock.getX(), supportBlock.getY(), supportBlock.getZ());
            double surfaceDelta = Math.abs(surfaceBox.minY - expectedSurfaceY);
            if (surfaceDelta > MAX_SURFACE_STEP) {
                continue;
            }

            CeilingContact contact = fromSurface(player, supportBlock, surfaceBox, desiredPosition, clearance);
            if (contact == null) {
                continue;
            }

            double score = contact.anchorPos().distanceToSqr(desiredPosition) + surfaceDelta * surfaceDelta;
            if (score < bestScore) {
                bestScore = score;
                best = contact;
            }
        }
        return best;
    }

    private static boolean isBodyClearAt(Player player, Vec3 position) {
        Vec3 movement = position.subtract(player.position());
        return player.level().noCollision(player, player.getBoundingBox().move(movement));
    }
}
