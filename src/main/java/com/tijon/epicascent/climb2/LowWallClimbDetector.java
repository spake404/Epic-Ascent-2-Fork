package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class LowWallClimbDetector {
    private static final double LANDING_SUPPORT_INSET = 0.05D;
    private static final double WALL_SCAN_HEIGHT = 5.05D;
    private static final double CONNECTED_SHAPE_GAP = 0.06D;
    private static final double HEIGHT_EPSILON = 1.0E-4D;
    private static final double LANDING_FORWARD_DISTANCE = 0.80D;
    private static final double LANDING_Y_EPSILON = 0.002D;
    private static final double SUPPORT_PROBE_DEPTH = 0.08D;

    private LowWallClimbDetector() {
    }

    public static WallProfile classify(Player player, WallContact contact) {
        return player == null ? WallProfile.unknown() : classifyAt(player, contact, player.position());
    }

    public static WallProfile classifyAt(Player player, WallContact contact, Vec3 feetPosition) {
        if (player == null || contact == null || feetPosition == null) {
            return WallProfile.unknown();
        }

        AABB surfaceBox = contact.surfaceBox();
        if (surfaceBox == null) {
            return WallProfile.unknown();
        }

        double feetY = feetPosition.y;
        List<VerticalSpan> spans = collectCollisionSpans(player, contact, surfaceBox);
        double wallTopY = connectedWallTop(spans, surfaceBox);
        if (!Double.isFinite(wallTopY)) {
            return WallProfile.unknown();
        }

        double relativeHeight = wallTopY - feetY;
        int collisionLayers = Math.max(1, Mth.ceil(relativeHeight - HEIGHT_EPSILON));
        HeightClass heightClass = collisionLayers <= 1
            ? HeightClass.ONE_BLOCK
            : collisionLayers == 2 ? HeightClass.TWO_BLOCK : HeightClass.TALL;
        WallProfile profile = new WallProfile(heightClass, wallTopY, relativeHeight);
        logClassification(player, feetPosition, contact, surfaceBox, spans, profile, collisionLayers);
        return profile;
    }

    public static DirectLedgeEntry findLedgeEntry(
        Player player,
        WallContact mountContact,
        WallProfile profile
    ) {
        if (player == null
            || mountContact == null
            || profile == null
            || profile.heightClass() != HeightClass.TWO_BLOCK) {
            return null;
        }

        double entryY = profile.wallTopY() - EpicAscentAnimationConfig.LEDGE_CLIMB_ENTRY_BELOW_TOP;
        Vec3 rawEntryPos = new Vec3(mountContact.anchorPos().x, entryY, mountContact.anchorPos().z);
        if (!hasPlayerSpace(player, rawEntryPos)) {
            return null;
        }

        WallContact entryContact = WallContactSolver.findForNormal(
            player,
            rawEntryPos,
            mountContact.wallNormal()
        );
        if (entryContact == null
            || !sameWallColumn(mountContact, entryContact)
            || !LedgeDetector.canStartClimbUp(player, rawEntryPos, entryContact)) {
            return null;
        }

        Vec3 alignedEntryPos = new Vec3(entryContact.anchorPos().x, entryY, entryContact.anchorPos().z);
        if (!hasPlayerSpace(player, alignedEntryPos)
            || !hasLandingSpace(player, alignedEntryPos, entryContact, profile.wallTopY())) {
            return null;
        }

        return new DirectLedgeEntry(alignedEntryPos, entryContact);
    }

    private static List<VerticalSpan> collectCollisionSpans(
        Player player,
        WallContact contact,
        AABB surfaceBox
    ) {
        Level level = player.level();
        List<VerticalSpan> spans = new ArrayList<>();
        BlockPos wallBlock = contact.wallBlock();
        int minY = wallBlock.getY() - 1;
        int maxY = wallBlock.getY() + Mth.ceil(WALL_SCAN_HEIGHT);

        for (int y = minY; y <= maxY; y++) {
            BlockPos pos = new BlockPos(wallBlock.getX(), y, wallBlock.getZ());
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                continue;
            }

            for (AABB localBox : shape.toAabbs()) {
                AABB worldBox = localBox.move(pos.getX(), pos.getY(), pos.getZ());
                if (matchesSurfaceColumn(contact.directionToWall(), surfaceBox, worldBox)) {
                    spans.add(new VerticalSpan(pos.immutable(), worldBox));
                }
            }
        }

        spans.sort(Comparator.comparingDouble(VerticalSpan::minY));
        return spans;
    }

    private static boolean sameWallColumn(WallContact first, WallContact second) {
        return first.wallBlock().getX() == second.wallBlock().getX()
            && first.wallBlock().getZ() == second.wallBlock().getZ();
    }

    private static boolean matchesSurfaceColumn(Direction directionToWall, AABB surfaceBox, AABB candidateBox) {
        double xOverlap = Math.min(surfaceBox.maxX, candidateBox.maxX)
            - Math.max(surfaceBox.minX, candidateBox.minX);
        double zOverlap = Math.min(surfaceBox.maxZ, candidateBox.maxZ)
            - Math.max(surfaceBox.minZ, candidateBox.minZ);
        boolean faceAligned = switch (directionToWall) {
            case EAST -> Math.abs(candidateBox.minX - surfaceBox.minX) <= CONNECTED_SHAPE_GAP;
            case WEST -> Math.abs(candidateBox.maxX - surfaceBox.maxX) <= CONNECTED_SHAPE_GAP;
            case SOUTH -> Math.abs(candidateBox.minZ - surfaceBox.minZ) <= CONNECTED_SHAPE_GAP;
            case NORTH -> Math.abs(candidateBox.maxZ - surfaceBox.maxZ) <= CONNECTED_SHAPE_GAP;
            default -> false;
        };
        return faceAligned && xOverlap > HEIGHT_EPSILON && zOverlap > HEIGHT_EPSILON;
    }

    private static double connectedWallTop(List<VerticalSpan> spans, AABB surfaceBox) {
        double connectedTop = surfaceBox.maxY;

        boolean extended;
        do {
            extended = false;
            for (VerticalSpan span : spans) {
                if (span.minY() <= connectedTop + CONNECTED_SHAPE_GAP
                    && span.maxY() > connectedTop + HEIGHT_EPSILON) {
                    connectedTop = span.maxY();
                    extended = true;
                }
            }
        } while (extended);

        return connectedTop;
    }

    private static boolean hasPlayerSpace(Player player, Vec3 position) {
        Vec3 movement = position.subtract(player.position());
        return player.level().noCollision(player, player.getBoundingBox().move(movement));
    }

    private static void logClassification(
        Player player,
        Vec3 feetPosition,
        WallContact contact,
        AABB surfaceBox,
        List<VerticalSpan> spans,
        WallProfile profile,
        int collisionLayers
    ) {
        if (!ClimbDebug.ENABLED || player.tickCount % 5 != 0) {
            return;
        }

        StringBuilder spanDetails = new StringBuilder();
        for (VerticalSpan span : spans) {
            if (!spanDetails.isEmpty()) {
                spanDetails.append(';');
            }
            AABB box = span.box();
            spanDetails
                .append(span.blockPos())
                .append(" y=")
                .append(box.minY)
                .append("..")
                .append(box.maxY)
                .append(" x=")
                .append(box.minX)
                .append("..")
                .append(box.maxX)
                .append(" z=")
                .append(box.minZ)
                .append("..")
                .append(box.maxZ);
        }

        TijonsEpicAscentMod.LOGGER.debug(
            "[epicascent:low_wall_debug] stage=classify player={} tick={} pos={} feetPosition={} delta={} onGround={} horizontalCollision={} playerYaw={} bodyYaw={} directionToWall={} wallBlock={} contactDistance={} contactIntent={} anchor={} surfaceBox={} wallTopY={} relativeHeight={} collisionLayers={} class={} spans=[{}]",
            player.getName().getString(),
            player.tickCount,
            player.position(),
            feetPosition,
            player.getDeltaMovement(),
            player.onGround(),
            player.horizontalCollision,
            player.getYRot(),
            player.yBodyRot,
            contact.directionToWall(),
            contact.wallBlock(),
            contact.distance(),
            contact.intentDot(),
            contact.anchorPos(),
            surfaceBox,
            profile.wallTopY(),
            profile.relativeHeight(),
            collisionLayers,
            profile.heightClass(),
            spanDetails
        );
    }

    private static boolean hasLandingSpace(
        Player player,
        Vec3 entryPos,
        WallContact contact,
        double wallTopY
    ) {
        Vec3 towardWall = ClimbOrientation.directionVector(contact.directionToWall());
        if (towardWall.lengthSqr() < 1.0E-6D) {
            return false;
        }

        Vec3 landingPos = entryPos
            .add(towardWall.scale(LANDING_FORWARD_DISTANCE))
            .with(Direction.Axis.Y, wallTopY + LANDING_Y_EPSILON);
        Vec3 landingMovement = landingPos.subtract(player.position());
        AABB landingBox = player.getBoundingBox().move(landingMovement);
        if (!player.level().noCollision(player, landingBox)) {
            return false;
        }

        AABB supportProbe = new AABB(
            landingBox.minX + LANDING_SUPPORT_INSET,
            wallTopY - SUPPORT_PROBE_DEPTH,
            landingBox.minZ + LANDING_SUPPORT_INSET,
            landingBox.maxX - LANDING_SUPPORT_INSET,
            wallTopY + LANDING_Y_EPSILON,
            landingBox.maxZ - LANDING_SUPPORT_INSET
        );
        return player.level().getBlockCollisions(player, supportProbe).iterator().hasNext();
    }

    public enum HeightClass {
        ONE_BLOCK,
        TWO_BLOCK,
        TALL,
        UNKNOWN
    }

    public record WallProfile(HeightClass heightClass, double wallTopY, double relativeHeight) {
        private static WallProfile unknown() {
            return new WallProfile(HeightClass.UNKNOWN, Double.NaN, Double.NaN);
        }
    }

    public record DirectLedgeEntry(Vec3 position, WallContact contact) {
    }

    private record VerticalSpan(BlockPos blockPos, AABB box) {
        private double minY() {
            return box.minY;
        }

        private double maxY() {
            return box.maxY;
        }
    }
}
