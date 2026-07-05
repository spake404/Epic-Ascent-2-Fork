package com.tijon.epicascent.climb2;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class ClimbMovementDriver {
    private ClimbMovementDriver() {
    }

    public static void applyWallMove(ServerPlayer player, ClimbSession session, WallContact contact, double inputX, double inputY) {
        Vec3 target = player.position();
        boolean moving = Math.abs(inputX) > 0.0D || Math.abs(inputY) > 0.0D;
        if (moving) {
            target = target.add(velocityForInput(inputX, inputY, contact.wallNormal()));
        }

        WallContact targetContact = WallContactSolver.findForNormal(player, target, contact.wallNormal());
        if (targetContact != null) {
            session.wallNormal = targetContact.wallNormal();
            target = targetContact.anchorPos();
        } else {
            target = contact.anchorPos();
        }

        session.anchorPos = target;
        Vec3 climbVelocity = velocityForInput(inputX, inputY, session.wallNormal)
            .add(normalDistanceCorrection(player.position(), target, session.wallNormal));
        applyVelocity(player, climbVelocity);
    }

    public static void applyMountCorrection(ServerPlayer player, ClimbSession session) {
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        ClimbSystem.faceWall(player, session.wallNormal);

        WallContact contact = WallContactSolver.findForNormal(player, session.mountTargetPos, session.wallNormal);
        Vec3 solvedTarget = contact == null ? session.mountTargetPos : contact.anchorPos();
        session.mountTargetPos = solvedTarget;
        session.anchorPos = solvedTarget;
        applyVelocity(player, velocityToward(player.position(), solvedTarget, ClimbMovementProfile.MOUNT_CORRECTION_LIMIT));
    }

    public static void applyVelocity(ServerPlayer player, Vec3 velocity) {
        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
    }

    private static Vec3 velocityForInput(double inputX, double inputY, Vec3 wallNormal) {
        double length = Math.max(1.0D, Math.sqrt(inputX * inputX + inputY * inputY));
        Vec3 wallRight = ClimbOrientation.wallRightAxis(wallNormal);
        return wallRight.scale((inputX / length) * ClimbMovementProfile.SIDE_SPEED)
            .add(0.0D, (inputY / length) * ClimbMovementProfile.CLIMB_SPEED, 0.0D);
    }

    private static Vec3 velocityToward(Vec3 current, Vec3 target, double limit) {
        Vec3 delta = target.subtract(current);
        return new Vec3(
            Mth.clamp(delta.x, -limit, limit),
            Mth.clamp(delta.y, -limit, limit),
            Mth.clamp(delta.z, -limit, limit)
        );
    }

    private static Vec3 normalDistanceCorrection(Vec3 current, Vec3 anchor, Vec3 wallNormal) {
        Vec3 normal = ClimbOrientation.normalizeHorizontal(wallNormal);
        if (anchor.lengthSqr() < 1.0E-6D || normal.lengthSqr() < 1.0E-6D) {
            return Vec3.ZERO;
        }

        double correction = Mth.clamp(
            anchor.subtract(current).dot(normal),
            -ClimbMovementProfile.WALL_CORRECTION_LIMIT,
            ClimbMovementProfile.WALL_CORRECTION_LIMIT
        );
        return normal.scale(correction);
    }

}
