package com.tijon.epicascent.climb2;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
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

    public static boolean applyStepMove(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        StepMovePlan plan = planStepMove(player, session, action);
        if (plan == null) {
            return false;
        }

        applyStepDelta(player, session, action, plan.delta(), plan.targetContact(), true, true);
        return true;
    }

    public static boolean beginSmoothStepMove(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        StepMovePlan plan = planStepMove(player, session, action);
        if (plan == null) {
            return false;
        }

        session.wallNormal = plan.targetContact().wallNormal();
        session.anchorPos = plan.targetContact().anchorPos();
        session.eventSmoothDelta = plan.delta();
        session.eventSmoothTicksRemaining = Math.max(1, ClimbMovementProfile.EVENT_STEP_MOVE_TICKS);
        ClimbSystem.debugStep(player, "beginSmoothStepMove action={} delta={} ticks={} targetContactNormal={} targetAnchor={}",
            action,
            session.eventSmoothDelta,
            session.eventSmoothTicksRemaining,
            plan.targetContact().wallNormal(),
            plan.targetContact().anchorPos()
        );
        return true;
    }

    public static boolean tickSmoothStepMove(ServerPlayer player, ClimbSession session) {
        if (session.eventSmoothTicksRemaining <= 0 || session.eventSmoothDelta.lengthSqr() < 1.0E-8D) {
            session.eventSmoothDelta = Vec3.ZERO;
            session.eventSmoothTicksRemaining = 0;
            return false;
        }

        Vec3 frameDelta = session.eventSmoothDelta.scale(1.0D / session.eventSmoothTicksRemaining);
        session.eventSmoothDelta = session.eventSmoothDelta.subtract(frameDelta);
        session.eventSmoothTicksRemaining--;
        applyStepDelta(player, session, session.eventStepAction, frameDelta, null, false, true);
        if (session.eventSmoothTicksRemaining <= 0) {
            session.eventSmoothDelta = Vec3.ZERO;
        }
        return true;
    }

    public static void cancelSmoothStepMove(ClimbSession session) {
        session.eventSmoothDelta = Vec3.ZERO;
        session.eventSmoothTicksRemaining = 0;
        session.eventMoveWindowActive = false;
        session.eventMoveWindowAction = ClimbActionType.NONE;
        session.eventMoveAppliedFraction = 0.0F;
        session.eventMoveLastCallbackTick = 0;
    }

    public static boolean beginEventWindowStepMove(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        StepMovePlan plan = planStepMove(player, session, action);
        if (plan == null) {
            return false;
        }

        session.wallNormal = plan.targetContact().wallNormal();
        session.anchorPos = plan.targetContact().anchorPos();
        session.eventSmoothDelta = plan.delta();
        session.eventMoveWindowActive = true;
        session.eventMoveWindowAction = action;
        session.eventMoveAppliedFraction = 0.0F;
        session.eventMoveLastCallbackTick = player.tickCount;
        ClimbSystem.debugStep(player, "event window begin action={} delta={} targetContactNormal={} targetAnchor={}",
            action,
            session.eventSmoothDelta,
            plan.targetContact().wallNormal(),
            plan.targetContact().anchorPos()
        );
        return true;
    }

    public static boolean applyEventWindowStepMove(
        ServerPlayer player,
        ClimbSession session,
        ClimbActionType action,
        float targetFraction
    ) {
        if (!session.eventMoveWindowActive || session.eventMoveWindowAction != action) {
            return false;
        }

        float clamped = Mth.clamp(targetFraction, 0.0F, 1.0F);
        float frameFraction = clamped - session.eventMoveAppliedFraction;
        if (frameFraction <= 0.0001F) {
            return true;
        }

        Vec3 frameDelta = session.eventSmoothDelta.scale(frameFraction);
        session.eventMoveAppliedFraction = clamped;
        session.eventMoveLastCallbackTick = player.tickCount;
        applyStepDelta(player, session, action, frameDelta, null, false, clamped >= 0.999F);
        if (clamped >= 0.999F) {
            session.eventMoveWindowActive = false;
            session.eventMoveWindowAction = ClimbActionType.NONE;
            session.eventMoveAppliedFraction = 0.0F;
            session.eventSmoothDelta = Vec3.ZERO;
        }
        return true;
    }

    private static StepMovePlan planStepMove(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        if (action == null || !action.isStepMove()) {
            ClimbSystem.debugStep(player, "applyStepMove invalid action={}", action);
            return null;
        }

        WallContact contact = WallTransitionSolver.resolveStableContact(player, session);
        if (contact == null) {
            ClimbSystem.debugStep(player, "applyStepMove no_current_contact pos={} wallNormal={} anchor={} input=({}, {})",
                player.position(),
                session.wallNormal,
                session.anchorPos,
                session.inputX,
                session.inputY
            );
            return null;
        }

        Vec3 wallNormal = contact.wallNormal();
        Vec3 step = stepVector(action.stepInputX(), action.stepInputY(), wallNormal);
        Vec3 targetPos = player.position().add(step);
        WallContact targetContact = WallContactSolver.findForNormal(player, targetPos, wallNormal);
        boolean usedBestContact = false;
        if (targetContact == null) {
            targetContact = WallContactSolver.findBestContact(
                player,
                targetPos,
                wallNormal,
                (float) action.stepInputX(),
                (float) action.stepInputY()
            );
            usedBestContact = targetContact != null;
        }
        if (targetContact == null) {
            ClimbSystem.debugStep(player, "applyStepMove no_target_contact action={} pos={} targetPos={} step={} currentContactNormal={} currentAnchor={}",
                action,
                player.position(),
                targetPos,
                step,
                wallNormal,
                contact.anchorPos()
            );
            return null;
        }

        Vec3 correction = normalDistanceCorrection(player.position().add(step), targetContact.anchorPos(), targetContact.wallNormal());
        ClimbSystem.debugStep(player, "applyStepMove moving action={} pos={} targetPos={} step={} correction={} targetContactNormal={} targetAnchor={} usedBestContact={}",
            action,
            player.position(),
            targetPos,
            step,
            correction,
            targetContact.wallNormal(),
            targetContact.anchorPos(),
            usedBestContact
        );
        return new StepMovePlan(step.add(correction), targetContact);
    }

    private static void applyStepDelta(
        ServerPlayer player,
        ClimbSession session,
        ClimbActionType action,
        Vec3 delta,
        WallContact targetContact,
        boolean updateContact,
        boolean syncClient
    ) {
        if (updateContact && targetContact != null) {
            session.wallNormal = targetContact.wallNormal();
            session.anchorPos = targetContact.anchorPos();
        }

        player.move(MoverType.SELF, delta);
        if (syncClient) {
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        ClimbSystem.faceWall(player, session.wallNormal);
    }

    public static void applyVelocity(ServerPlayer player, Vec3 velocity) {
        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
    }

    private static Vec3 stepVector(double inputX, double inputY, Vec3 wallNormal) {
        double length = Math.max(1.0D, Math.sqrt(inputX * inputX + inputY * inputY));
        Vec3 wallRight = ClimbOrientation.wallRightAxis(wallNormal);
        return wallRight.scale((inputX / length) * ClimbMovementProfile.STEP_SIDE_DISTANCE)
            .add(0.0D, (inputY / length) * ClimbMovementProfile.STEP_VERTICAL_DISTANCE, 0.0D);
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

    private record StepMovePlan(Vec3 delta, WallContact targetContact) {
    }

}
