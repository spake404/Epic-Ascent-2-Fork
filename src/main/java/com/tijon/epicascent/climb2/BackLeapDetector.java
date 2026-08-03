package com.tijon.epicascent.climb2;

import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BackLeapDetector {
    private static final double BACK_LEAP_MIN_HEAD_GAP = 0.45D;
    private static final double BACK_LEAP_MAX_HEAD_GAP = 0.75D;
    private static final double TRANSFER_MIN_HEAD_GAP = 0.25D;
    private static final double TRANSFER_MAX_HEAD_GAP = 0.55D;
    private static final double TRANSFER_PREFERRED_HEAD_GAP = 0.40D;
    private static final double WALL_GAP = 0.05D;
    private static final double MIN_FACE_WIDTH_PADDING = 0.02D;
    private static final int PATH_SAMPLES = 20;
    private static final double PATH_OVERSHOOT = 0.30D;
    private static final double CEILING_SURFACE_STEP = 0.55D;
    private static final double MIN_CEILING_LATERAL_OVERLAP = 0.20D;
    private static final double TRANSFER_PATH_RISE = 0.16D;

    private BackLeapDetector() {
    }

    public static Target findTarget(Player player, WallContact currentContact) {
        TransitionTarget transition = findTransitionTarget(player, currentContact);
        return transition == null ? null : transition.backLeapTarget();
    }

    public static TransferTarget findTransferTarget(Player player, WallContact currentContact) {
        TransitionTarget transition = findTransitionTarget(player, currentContact);
        return transition == null ? null : transition.transferTarget();
    }

    public static TransitionTarget findTransitionTarget(Player player, WallContact currentContact) {
        if (player == null || currentContact == null) {
            return null;
        }

        Direction normalDirection = currentContact.normalDirection();
        Vec3 wallNormal = ClimbOrientation.normalizeHorizontal(currentContact.wallNormal());
        if (normalDirection == null || wallNormal.lengthSqr() < 1.0E-6D) {
            return null;
        }

        BlockPos outwardColumn = currentContact.wallBlock().relative(normalDirection);
        AABB playerBox = player.getBoundingBox();
        double headY = playerBox.maxY;
        int minBlockY = Mth.floor(headY + TRANSFER_MIN_HEAD_GAP) - 1;
        int maxBlockY = Mth.floor(headY + BACK_LEAP_MAX_HEAD_GAP) + 1;
        Target bestBackLeap = null;
        TransferTarget bestTransfer = null;
        double bestBackLeapScore = Double.POSITIVE_INFINITY;
        double bestTransferScore = Double.POSITIVE_INFINITY;
        int collisionSurfaceCount = 0;
        int matchingGapCount = 0;
        int extendedCeilingCount = 0;
        double nearestHeadGap = Double.NaN;

        for (int blockY = minBlockY; blockY <= maxBlockY; blockY++) {
            BlockPos blockPos = new BlockPos(outwardColumn.getX(), blockY, outwardColumn.getZ());
            BlockState state = player.level().getBlockState(blockPos);
            VoxelShape shape = state.getCollisionShape(player.level(), blockPos, CollisionContext.of(player));
            if (shape.isEmpty()) {
                continue;
            }

            for (AABB localBox : shape.toAabbs()) {
                collisionSurfaceCount++;
                AABB surfaceBox = localBox.move(blockPos.getX(), blockPos.getY(), blockPos.getZ());
                double headGap = surfaceBox.minY - headY;
                if (!Double.isFinite(nearestHeadGap)
                    || Math.abs(headGap - TRANSFER_PREFERRED_HEAD_GAP)
                        < Math.abs(nearestHeadGap - TRANSFER_PREFERRED_HEAD_GAP)) {
                    nearestHeadGap = headGap;
                }
                boolean inBackLeapRange = headGap >= BACK_LEAP_MIN_HEAD_GAP
                    && headGap <= BACK_LEAP_MAX_HEAD_GAP;
                boolean inTransferRange = headGap >= TRANSFER_MIN_HEAD_GAP
                    && headGap <= TRANSFER_MAX_HEAD_GAP;
                if (!inBackLeapRange && !inTransferRange) {
                    continue;
                }
                matchingGapCount++;

                CeilingExtension extension = findCeilingExtension(
                    player,
                    blockPos,
                    surfaceBox,
                    normalDirection
                );
                if (extension != null) {
                    extendedCeilingCount++;
                    if (!inTransferRange) {
                        continue;
                    }
                    TransferTarget transferTarget = transferTarget(
                        player,
                        blockPos,
                        surfaceBox,
                        headGap,
                        normalDirection,
                        wallNormal
                    );
                    if (transferTarget != null) {
                        double lateralShift = lateralDistance(player.position(), transferTarget.anchorPos(), normalDirection);
                        double score = Math.abs(headGap - TRANSFER_PREFERRED_HEAD_GAP) + lateralShift * 0.25D;
                        if (score < bestTransferScore) {
                            bestTransferScore = score;
                            bestTransfer = transferTarget;
                        }
                    }
                    continue;
                }

                if (!inBackLeapRange) {
                    continue;
                }

                Target backLeapTarget = backLeapTarget(player, blockPos, surfaceBox, normalDirection, wallNormal);
                if (backLeapTarget == null) {
                    continue;
                }

                double lateralShift = lateralDistance(player.position(), backLeapTarget.anchorPos(), normalDirection);
                double score = Math.abs(headGap - 0.75D) + lateralShift * 0.25D;
                if (score < bestBackLeapScore) {
                    bestBackLeapScore = score;
                    bestBackLeap = backLeapTarget;
                }
            }
        }

        if (bestTransfer != null) {
            return new TransitionTarget(null, bestTransfer);
        }
        if (bestBackLeap == null) {
            debugDetector(
                player,
                "overhead reject column={} headY={} scanY={}..{} surfaces={} matchingGap={} extended={} nearestGap={}",
                outwardColumn,
                headY,
                minBlockY,
                maxBlockY,
                collisionSurfaceCount,
                matchingGapCount,
                extendedCeilingCount,
                nearestHeadGap
            );
        }
        return bestBackLeap == null ? null : new TransitionTarget(bestBackLeap, null);
    }

    private static Target backLeapTarget(
        Player player,
        BlockPos blockPos,
        AABB surfaceBox,
        Direction normalDirection,
        Vec3 wallNormal
    ) {
        double targetY = player.getY()
            + EpicAscentAnimationConfig.BACK_LEAP_ROOT_VERTICAL_DISTANCE
            + EpicAscentAnimationConfig.BACK_LEAP_TARGET_HEIGHT_OFFSET;
        Vec3 targetPos = targetPosition(player, surfaceBox, normalDirection, targetY);
        if (targetPos == null || !isBodyClearAt(player, targetPos)) {
            return null;
        }

        WallContact targetContact = WallContactSolver.findForNormal(player, targetPos, wallNormal);
        if (targetContact == null || !targetContact.wallBlock().equals(blockPos)) {
            return null;
        }
        if (targetContact.wallNormal().dot(wallNormal) < 0.95D) {
            return null;
        }
        if (!isPathClear(player, player.position(), targetContact.anchorPos(), wallNormal)) {
            return null;
        }
        return new Target(targetContact);
    }

    private static TransferTarget transferTarget(
        Player player,
        BlockPos blockPos,
        AABB surfaceBox,
        double headGap,
        Direction normalDirection,
        Vec3 wallNormal
    ) {
        Vec3 wallRight = ClimbOrientation.wallRightAxis(wallNormal);
        Vec3 desiredPosition = player.position()
            .add(wallRight.scale(EpicAscentAnimationConfig.TRANSFER_TO_HANG_ROOT_SIDE_DISTANCE))
            .add(wallNormal.scale(EpicAscentAnimationConfig.TRANSFER_TO_HANG_ROOT_OUTWARD_DISTANCE))
            .add(0.0D, EpicAscentAnimationConfig.TRANSFER_TO_HANG_ROOT_VERTICAL_DISTANCE, 0.0D);
        CeilingContact contact = CeilingContactSolver.findAt(
            player,
            desiredPosition,
            surfaceBox.minY,
            headGap
        );
        if (contact == null) {
            debugDetector(
                player,
                "transfer reject=no_ceiling_contact block={} headGap={} desired={}",
                blockPos,
                headGap,
                desiredPosition
            );
            return null;
        }
        if (!isTransferPathClear(player, player.position(), contact.anchorPos())) {
            debugDetector(
                player,
                "transfer reject=blocked_path block={} headGap={} start={} anchor={}",
                blockPos,
                headGap,
                player.position(),
                contact.anchorPos()
            );
            return null;
        }
        debugDetector(
            player,
            "transfer accept block={} startGap={} targetClearance={} verticalCorrection={} start={} anchor={}",
            blockPos,
            headGap,
            contact.clearance(),
            contact.anchorPos().y - player.getY(),
            player.position(),
            contact.anchorPos()
        );
        return new TransferTarget(contact, wallNormal, normalDirection, headGap);
    }

    private static void debugDetector(Player player, String message, Object... args) {
        if (player instanceof ServerPlayer serverPlayer && ClimbDebug.ENABLED && player.tickCount % 5 == 0) {
            ClimbSystem.debugAction(serverPlayer, message, args);
        }
    }

    private static CeilingExtension findCeilingExtension(
        Player player,
        BlockPos firstBlock,
        AABB firstSurface,
        Direction outwardDirection
    ) {
        BlockPos nextBlock = firstBlock.relative(outwardDirection);
        BlockState state = player.level().getBlockState(nextBlock);
        VoxelShape shape = state.getCollisionShape(player.level(), nextBlock, CollisionContext.of(player));
        if (shape.isEmpty()) {
            debugDetector(
                player,
                "extension reject=empty first={} next={} direction={} state={}",
                firstBlock,
                nextBlock,
                outwardDirection,
                state
            );
            return null;
        }

        double nearestSurfaceDelta = Double.NaN;
        double widestLateralOverlap = 0.0D;
        for (AABB localBox : shape.toAabbs()) {
            AABB nextSurface = localBox.move(nextBlock.getX(), nextBlock.getY(), nextBlock.getZ());
            double surfaceDelta = Math.abs(nextSurface.minY - firstSurface.minY);
            double lateralOverlap = lateralOverlap(firstSurface, nextSurface, outwardDirection);
            if (!Double.isFinite(nearestSurfaceDelta) || surfaceDelta < nearestSurfaceDelta) {
                nearestSurfaceDelta = surfaceDelta;
            }
            widestLateralOverlap = Math.max(widestLateralOverlap, lateralOverlap);
            if (surfaceDelta > CEILING_SURFACE_STEP) {
                continue;
            }

            if (lateralOverlap >= MIN_CEILING_LATERAL_OVERLAP) {
                return new CeilingExtension(nextBlock.immutable(), nextSurface);
            }
        }
        debugDetector(
            player,
            "extension reject=no_matching_surface first={} next={} direction={} firstY={} nearestDelta={} widestOverlap={} requiredOverlap={}",
            firstBlock,
            nextBlock,
            outwardDirection,
            firstSurface.minY,
            nearestSurfaceDelta,
            widestLateralOverlap,
            MIN_CEILING_LATERAL_OVERLAP
        );
        return null;
    }

    private static double lateralOverlap(AABB firstSurface, AABB nextSurface, Direction outwardDirection) {
        double overlapMin = outwardDirection.getAxis() == Direction.Axis.X
            ? Math.max(firstSurface.minZ, nextSurface.minZ)
            : Math.max(firstSurface.minX, nextSurface.minX);
        double overlapMax = outwardDirection.getAxis() == Direction.Axis.X
            ? Math.min(firstSurface.maxZ, nextSurface.maxZ)
            : Math.min(firstSurface.maxX, nextSurface.maxX);
        return Math.max(0.0D, overlapMax - overlapMin);
    }

    private static Vec3 targetPosition(
        Player player,
        AABB surfaceBox,
        Direction normalDirection,
        double targetY
    ) {
        double halfWidth = player.getBbWidth() * 0.5D;
        double offset = halfWidth + WALL_GAP;
        double minCenter;
        double maxCenter;

        return switch (normalDirection) {
            case EAST, WEST -> {
                minCenter = surfaceBox.minZ + halfWidth + MIN_FACE_WIDTH_PADDING;
                maxCenter = surfaceBox.maxZ - halfWidth - MIN_FACE_WIDTH_PADDING;
                if (minCenter > maxCenter) {
                    yield null;
                }
                double targetZ = Mth.clamp(player.getZ(), minCenter, maxCenter);
                double targetX = normalDirection == Direction.EAST
                    ? surfaceBox.maxX + offset
                    : surfaceBox.minX - offset;
                yield new Vec3(targetX, targetY, targetZ);
            }
            case SOUTH, NORTH -> {
                minCenter = surfaceBox.minX + halfWidth + MIN_FACE_WIDTH_PADDING;
                maxCenter = surfaceBox.maxX - halfWidth - MIN_FACE_WIDTH_PADDING;
                if (minCenter > maxCenter) {
                    yield null;
                }
                double targetX = Mth.clamp(player.getX(), minCenter, maxCenter);
                double targetZ = normalDirection == Direction.SOUTH
                    ? surfaceBox.maxZ + offset
                    : surfaceBox.minZ - offset;
                yield new Vec3(targetX, targetY, targetZ);
            }
            default -> null;
        };
    }

    private static boolean isBodyClearAt(Player player, Vec3 position) {
        Vec3 movement = position.subtract(player.position());
        return player.level().noCollision(player, player.getBoundingBox().move(movement));
    }

    private static boolean isPathClear(Player player, Vec3 start, Vec3 end, Vec3 wallNormal) {
        Vec3 escape = new Vec3(end.x, start.y, end.z).add(wallNormal.scale(PATH_OVERSHOOT));
        Vec3 rise = new Vec3(escape.x, end.y, escape.z);
        return isSegmentClear(player, start, escape)
            && isSegmentClear(player, escape, rise)
            && isSegmentClear(player, rise, end);
    }

    private static boolean isSegmentClear(Player player, Vec3 start, Vec3 end) {
        for (int sample = 1; sample <= PATH_SAMPLES; sample++) {
            double progress = sample / (double) PATH_SAMPLES;
            Vec3 position = start.lerp(end, progress);
            if (!isBodyClearAt(player, position)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isTransferPathClear(Player player, Vec3 start, Vec3 end) {
        Vec3 midpoint = start.lerp(end, 0.5D).add(0.0D, TRANSFER_PATH_RISE, 0.0D);
        return isSegmentClear(player, start, midpoint) && isSegmentClear(player, midpoint, end);
    }

    private static double lateralDistance(Vec3 start, Vec3 end, Direction normalDirection) {
        return normalDirection.getAxis() == Direction.Axis.X
            ? Math.abs(end.z - start.z)
            : Math.abs(end.x - start.x);
    }

    public record Target(WallContact contact) {
        public Vec3 wallNormal() {
            return contact.wallNormal();
        }

        public Vec3 anchorPos() {
            return contact.anchorPos();
        }

        public BlockPos wallBlock() {
            return contact.wallBlock();
        }
    }

    public record TransferTarget(
        CeilingContact contact,
        Vec3 wallNormal,
        Direction outwardDirection,
        double startClearance
    ) {
        public Vec3 anchorPos() {
            return contact.anchorPos();
        }
    }

    public record TransitionTarget(Target backLeapTarget, TransferTarget transferTarget) {
    }

    private record CeilingExtension(BlockPos blockPos, AABB surfaceBox) {
    }
}
