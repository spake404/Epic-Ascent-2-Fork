package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.compat.EpicFightCompat;
import com.tijon.epicascent.skill.EpicAscentSkills;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.skill.SkillContainer;

public final class ClimbSystem {
    private static final int LOST_WALL_GRACE_TICKS = 4;
    private static final double INPUT_DEADZONE = 0.15D;
    private static final double MOUNT_INPUT_DEADZONE = 0.25D;
    private static final double MOUNT_INPUT_DOT = 0.35D;

    private ClimbSystem() {
    }

    static void tickMode(ServerPlayer serverPlayer, ClimbSession session) {
        switch (session.mode) {
            case NONE -> tickNone(serverPlayer, session);
            case WALL -> tickWall(serverPlayer, session);
            case ACTION -> tickAction(serverPlayer, session);
        }
    }

    public static void toggleLeapCurve(ServerPlayer player) {
        ClimbSession session = ClimbRuntime.session(player);
        session.leapCurveMode = session.leapCurveMode.next();
        player.displayClientMessage(
            Component.literal("Wall leap curve: " + session.leapCurveMode.displayName()),
            true
        );
    }

    public static void toggleMovementMode(ServerPlayer player) {
        ClimbSession session = ClimbRuntime.session(player);
        session.movementMode = session.movementMode.next();
        resetEventStep(session);
        debugStep(player, "movement mode changed mode={} pos={} wallNormal={} anchor={}",
            session.movementMode,
            player.position(),
            session.wallNormal,
            session.anchorPos
        );
        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (container != null) {
            ClimbRuntime.syncAll(container, session);
        }
        player.displayClientMessage(
            Component.literal("Wall climb movement: " + session.movementMode.displayName()),
            true
        );
    }

    public static void requestDrop(ServerPlayer player, float inputY, boolean shiftDown) {
        if (shiftDown) {
            requestAction(player, ClimbActionType.DROP_DOWN);
        }
    }

    public static boolean requestAction(ServerPlayer player, ClimbActionType action) {
        if (player == null || action == null || action == ClimbActionType.NONE) {
            return false;
        }

        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (!EpicFightCompat.isEpicFightLoaded() || container == null || !canClimb(player)) {
            return false;
        }

        ClimbSession session = ClimbRuntime.session(player);
        session.clearInputIfExpired(player.tickCount);
        if (!canStartAction(session, action)) {
            debugStep(player, "request blocked action={} mode={} state={} activeAction={} input=({}, {})",
                action,
                session.mode,
                session.state,
                session.action.type,
                session.inputX,
                session.inputY
            );
            return false;
        }
        if (!ClimbStaminaRuntime.consumeAction(container, action)) {
            debugStep(player, "request no_stamina action={}", action);
            return false;
        }

        debugStep(player, "request start action={} mode={} state={} input=({}, {}) wallNormal={} anchor={}",
            action,
            session.mode,
            session.state,
            session.inputX,
            session.inputY,
            session.wallNormal,
            session.anchorPos
        );
        ClimbActionRuntime.start(player, session, action);
        ClimbRuntime.syncAll(container, session);
        return true;
    }

    public static void onAnimationActionBegin(ServerPlayer player, ClimbActionType action) {
        if (player == null || action == null || action == ClimbActionType.NONE) {
            return;
        }

        ClimbActionRuntime.onAnimationBegin(player, ClimbRuntime.session(player), action);
    }

    public static void onAnimationActionTick(ServerPlayer player, ClimbActionType action, float prevElapsed, float elapsed) {
        if (player == null || action == null) {
            return;
        }

        ClimbActionRuntime.onAnimationTick(player, ClimbRuntime.session(player), action, prevElapsed, elapsed);
    }

    public static void onLeapWallDistanceBegin(ServerPlayer player) {
        if (player == null) {
            return;
        }

        ClimbActionRuntime.applyLeapWallDistanceOnBegin(player, ClimbRuntime.session(player));
    }

    public static void onLeapAnimationMove(
        ServerPlayer player,
        float prevElapsed,
        float elapsed,
        float moveStart,
        float moveEnd,
        float startSpeed,
        float endSpeed,
        float wallStickSpeed
    ) {
        if (player == null) {
            return;
        }

        ClimbActionRuntime.onLeapMovementEvent(
            player,
            ClimbRuntime.session(player),
            prevElapsed,
            elapsed,
            moveStart,
            moveEnd,
            startSpeed,
            endSpeed,
            wallStickSpeed
        );
    }

    public static void onAnimationActionEnd(ServerPlayer player, ClimbActionType action) {
        if (player == null || action == null || action == ClimbActionType.NONE) {
            return;
        }

        ClimbSession session = ClimbRuntime.session(player);
        if (!ClimbActionRuntime.onAnimationEnd(player, session, action)) {
            return;
        }

        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (container != null) {
            ClimbRuntime.syncAll(container, session);
        }
    }

    public static void onStepMove(ServerPlayer player, ClimbActionType action) {
        if (player == null || action == null || !action.isStepMove()) {
            return;
        }

        ClimbSession session = ClimbRuntime.session(player);
        if (!session.isActionMode() || session.action.type != action) {
            debugStep(player, "step ignored mismatch eventAction={} mode={} state={} activeAction={} moved={}",
                action,
                session.mode,
                session.state,
                session.action.type,
                session.action.stepMoved
            );
            return;
        }
        if (session.action.stepMoved) {
            debugStep(player, "step ignored duplicate action={} age={} pos={}",
                action,
                player.tickCount - session.action.startedTick,
                player.position()
            );
            return;
        }

        session.action.stepMoved = true;
        if (!ClimbMovementDriver.applyStepMove(player, session, action)) {
            debugStep(player, "step failed action={} pos={} wallNormal={} anchor={}",
                action,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
            ClimbActionRuntime.finish(player, session, false);
        } else {
            debugStep(player, "step moved action={} pos={} wallNormal={} anchor={}",
                action,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
        }
    }

    public static void onEventContinuousAnimationMove(
        ServerPlayer player,
        ClimbActionType action,
        float prevElapsed,
        float elapsed,
        float moveStart,
        float moveEnd
    ) {
        if (player == null || action == null || !action.isStepMove()) {
            return;
        }

        ClimbSession session = ClimbRuntime.session(player);
        if (session.mode != ClimbMode.WALL || session.movementMode != ClimbMovementMode.EVENT_CONTINUOUS) {
            return;
        }

        double inputX = deadzone(session.inputX);
        double inputY = deadzone(session.inputY);
        ClimbActionType inputAction = stepActionForInput(inputX, inputY);
        if (inputAction != action) {
            resetEventStep(session);
            return;
        }

        float fraction = eventWindowFraction(prevElapsed, elapsed, moveStart, moveEnd);
        boolean newWindow = !session.eventMoveWindowActive
            || session.eventMoveWindowAction != action
            || elapsed < prevElapsed
            || fraction + 0.001F < session.eventMoveAppliedFraction;

        if (newWindow) {
            SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
            if (container == null || !ClimbStaminaRuntime.consumeAction(container, action)) {
                debugStep(player, "event window no_stamina action={}", action);
                resetEventStep(session);
                return;
            }
            if (!ClimbMovementDriver.beginEventWindowStepMove(player, session, action)) {
                debugStep(player, "event window begin failed action={} pos={} wallNormal={} anchor={}",
                    action,
                    player.position(),
                    session.wallNormal,
                    session.anchorPos
                );
                resetEventStep(session);
                return;
            }
        }

        ClimbMovementDriver.applyEventWindowStepMove(player, session, action, fraction);
        debugStep(player, "event window move action={} prevElapsed={} elapsed={} window={}-{} fraction={} pos={} wallNormal={} anchor={}",
            action,
            prevElapsed,
            elapsed,
            moveStart,
            moveEnd,
            fraction,
            player.position(),
            session.wallNormal,
            session.anchorPos
        );
    }

    public static void onEventContinuousAnimationTrigger(ServerPlayer player, ClimbActionType action) {
        if (player == null || action == null || !action.isStepMove()) {
            return;
        }

        ClimbSession session = ClimbRuntime.session(player);
        if (session.mode != ClimbMode.WALL || session.movementMode != ClimbMovementMode.EVENT_CONTINUOUS) {
            return;
        }
        if (session.eventSmoothTicksRemaining > 0) {
            return;
        }

        double inputX = deadzone(session.inputX);
        double inputY = deadzone(session.inputY);
        ClimbActionType inputAction = stepActionForInput(inputX, inputY);
        if (inputAction != action) {
            resetEventStep(session);
            return;
        }

        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (container == null || !ClimbStaminaRuntime.consumeAction(container, action)) {
            debugStep(player, "event trigger no_stamina action={}", action);
            resetEventStep(session);
            return;
        }

        if (!ClimbMovementDriver.beginSmoothStepMove(player, session, action)) {
            debugStep(player, "event trigger begin failed action={} pos={} wallNormal={} anchor={}",
                action,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
            resetEventStep(session);
            return;
        }

        session.eventStepAction = action;
        debugStep(player, "event trigger start action={} ticks={} pos={} wallNormal={} anchor={}",
            action,
            session.eventSmoothTicksRemaining,
            player.position(),
            session.wallNormal,
            session.anchorPos
        );
    }

    private static boolean canStartAction(ClimbSession session, ClimbActionType action) {
        if (session.mode != ClimbMode.WALL || session.action.isActive()) {
            return false;
        }

        return switch (action) {
            case WALL_MOUNT -> false;
            case LEAP_UP, DROP_DOWN -> session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE;
            case STEP_UP, STEP_DOWN, STEP_LEFT, STEP_RIGHT,
                STEP_UP_LEFT, STEP_UP_RIGHT, STEP_DOWN_LEFT, STEP_DOWN_RIGHT ->
                session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE;
            case WALL_DISMOUNT, LEDGE_CLIMB_UP -> true;
            case LEDGE_DROP_DOWN -> false;
            case NONE -> false;
        };
    }

    private static void tickNone(ServerPlayer player, ClimbSession session) {
        WallContact contact = WallContactSolver.findMountContact(player);
        if (contact == null || !wantsMount(player, session, contact)) {
            return;
        }

        session.beginWall(ClimbState.WALL_MOUNT);
        session.wallNormal = contact.wallNormal();
        session.mountStartPos = player.position();
        session.mountTargetPos = contact.anchorPos();
        session.anchorPos = session.mountTargetPos;
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        ClimbMovementDriver.applyMountCorrection(player, session);
        faceWall(player, contact.wallNormal());
        ClimbActionRuntime.start(player, session, ClimbActionType.WALL_MOUNT);
    }

    private static void tickWall(ServerPlayer player, ClimbSession session) {
        if (session.state == ClimbState.WALL_MOUNT) {
            tickMountCorrection(player, session);
            return;
        }

        WallContact refreshedContact = WallTransitionSolver.resolveStableContact(player, session);
        if (refreshedContact == null) {
            session.lostWallTicks++;
            if (session.lostWallTicks > LOST_WALL_GRACE_TICKS) {
                ClimbActionRuntime.start(player, session, ClimbActionType.DROP_DOWN);
            }
            return;
        }

        session.lostWallTicks = 0;
        session.wallNormal = refreshedContact.wallNormal();
        session.anchorPos = refreshedContact.anchorPos();
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        faceWall(player, refreshedContact.wallNormal());

        double inputX = deadzone(session.inputX);
        double inputY = deadzone(session.inputY);
        if (inputY < 0.0D && hasGroundBelow(player)) {
            requestAction(player, ClimbActionType.WALL_DISMOUNT);
            return;
        }
        if (inputY > 0.0D && LedgeDetector.canStartClimbUp(player, refreshedContact)) {
            requestAction(player, ClimbActionType.LEDGE_CLIMB_UP);
            return;
        }

        boolean moving = Math.abs(inputX) > 0.0D || Math.abs(inputY) > 0.0D;
        if (moving && session.state != ClimbState.WALL_MOVE) {
            ClimbStateMachine.transition(player, session, ClimbState.WALL_MOVE, "input");
        } else if (!moving && session.state != ClimbState.WALL_IDLE) {
            ClimbStateMachine.transition(player, session, ClimbState.WALL_IDLE, "no_input");
        }

        if (session.movementMode == ClimbMovementMode.EVENT_CONTINUOUS) {
            tickEventContinuousMove(player, session, inputX, inputY, moving);
            return;
        }

        ClimbMovementDriver.applyWallMove(player, session, refreshedContact, inputX, inputY);
    }

    private static void tickEventContinuousMove(
        ServerPlayer player,
        ClimbSession session,
        double inputX,
        double inputY,
        boolean moving
    ) {
        ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
        if (!moving) {
            resetEventStep(session);
            return;
        }

        ClimbActionType action = stepActionForInput(inputX, inputY);
        if (!action.isStepMove()) {
            resetEventStep(session);
            return;
        }

        if (session.eventStepAction != ClimbActionType.NONE && session.eventStepAction != action) {
            resetEventStep(session);
            return;
        }

        session.eventStepAction = action;
    }

    private static void resetEventStep(ClimbSession session) {
        session.eventStepAction = ClimbActionType.NONE;
        session.nextEventStepTick = 0;
        ClimbMovementDriver.cancelSmoothStepMove(session);
    }

    private static void tickMountCorrection(ServerPlayer player, ClimbSession session) {
        ClimbMovementDriver.applyMountCorrection(player, session);
    }

    private static void tickAction(ServerPlayer player, ClimbSession session) {
        ClimbActionRuntime.tick(player, session);
    }

    static void reset(ServerPlayer player, ClimbSession session) {
        player.setNoGravity(false);
        ClimbActionRuntime.releaseModelYaw(player);
        session.resetRuntime();
    }

    static boolean canClimb(ServerPlayer player) {
        return player.isAlive()
            && !player.isSpectator()
            && !player.isPassenger()
            && !player.isFallFlying()
            && !player.isInWaterOrBubble()
            && !player.getAbilities().flying;
    }

    private static boolean wantsMount(ServerPlayer player, ClimbSession session, WallContact contact) {
        if (contact == null) {
            return false;
        }

        if (Math.abs(session.inputX) + Math.abs(session.inputY) < MOUNT_INPUT_DEADZONE) {
            return false;
        }

        Vec3 wanted = ClimbOrientation.inputWorldVector(player.getYRot(), session.inputX, session.inputY);
        Vec3 directionToWall = ClimbOrientation.directionVector(contact.directionToWall());
        return wanted.lengthSqr() > 1.0E-6D
            && directionToWall.lengthSqr() > 1.0E-6D
            && wanted.dot(directionToWall) > MOUNT_INPUT_DOT;
    }

    private static double deadzone(double value) {
        return Math.abs(value) < INPUT_DEADZONE ? 0.0D : value;
    }

    private static boolean hasGroundBelow(ServerPlayer player) {
        if (player.onGround()) {
            return true;
        }

        AABB belowFeet = player.getBoundingBox()
            .move(0.0D, -0.08D, 0.0D)
            .inflate(-0.03D, 0.0D, -0.03D);
        return player.level().getBlockCollisions(player, belowFeet).iterator().hasNext();
    }

    private static ClimbActionType stepActionForInput(double inputX, double inputY) {
        double x = deadzone(inputX);
        double y = deadzone(inputY);

        if (y > 0.0D && x < 0.0D) return ClimbActionType.STEP_UP_LEFT;
        if (y > 0.0D && x > 0.0D) return ClimbActionType.STEP_UP_RIGHT;
        if (y < 0.0D && x < 0.0D) return ClimbActionType.STEP_DOWN_LEFT;
        if (y < 0.0D && x > 0.0D) return ClimbActionType.STEP_DOWN_RIGHT;
        if (y > 0.0D) return ClimbActionType.STEP_UP;
        if (y < 0.0D) return ClimbActionType.STEP_DOWN;
        if (x < 0.0D) return ClimbActionType.STEP_LEFT;
        if (x > 0.0D) return ClimbActionType.STEP_RIGHT;
        return ClimbActionType.NONE;
    }

    private static float eventWindowFraction(float prevElapsed, float elapsed, float moveStart, float moveEnd) {
        float frameStep = Math.max(0.0F, elapsed - prevElapsed);
        float sampleElapsed = Math.min(elapsed + frameStep, moveEnd);
        float duration = Math.max(0.001F, moveEnd - moveStart);
        return Mth.clamp((sampleElapsed - moveStart) / duration, 0.0F, 1.0F);
    }

    static void faceWall(ServerPlayer player, Vec3 wallNormal) {
        ClimbActionRuntime.onWallFacingTick(player, wallNormal);
    }

    static void debugStep(ServerPlayer player, String message, Object... args) {
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2:step] player={} " + message, prependPlayerName(player, args));
        }
    }

    private static Object[] prependPlayerName(ServerPlayer player, Object[] args) {
        Object[] values = new Object[args.length + 1];
        values[0] = player == null ? "<null>" : player.getGameProfile().getName();
        System.arraycopy(args, 0, values, 1, args.length);
        return values;
    }
}
