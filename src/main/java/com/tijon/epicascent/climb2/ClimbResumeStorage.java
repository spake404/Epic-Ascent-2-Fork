package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.climb2.movement.ClimbMovementDriver;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ClimbResumeStorage {
    private static final String ROOT_KEY = "EpicAscentClimbResume";
    private static final String DIMENSION_KEY = "Dimension";
    private static final String WALL_NORMAL_KEY = "WallNormal";
    private static final String ANCHOR_KEY = "Anchor";
    private static final String LEDGE_HANG_IDLE_KEY = "LedgeHangIdle";
    private static final String REVERSE_IDLE_KEY = "ReverseIdle";
    private static final double NORMAL_MATCH_DOT = 0.9D;
    private static final double MAX_ANCHOR_DRIFT_SQR = 1.0D;

    private ClimbResumeStorage() {
    }

    public static void capture(ServerPlayer player, ClimbSession session) {
        ResumeSnapshot snapshot = snapshotFor(player, session);
        if (snapshot == null) {
            clear(player);
            return;
        }

        CompoundTag resumeTag = new CompoundTag();
        resumeTag.putString(DIMENSION_KEY, snapshot.dimension());
        resumeTag.put(WALL_NORMAL_KEY, writeVec3(snapshot.wallNormal()));
        resumeTag.put(ANCHOR_KEY, writeVec3(snapshot.anchorPos()));
        resumeTag.putBoolean(LEDGE_HANG_IDLE_KEY, snapshot.ledgeHangIdle());
        resumeTag.putBoolean(REVERSE_IDLE_KEY, snapshot.reverseIdle());
        player.getPersistentData().put(ROOT_KEY, resumeTag);

        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb_resume] captured player={} dimension={} anchor={} normal={} ledgeHangIdle={} reverseIdle={}",
                player.getGameProfile().getName(),
                snapshot.dimension(),
                snapshot.anchorPos(),
                snapshot.wallNormal(),
                snapshot.ledgeHangIdle(),
                snapshot.reverseIdle()
            );
        }
    }

    public static boolean restoreOrRepair(ServerPlayer player, ClimbSession session) {
        if (!ClimbSystem.canClimb(player)) {
            clear(player);
            return false;
        }

        CompoundTag persistentData = player.getPersistentData();
        if (persistentData.contains(ROOT_KEY, Tag.TAG_COMPOUND)) {
            ResumeSnapshot snapshot = readSnapshot(persistentData.getCompound(ROOT_KEY));
            clear(player);
            if (snapshot != null && restoreSnapshot(player, session, snapshot)) {
                return true;
            }
            releaseLegacyNoGravity(player);
            return false;
        }

        if (!player.isNoGravity()) {
            return false;
        }

        WallContact legacyContact = WallContactSolver.findBestContact(
            player,
            player.position(),
            Vec3.ZERO,
            0.0F,
            0.0F
        );
        if (legacyContact != null && isValidResumeWall(player, legacyContact, legacyContact.anchorPos())) {
            return applyRestore(player, session, legacyContact, false, false);
        }

        releaseLegacyNoGravity(player);
        return false;
    }

    public static void clear(ServerPlayer player) {
        player.getPersistentData().remove(ROOT_KEY);
    }

    private static ResumeSnapshot snapshotFor(ServerPlayer player, ClimbSession session) {
        if (session == null || !session.isClimbControlled()) {
            return null;
        }

        Vec3 wallNormal = session.wallNormal;
        Vec3 anchorPos = session.anchorPos;
        boolean ledgeHangIdle = session.ledgeHangIdle;
        boolean reverseIdle = session.wallTransferIdleReverse;

        if (session.isActionMode()) {
            ClimbActionType action = session.action.type;
            if (!action.returnsToWall()) {
                return null;
            }

            if (action == ClimbActionType.WALL_TRANSFER_LEFT
                || action == ClimbActionType.WALL_TRANSFER_RIGHT) {
                wallNormal = session.action.wallTransferTargetNormal;
                anchorPos = session.action.wallTransferTargetAnchor;
                reverseIdle = action == ClimbActionType.WALL_TRANSFER_LEFT;
            }
            if (action == ClimbActionType.BACK_LEAP) {
                wallNormal = session.action.backLeapTargetNormal;
                anchorPos = session.action.backLeapTargetAnchor;
            }
            if (action == ClimbActionType.LEDGE_DROP_DOWN
                || action == ClimbActionType.LEDGE_DROP_IDLE_BRIDGE) {
                ledgeHangIdle = true;
            }
        }

        if (!isFinite(wallNormal)
            || wallNormal.lengthSqr() < 1.0E-6D
            || !isFinite(anchorPos)) {
            return null;
        }

        return new ResumeSnapshot(
            player.level().dimension().location().toString(),
            wallNormal,
            anchorPos,
            ledgeHangIdle,
            reverseIdle
        );
    }

    private static ResumeSnapshot readSnapshot(CompoundTag tag) {
        if (!tag.contains(DIMENSION_KEY, Tag.TAG_STRING)
            || !tag.contains(WALL_NORMAL_KEY, Tag.TAG_COMPOUND)
            || !tag.contains(ANCHOR_KEY, Tag.TAG_COMPOUND)) {
            return null;
        }

        Vec3 wallNormal = readVec3(tag.getCompound(WALL_NORMAL_KEY));
        Vec3 anchorPos = readVec3(tag.getCompound(ANCHOR_KEY));
        if (!isFinite(wallNormal)
            || wallNormal.lengthSqr() < 1.0E-6D
            || !isFinite(anchorPos)) {
            return null;
        }

        return new ResumeSnapshot(
            tag.getString(DIMENSION_KEY),
            wallNormal,
            anchorPos,
            tag.getBoolean(LEDGE_HANG_IDLE_KEY),
            tag.getBoolean(REVERSE_IDLE_KEY)
        );
    }

    private static boolean restoreSnapshot(
        ServerPlayer player,
        ClimbSession session,
        ResumeSnapshot snapshot
    ) {
        if (!player.level().dimension().location().toString().equals(snapshot.dimension())) {
            return false;
        }

        WallContact contact = WallContactSolver.findForNormal(
            player,
            snapshot.anchorPos(),
            snapshot.wallNormal()
        );
        if (contact == null
            || contact.anchorPos().distanceToSqr(snapshot.anchorPos()) > MAX_ANCHOR_DRIFT_SQR) {
            return false;
        }

        Vec3 expectedNormal = ClimbOrientation.normalizeHorizontal(snapshot.wallNormal());
        Vec3 resolvedNormal = ClimbOrientation.normalizeHorizontal(contact.wallNormal());
        if (expectedNormal.lengthSqr() < 1.0E-6D
            || resolvedNormal.lengthSqr() < 1.0E-6D
            || expectedNormal.dot(resolvedNormal) < NORMAL_MATCH_DOT
            || !isValidResumeWall(player, contact, contact.anchorPos())) {
            return false;
        }

        return applyRestore(
            player,
            session,
            contact,
            snapshot.ledgeHangIdle(),
            snapshot.reverseIdle()
        );
    }

    private static boolean isValidResumeWall(ServerPlayer player, WallContact contact, Vec3 targetPos) {
        LowWallClimbDetector.HeightClass heightClass = LowWallClimbDetector
            .classifyAt(player, contact, targetPos)
            .heightClass();
        if (heightClass == LowWallClimbDetector.HeightClass.ONE_BLOCK
            || heightClass == LowWallClimbDetector.HeightClass.UNKNOWN) {
            return false;
        }

        Vec3 movement = targetPos.subtract(player.position());
        AABB targetBox = player.getBoundingBox().move(movement);
        return player.level().noCollision(player, targetBox);
    }

    private static boolean applyRestore(
        ServerPlayer player,
        ClimbSession session,
        WallContact contact,
        boolean ledgeHangIdle,
        boolean reverseIdle
    ) {
        Vec3 targetPos = contact.anchorPos();
        session.beginWall(ClimbState.WALL_IDLE);
        session.wallNormal = contact.wallNormal();
        session.anchorPos = targetPos;
        session.ledgeHangIdle = ledgeHangIdle;
        session.wallTransferIdleReverse = reverseIdle;
        session.previousFreeY = targetPos.y;

        if (player.position().distanceToSqr(targetPos) > 1.0E-6D) {
            player.connection.teleport(
                targetPos.x,
                targetPos.y,
                targetPos.z,
                player.getYRot(),
                player.getXRot()
            );
        }
        player.setOnGround(false);
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
        ClimbSystem.faceWall(player, contact.wallNormal(), true);

        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb_resume] restored player={} anchor={} normal={} ledgeHangIdle={} reverseIdle={}",
                player.getGameProfile().getName(),
                targetPos,
                contact.wallNormal(),
                ledgeHangIdle,
                reverseIdle
            );
        }
        return true;
    }

    private static void releaseLegacyNoGravity(ServerPlayer player) {
        player.setNoGravity(false);
        player.fallDistance = 0.0F;
    }

    private static CompoundTag writeVec3(Vec3 value) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("X", value.x);
        tag.putDouble("Y", value.y);
        tag.putDouble("Z", value.z);
        return tag;
    }

    private static Vec3 readVec3(CompoundTag tag) {
        return new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
    }

    private static boolean isFinite(Vec3 value) {
        return value != null
            && Double.isFinite(value.x)
            && Double.isFinite(value.y)
            && Double.isFinite(value.z);
    }

    private record ResumeSnapshot(
        String dimension,
        Vec3 wallNormal,
        Vec3 anchorPos,
        boolean ledgeHangIdle,
        boolean reverseIdle
    ) {
    }
}
