package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClimbDebug {
    public static final boolean ENABLED = Boolean.getBoolean("epicascent.climb.debug");
    public static final boolean LEAP_ENABLED = ENABLED || Boolean.getBoolean("epicascent.climb.leap_debug");
    private static final int LEAP_RETURN_WALL_DEBUG_TICKS = 12;
    private static final Map<UUID, Integer> LEAP_RETURN_WALL_WINDOWS = new ConcurrentHashMap<>();

    private ClimbDebug() {
    }

    public static void logLeapServer(
        String stage,
        ServerPlayer player,
        ClimbSession session,
        float previousElapsed,
        float elapsed
    ) {
        if (!LEAP_ENABLED || player == null || session == null) {
            return;
        }

        Vec3 actionWallNormal = session.action.wallNormal;
        Vec3 actionAnchor = session.action.anchorPos;
        Vec3 leapTarget = session.action.leapTargetPos;
        TijonsEpicAscentMod.LOGGER.info(
            "[epicascent:leap_debug] side=server stage={} player={} tick={} pos={} delta={} noGravity={} mode={} state={} action={} actionAge={} previousElapsed={} elapsed={} wallNormal={} anchor={} normalOffset={} actionWallNormal={} actionAnchor={} actionNormalOffset={} leapTarget={} targetDistance={} leapToLedge={} leapToLedgeTime={}",
            stage,
            player.getGameProfile().getName(),
            player.tickCount,
            player.position(),
            player.getDeltaMovement(),
            player.isNoGravity(),
            session.mode,
            session.state,
            session.action.type,
            session.action.isActive() ? player.tickCount - session.action.startedTick : -1,
            previousElapsed,
            elapsed,
            session.wallNormal,
            session.anchorPos,
            normalOffset(player.position(), session.anchorPos, session.wallNormal),
            actionWallNormal,
            actionAnchor,
            normalOffset(player.position(), actionAnchor, actionWallNormal),
            leapTarget,
            leapTarget.lengthSqr() < 1.0E-6D ? Double.NaN : player.position().distanceTo(leapTarget),
            session.action.leapToLedge,
            session.action.leapToLedgeTime
        );
    }

    public static void logLeapClientState(
        String stage,
        int tick,
        Vec3 position,
        Vec3 deltaMovement,
        ClimbMode previousMode,
        ClimbState previousState,
        ClimbActionType previousAction,
        ClimbMode mode,
        ClimbState state,
        ClimbActionType action,
        Vec3 wallNormal,
        Vec3 anchor
    ) {
        if (!LEAP_ENABLED) {
            return;
        }

        TijonsEpicAscentMod.LOGGER.info(
            "[epicascent:leap_debug] side=client stage={} tick={} pos={} delta={} previousMode={} previousState={} previousAction={} mode={} state={} action={} wallNormal={} anchor={} normalOffset={}",
            stage,
            tick,
            position,
            deltaMovement,
            previousMode,
            previousState,
            previousAction,
            mode,
            state,
            action,
            wallNormal,
            anchor,
            normalOffset(position, anchor, wallNormal)
        );
    }

    public static void logLeapClientMotion(
        String stage,
        int tick,
        Vec3 position,
        Vec3 deltaMovement,
        ClimbMode mode,
        ClimbState state,
        ClimbActionType action,
        boolean inaction,
        float inputX,
        float inputY,
        String selectedMotion,
        Vec3 wallNormal,
        Vec3 anchor
    ) {
        if (!LEAP_ENABLED) {
            return;
        }

        TijonsEpicAscentMod.LOGGER.info(
            "[epicascent:leap_debug] side=client stage={} tick={} pos={} delta={} mode={} state={} action={} inaction={} input=({}, {}) selectedMotion={} wallNormal={} anchor={} normalOffset={}",
            stage,
            tick,
            position,
            deltaMovement,
            mode,
            state,
            action,
            inaction,
            inputX,
            inputY,
            selectedMotion,
            wallNormal,
            anchor,
            normalOffset(position, anchor, wallNormal)
        );
    }

    public static void beginLeapReturnWallWindow(ServerPlayer player) {
        if (LEAP_ENABLED && player != null) {
            LEAP_RETURN_WALL_WINDOWS.put(player.getUUID(), LEAP_RETURN_WALL_DEBUG_TICKS);
        }
    }

    public static boolean isLeapReturnWallWindowActive(ServerPlayer player) {
        return LEAP_ENABLED && player != null && LEAP_RETURN_WALL_WINDOWS.containsKey(player.getUUID());
    }

    public static void advanceLeapReturnWallWindow(ServerPlayer player) {
        if (!LEAP_ENABLED || player == null) {
            return;
        }

        LEAP_RETURN_WALL_WINDOWS.computeIfPresent(player.getUUID(), (playerId, remainingTicks) ->
            remainingTicks <= 1 ? null : remainingTicks - 1
        );
    }

    public static void clearLeapReturnWallWindow(ServerPlayer player) {
        if (player != null) {
            LEAP_RETURN_WALL_WINDOWS.remove(player.getUUID());
        }
    }

    private static double normalOffset(Vec3 position, Vec3 anchor, Vec3 wallNormal) {
        Vec3 normal = ClimbOrientation.normalizeHorizontal(wallNormal);
        if (position == null || anchor == null || anchor.lengthSqr() < 1.0E-6D || normal.lengthSqr() < 1.0E-6D) {
            return Double.NaN;
        }
        return anchor.subtract(position).dot(normal);
    }

    public static void logLedgeDropStage(String stage, ServerPlayer player, ClimbSession session) {
        if (!ENABLED) {
            return;
        }

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        TijonsEpicAscentMod.LOGGER.debug(
            "[epicascent:ledge_drop_debug] stage={} side=server player={} tick={} pos={} playerYaw={} headYaw={} modelYaw={} mode={} state={} action={} pending={} startTick={} wallNormal={} anchor={}",
            stage,
            player.getGameProfile().getName(),
            player.tickCount,
            player.position(),
            player.getYRot(),
            player.getYHeadRot(),
            patch == null ? Float.NaN : patch.getYRot(),
            session.mode,
            session.state,
            session.action.type,
            session.ledgeDropPending,
            session.ledgeDropStartTick,
            session.wallNormal,
            session.anchorPos
        );
    }

    public static void logLedgeDropServerSync(
        String playerName,
        int tick,
        Vec3 position,
        ClimbMode mode,
        ClimbState state,
        ClimbActionType action,
        boolean ledgeHangIdle,
        Vec3 wallNormal,
        Vec3 anchor
    ) {
        if (!ENABLED) {
            return;
        }

        TijonsEpicAscentMod.LOGGER.debug(
            "[epicascent:ledge_drop_debug] server sync player={} tick={} pos={} mode={} state={} action={} ledgeHangIdle={} wallNormal={} anchor={}",
            playerName,
            tick,
            position,
            mode,
            state,
            action,
            ledgeHangIdle,
            wallNormal,
            anchor
        );
    }

    public static void logLedgeDropClientStateChange(
        String source,
        int tick,
        Vec3 position,
        ClimbMode mode,
        ClimbState state,
        ClimbActionType action,
        boolean ledgeHangIdle,
        Vec3 wallNormal,
        Vec3 anchor,
        float playerYaw,
        float headYaw,
        float modelYaw
    ) {
        if (!ENABLED) {
            return;
        }

        TijonsEpicAscentMod.LOGGER.debug(
            "[epicascent:ledge_drop_debug] client state_change source={} tick={} pos={} playerYaw={} headYaw={} modelYaw={} mode={} state={} action={} ledgeHangIdle={} wallNormal={} anchor={}",
            source,
            tick,
            position,
            playerYaw,
            headYaw,
            modelYaw,
            mode,
            state,
            action,
            ledgeHangIdle,
            wallNormal,
            anchor
        );
    }
}
