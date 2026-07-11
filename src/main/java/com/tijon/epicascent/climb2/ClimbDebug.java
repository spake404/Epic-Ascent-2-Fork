package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import net.minecraft.world.phys.Vec3;

public final class ClimbDebug {
    public static final boolean ENABLED = Boolean.getBoolean("epicascent.climb.debug");

    private ClimbDebug() {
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
        TijonsEpicAscentMod.LOGGER.info(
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
        boolean ledgeHangIdle,
        Vec3 wallNormal,
        Vec3 anchor
    ) {
        TijonsEpicAscentMod.LOGGER.info(
            "[epicascent:ledge_drop_debug] client state_change source={} tick={} pos={} mode={} state={} ledgeHangIdle={} wallNormal={} anchor={}",
            source,
            tick,
            position,
            mode,
            state,
            ledgeHangIdle,
            wallNormal,
            anchor
        );
    }
}
