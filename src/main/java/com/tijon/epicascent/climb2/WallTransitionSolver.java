package com.tijon.epicascent.climb2;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class WallTransitionSolver {
    private static final int WALL_SWITCH_CONFIRM_TICKS = 3;
    private static final double REVERSE_NORMAL_DOT = -0.25D;

    private WallTransitionSolver() {
    }

    public static WallContact resolveStableContact(ServerPlayer player, ClimbSession session) {
        WallContact current = WallContactSolver.findForNormal(player, player.position(), session.wallNormal);
        if (current != null) {
            session.candidateWallNormal = Vec3.ZERO;
            session.candidateWallTicks = 0;
            return current;
        }

        WallContact candidate = WallContactSolver.findBestContact(
            player,
            player.position(),
            session.wallNormal,
            session.inputX,
            session.inputY
        );
        if (candidate == null || candidate.wallNormal().lengthSqr() < 1.0E-6D) {
            return null;
        }

        if (session.wallNormal.lengthSqr() > 1.0E-6D
            && candidate.wallNormal().normalize().dot(session.wallNormal.normalize()) < REVERSE_NORMAL_DOT) {
            return null;
        }

        if (candidate.wallNormal().distanceToSqr(session.candidateWallNormal) < 1.0E-6D) {
            session.candidateWallTicks++;
        } else {
            session.candidateWallNormal = candidate.wallNormal();
            session.candidateWallTicks = 1;
        }

        return session.candidateWallTicks >= WALL_SWITCH_CONFIRM_TICKS ? candidate : null;
    }
}
