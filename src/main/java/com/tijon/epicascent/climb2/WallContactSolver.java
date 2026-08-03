package com.tijon.epicascent.climb2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WallContactSolver {
    private static final double MODEL_GAP = 0.20D;
    private static final double CONTACT_SEARCH_DISTANCE = 0.55D;
    private static final double MOUNT_CONTACT_SEARCH_DISTANCE = 0.24D;
    private static final double PROBE_INFLATE = 0.035D;
    private static final double MAX_PENETRATION = 0.18D;
    private static final double MOUNT_MIN_VIEW_DOT = 0.7071067811865476D;
    private static final double MOUNT_MIN_INPUT_DOT = 0.60D;
    private static final double MOUNT_MIN_FACE_OVERLAP = 0.20D;
    private static final double MOUNT_DISTANCE_WEIGHT = 900.0D;
    private static final double MOUNT_VIEW_WEIGHT = 180.0D;
    private static final double MOUNT_INPUT_WEIGHT = 120.0D;

    private WallContactSolver() {
    }

    public static WallContact findMountContact(Player player, float inputX, float inputY, float cameraYaw) {
        Vec3 playerPos = player.position();
        Vec3 viewFacing = ClimbOrientation.inputWorldVector(cameraYaw, 0.0D, 1.0D);
        Vec3 movementIntent = ClimbOrientation.inputWorldVector(cameraYaw, inputX, inputY);
        boolean hasViewFacing = viewFacing.lengthSqr() >= 1.0E-6D;
        boolean hasMovementIntent = movementIntent.lengthSqr() >= 1.0E-6D;
        if (!hasViewFacing || !hasMovementIntent) {
            return null;
        }

        WallContact best = null;
        for (Direction directionToWall : Direction.Plane.HORIZONTAL) {
            Vec3 directionVector = ClimbOrientation.directionVector(directionToWall);
            double viewDot = viewFacing.dot(directionVector);
            double inputDot = movementIntent.dot(directionVector);
            if (viewDot < MOUNT_MIN_VIEW_DOT || inputDot < MOUNT_MIN_INPUT_DOT) {
                continue;
            }

            WallContact candidate = probeDirection(
                player,
                playerPos,
                directionToWall,
                null,
                movementIntent,
                viewFacing,
                MOUNT_CONTACT_SEARCH_DISTANCE,
                MOUNT_MIN_FACE_OVERLAP
            );
            if (candidate == null) {
                continue;
            }

            double distanceScore = MOUNT_CONTACT_SEARCH_DISTANCE - Math.max(0.0D, candidate.distance());
            double penetrationScore = Math.max(0.0D, -candidate.distance());
            double score = 100.0D
                + distanceScore * MOUNT_DISTANCE_WEIGHT
                + penetrationScore * 600.0D
                + viewDot * MOUNT_VIEW_WEIGHT
                + inputDot * MOUNT_INPUT_WEIGHT;
            if (player.horizontalCollision) {
                score += 25.0D;
            }

            WallContact mountCandidate = new WallContact(
                candidate.directionToWall(),
                candidate.anchorPos(),
                candidate.wallBlock(),
                candidate.surfaceBox(),
                candidate.distance(),
                inputDot,
                score
            );
            if (best == null || mountCandidate.score() > best.score()) {
                best = mountCandidate;
            }
        }

        return best;
    }

    public static WallContact findBestContact(
        Player player,
        Vec3 basePos,
        Vec3 preferredNormal,
        float inputX,
        float inputY
    ) {
        Direction preferredDirectionToWall = ClimbOrientation.directionToWall(preferredNormal);
        Vec3 wanted = ClimbOrientation.inputWorldVector(player.getYRot(), inputX, inputY);
        Vec3 look = ClimbOrientation.inputWorldVector(player.getYRot(), 0.0D, 1.0D);

        WallContact best = null;
        for (Direction directionToWall : Direction.Plane.HORIZONTAL) {
            WallContact candidate = probeDirection(
                player,
                basePos,
                directionToWall,
                preferredDirectionToWall,
                wanted,
                look
            );
            if (candidate != null && (best == null || candidate.score() > best.score())) {
                best = candidate;
            }
        }

        return best;
    }

    public static WallContact findForNormal(Player player, Vec3 basePos, Vec3 wallNormal) {
        Direction directionToWall = ClimbOrientation.directionToWall(wallNormal);
        if (directionToWall == null) {
            return null;
        }

        Vec3 look = ClimbOrientation.inputWorldVector(player.getYRot(), 0.0D, 1.0D);
        return probeDirection(player, basePos, directionToWall, directionToWall, Vec3.ZERO, look);
    }

    private static WallContact probeDirection(
        Player player,
        Vec3 basePos,
        Direction directionToWall,
        Direction preferredDirectionToWall,
        Vec3 wanted,
        Vec3 look
    ) {
        return probeDirection(player, basePos, directionToWall, preferredDirectionToWall, wanted, look, CONTACT_SEARCH_DISTANCE);
    }

    private static WallContact probeDirection(
        Player player,
        Vec3 basePos,
        Direction directionToWall,
        Direction preferredDirectionToWall,
        Vec3 wanted,
        Vec3 look,
        double searchDistance
    ) {
        return probeDirection(
            player,
            basePos,
            directionToWall,
            preferredDirectionToWall,
            wanted,
            look,
            searchDistance,
            0.0D
        );
    }

    private static WallContact probeDirection(
        Player player,
        Vec3 basePos,
        Direction directionToWall,
        Direction preferredDirectionToWall,
        Vec3 wanted,
        Vec3 look,
        double searchDistance,
        double minimumFaceOverlap
    ) {
        Vec3 directionVector = ClimbOrientation.directionVector(directionToWall);
        AABB bodyBox = bodyBoxAt(player, basePos);
        AABB sweepBox = sweptProbeBox(bodyBox, directionVector.scale(searchDistance));

        Level level = player.level();
        int minX = Mth.floor(sweepBox.minX);
        int minY = Mth.floor(sweepBox.minY);
        int minZ = Mth.floor(sweepBox.minZ);
        int maxX = Mth.floor(sweepBox.maxX);
        int maxY = Mth.floor(sweepBox.maxY);
        int maxZ = Mth.floor(sweepBox.maxZ);

        SurfaceHit bestHit = null;
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                continue;
            }

            for (AABB localBox : shape.toAabbs()) {
                AABB worldBox = localBox.move(pos.getX(), pos.getY(), pos.getZ());
                if (!worldBox.intersects(sweepBox)) {
                    continue;
                }

                SurfaceHit hit = surfaceHit(
                    directionToWall,
                    bodyBox,
                    basePos,
                    worldBox,
                    pos.immutable(),
                    searchDistance,
                    minimumFaceOverlap
                );
                if (hit == null) {
                    continue;
                }

                if (bestHit == null || hit.sortDistance() < bestHit.sortDistance()) {
                    bestHit = hit;
                }
            }
        }

        if (bestHit == null) {
            return null;
        }

        double intentDot = wanted.lengthSqr() < 1.0E-6D ? 0.0D : wanted.dot(directionVector);
        double lookDot = look.lengthSqr() < 1.0E-6D ? 0.0D : look.dot(directionVector);
        double distanceScore = Math.max(0.0D, searchDistance - Math.max(0.0D, bestHit.distance()));
        double score = 100.0D
            + distanceScore * 60.0D
            + intentDot * 220.0D
            + lookDot * 35.0D;

        if (directionToWall == preferredDirectionToWall) {
            score += 600.0D;
        }
        if (player.horizontalCollision) {
            score += 25.0D;
        }

        return new WallContact(
            directionToWall,
            bestHit.anchorPos(),
            bestHit.wallBlock(),
            bestHit.surfaceBox(),
            bestHit.distance(),
            intentDot,
            score
        );
    }

    private static SurfaceHit surfaceHit(
        Direction directionToWall,
        AABB bodyBox,
        Vec3 basePos,
        AABB wallBox,
        BlockPos wallBlock,
        double searchDistance,
        double minimumFaceOverlap
    ) {
        double halfWidth = bodyBox.getXsize() * 0.5D;
        double offset = halfWidth + MODEL_GAP;
        double distance;
        Vec3 anchor;

        switch (directionToWall) {
            case EAST -> {
                distance = wallBox.minX - bodyBox.maxX;
                anchor = new Vec3(wallBox.minX - offset, basePos.y, basePos.z);
            }
            case WEST -> {
                distance = bodyBox.minX - wallBox.maxX;
                anchor = new Vec3(wallBox.maxX + offset, basePos.y, basePos.z);
            }
            case SOUTH -> {
                distance = wallBox.minZ - bodyBox.maxZ;
                anchor = new Vec3(basePos.x, basePos.y, wallBox.minZ - offset);
            }
            case NORTH -> {
                distance = bodyBox.minZ - wallBox.maxZ;
                anchor = new Vec3(basePos.x, basePos.y, wallBox.maxZ + offset);
            }
            default -> {
                return null;
            }
        }

        if (distance < -MAX_PENETRATION || distance > searchDistance + PROBE_INFLATE) {
            return null;
        }
        if (minimumFaceOverlap > 0.0D && faceOverlap(directionToWall, bodyBox, wallBox) < minimumFaceOverlap) {
            return null;
        }

        return new SurfaceHit(anchor, wallBlock, wallBox, distance);
    }

    private static double faceOverlap(Direction directionToWall, AABB bodyBox, AABB wallBox) {
        return switch (directionToWall) {
            case EAST, WEST -> axisOverlap(bodyBox.minZ, bodyBox.maxZ, wallBox.minZ, wallBox.maxZ);
            case NORTH, SOUTH -> axisOverlap(bodyBox.minX, bodyBox.maxX, wallBox.minX, wallBox.maxX);
            default -> 0.0D;
        };
    }

    private static double axisOverlap(double firstMin, double firstMax, double secondMin, double secondMax) {
        return Math.max(0.0D, Math.min(firstMax, secondMax) - Math.max(firstMin, secondMin));
    }

    private static AABB bodyBoxAt(Player player, Vec3 basePos) {
        Vec3 delta = basePos.subtract(player.position());
        AABB moved = player.getBoundingBox().move(delta);
        return new AABB(
            moved.minX,
            moved.minY + 0.15D,
            moved.minZ,
            moved.maxX,
            moved.maxY - 0.15D,
            moved.maxZ
        );
    }

    private static AABB sweptProbeBox(AABB bodyBox, Vec3 step) {
        AABB inflated = bodyBox.inflate(PROBE_INFLATE, 0.0D, PROBE_INFLATE);
        return new AABB(
            Math.min(inflated.minX, inflated.minX + step.x),
            Math.min(inflated.minY, inflated.minY + step.y),
            Math.min(inflated.minZ, inflated.minZ + step.z),
            Math.max(inflated.maxX, inflated.maxX + step.x),
            Math.max(inflated.maxY, inflated.maxY + step.y),
            Math.max(inflated.maxZ, inflated.maxZ + step.z)
        );
    }

    private record SurfaceHit(Vec3 anchorPos, BlockPos wallBlock, AABB surfaceBox, double distance) {
        double sortDistance() {
            return Math.abs(Math.max(0.0D, distance));
        }
    }
}
