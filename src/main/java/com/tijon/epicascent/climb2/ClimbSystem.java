package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.action.ClimbActionRuntime;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.climb2.action.ClimbActions;
import com.tijon.epicascent.climb2.movement.ClimbMovementDriver;
import com.tijon.epicascent.skill.EpicAscentSkills;
import com.tijon.epicascent.skill.WallClimbSkill;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.skill.SkillContainer;

public final class ClimbSystem {
    private static final int LOST_WALL_GRACE_TICKS = 4;
    private static final double INPUT_DEADZONE = 0.15D;
    private static final double WALL_TRANSFER_INPUT_THRESHOLD = -0.65D;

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
        if (container == null || !canClimb(player)) {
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
        if (!WallClimbSkill.consumeActionStamina(container, action)) {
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

    private static boolean requestWallTransferLeft(ServerPlayer player, ClimbSession session, WallContact target) {
        if (target == null || !canStartAction(session, ClimbActionType.WALL_TRANSFER_LEFT)) {
            return false;
        }

        ClimbActionRuntime.startWallTransferLeft(player, session, target);
        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (container != null) {
            ClimbRuntime.syncAll(container, session);
        }
        return true;
    }

    private static boolean requestWallTransferRight(ServerPlayer player, ClimbSession session, WallContact target) {
        if (target == null || !canStartAction(session, ClimbActionType.WALL_TRANSFER_RIGHT)) {
            return false;
        }

        ClimbActionRuntime.startWallTransferRight(player, session, target);
        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (container != null) {
            ClimbRuntime.syncAll(container, session);
        }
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
        ClimbActions.StepMove.onStepMove(player, action);
    }

    private static boolean canStartAction(ClimbSession session, ClimbActionType action) {
        if (session.mode != ClimbMode.WALL || session.action.isActive()) {
            return false;
        }

        return switch (action) {
            case WALL_MOUNT -> false;
            case WALL_TRANSFER_LEFT, WALL_TRANSFER_RIGHT ->
                session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE;
            case LEAP_UP, DROP_DOWN -> session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE;
            case STEP_UP, STEP_DOWN, STEP_LEFT, STEP_RIGHT,
                STEP_UP_LEFT, STEP_UP_RIGHT, STEP_DOWN_LEFT, STEP_DOWN_RIGHT ->
                session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE;
            case WALL_DISMOUNT, LEDGE_CLIMB_UP -> true;
            case WALL_MOUNT_IDLE_BRIDGE, WALL_TRANSFER_IDLE_BRIDGE, WALL_TRANSFER_RIGHT_IDLE_BRIDGE,
                LEDGE_DROP_DOWN, LEDGE_DROP_IDLE_BRIDGE -> false;
            case NONE -> false;
        };
    }

    private static void tickNone(ServerPlayer player, ClimbSession session) {
        double previousY = session.previousFreeY;
        session.previousFreeY = player.getY();
        if (session.lowWallJumpCandidate && player.tickCount > session.lowWallJumpExpiresAtTick) {
            session.clearLowWallJumpCandidate();
        }

        if (ClimbActions.LedgeDrop.tickHold(player, session)) {
            return;
        }

        ClimbActions.WallMount.tryStart(player, session, previousY);
    }

    private static void tickWall(ServerPlayer player, ClimbSession session) {
        WallContact refreshedContact = WallTransitionSolver.resolveStableContact(player, session);
        if (refreshedContact == null) {
            if (ClimbDebug.isLeapReturnWallWindowActive(player)) {
                ClimbDebug.logLeapServer("post_return_wall_no_contact", player, session, Float.NaN, Float.NaN);
                ClimbDebug.advanceLeapReturnWallWindow(player);
            }
            session.lostWallTicks++;
            if (session.lostWallTicks > LOST_WALL_GRACE_TICKS) {
                ClimbActionRuntime.start(player, session, ClimbActionType.DROP_DOWN);
            }
            return;
        }

        Vec3 previousWallNormal = session.wallNormal;
        session.lostWallTicks = 0;
        session.wallNormal = refreshedContact.wallNormal();
        session.anchorPos = refreshedContact.anchorPos();
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        faceWall(
            player,
            refreshedContact.wallNormal(),
            previousWallNormal.distanceToSqr(refreshedContact.wallNormal()) > 1.0E-6D
        );

        double inputX = deadzone(session.inputX);
        double inputY = deadzone(session.inputY);
        if (inputX <= WALL_TRANSFER_INPUT_THRESHOLD) {
            WallContact transferTarget = WallCornerTransferSolver.findLeftInnerCorner(player, session);
            if (requestWallTransferLeft(player, session, transferTarget)) {
                return;
            }
        }
        if (inputX >= -WALL_TRANSFER_INPUT_THRESHOLD) {
            WallContact transferTarget = WallCornerTransferSolver.findRightInnerCorner(player, session);
            if (requestWallTransferRight(player, session, transferTarget)) {
                return;
            }
        }
        if (inputY < 0.0D && ClimbGroundSupportDetector.hasSupport(player, refreshedContact.wallNormal())) {
            requestAction(player, ClimbActionType.WALL_DISMOUNT);
            return;
        }
        if (inputY > 0.0D && LedgeDetector.canStartClimbUp(player, refreshedContact)) {
            requestAction(player, ClimbActionType.LEDGE_CLIMB_UP);
            return;
        }

        boolean moving = Math.abs(inputX) > 0.0D || Math.abs(inputY) > 0.0D;
        if (moving) {
            session.ledgeHangIdle = false;
            session.wallTransferIdleReverse = false;
        }
        if (moving && session.state != ClimbState.WALL_MOVE) {
            ClimbStateMachine.transition(player, session, ClimbState.WALL_MOVE, "input");
        } else if (!moving && session.state != ClimbState.WALL_IDLE) {
            ClimbStateMachine.transition(player, session, ClimbState.WALL_IDLE, "no_input");
        }

        ClimbMovementDriver.applyWallMove(player, session, refreshedContact, inputX, inputY);
        if (ClimbDebug.isLeapReturnWallWindowActive(player)) {
            ClimbDebug.logLeapServer("post_return_wall_tick", player, session, Float.NaN, Float.NaN);
            ClimbDebug.advanceLeapReturnWallWindow(player);
        }
    }

    private static void tickAction(ServerPlayer player, ClimbSession session) {
        if (session.ledgeDropPending) {
            if (player.tickCount < session.ledgeDropStartTick) {
                ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
                return;
            }

            ClimbDebug.logLedgeDropStage("server_play_animation", player, session);
            ClimbActionRuntime.start(player, session, ClimbActionType.LEDGE_DROP_DOWN);
            return;
        }

        ClimbActionRuntime.tick(player, session);
    }

    public static void reset(ServerPlayer player, ClimbSession session) {
        ClimbDebug.clearLeapReturnWallWindow(player);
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

    private static double deadzone(double value) {
        return Math.abs(value) < INPUT_DEADZONE ? 0.0D : value;
    }

    public static void faceWall(ServerPlayer player, Vec3 wallNormal) {
        ClimbActionRuntime.onWallFacingTick(player, wallNormal);
    }

    public static void faceWall(ServerPlayer player, Vec3 wallNormal, boolean sendPacket) {
        ClimbActionRuntime.setWallFacing(player, wallNormal, sendPacket);
    }

    public static void debugStep(ServerPlayer player, String message, Object... args) {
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
