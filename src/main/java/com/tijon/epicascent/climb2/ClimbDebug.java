package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

public final class ClimbDebug {
    public static final boolean ENABLED = Boolean.getBoolean("epicascent.climb.debug");

    private ClimbDebug() {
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
