package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.server.level.ServerPlayer;

public final class ClimbStateMachine {
    private ClimbStateMachine() {
    }

    public static void transition(ServerPlayer player, ClimbSession session, ClimbState next, String reason) {
        if (session == null || next == null || session.state == next) {
            return;
        }

        ClimbState previous = session.state;
        session.mode = switch (next) {
            case NONE -> ClimbMode.NONE;
            case CEILING_IDLE, CEILING_MOVE -> ClimbMode.CEILING;
            default -> ClimbMode.WALL;
        };
        session.state = next;
        session.stateTicks = 0;
        session.lostWallTicks = 0;

        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] {} {} -> {} ({})",
                player.getGameProfile().getName(),
                previous,
                next,
                reason
            );
        }
    }
}
