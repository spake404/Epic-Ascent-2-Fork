package com.tijon.epicascent.climb2.movement;

import com.tijon.epicascent.climb2.*;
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

    public static boolean applyCeilingMove(
        ServerPlayer player,
        ClimbSession session,
        CeilingContact contact,
        double inputX,
        double inputY
    ) {
        Vec3 moveDirection = ClimbOrientation.ceilingInputWorldVector(player.getYRot(), inputX, inputY);
        boolean moving = moveDirection.lengthSqr() >= 1.0E-6D;
        CeilingContact targetContact = contact;

        if (moving) {
            Vec3 desiredPosition = player.position().add(moveDirection.scale(ClimbMovementProfile.CEILING_SPEED));
            CeilingContact candidate = CeilingContactSolver.findAt(
                player,
                desiredPosition,
                contact.surfaceY(),
                contact.clearance()
            );
            if (candidate != null) {
                targetContact = candidate;
                session.ceilingMoveDirection = moveDirection;
            } else {
                moving = false;
            }
        }

        session.updateCeilingContact(targetContact);
        Vec3 correction = targetContact.anchorPos().subtract(player.position());
        Vec3 horizontal = moving ? new Vec3(correction.x, 0.0D, correction.z) : Vec3.ZERO;
        if (horizontal.lengthSqr() < 1.0E-8D) {
            moving = false;
            horizontal = Vec3.ZERO;
        }
        if (horizontal.length() > ClimbMovementProfile.CEILING_SPEED) {
            horizontal = horizontal.normalize().scale(ClimbMovementProfile.CEILING_SPEED);
        }
        double vertical = Mth.clamp(
            correction.y,
            -ClimbMovementProfile.CEILING_CORRECTION_LIMIT,
            ClimbMovementProfile.CEILING_CORRECTION_LIMIT
        );
        applyVelocity(player, horizontal.add(0.0D, vertical, 0.0D));
        return moving;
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
