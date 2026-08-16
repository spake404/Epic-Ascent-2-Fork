package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import com.tijon.epicascent.climb2.action.ClimbActionRuntime;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.climb2.action.ClimbActions;
import com.tijon.epicascent.climb2.movement.ClimbMovementDriver;
import com.tijon.epicascent.compat.wom.WomSpiderClimbCompat;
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
        if (yieldToVanillaClimbable(serverPlayer, session)) {
            return;
        }

        switch (session.mode) {
            case NONE -> tickNone(serverPlayer, session);
            case WALL -> tickWall(serverPlayer, session);
            case ACTION -> tickAction(serverPlayer, session);
            case CEILING -> tickCeiling(serverPlayer, session);
        }
    }

    private static boolean yieldToVanillaClimbable(ServerPlayer player, ClimbSession session) {
        if (!player.onClimbable()) {
            return false;
        }

        boolean wallMountAction = session.isActionMode()
            && (session.action.type == ClimbActionType.WALL_MOUNT
                || session.action.type == ClimbActionType.JUMP_WALL_MOUNT
                || session.action.type == ClimbActionType.WALL_MOUNT_IDLE_BRIDGE);
        if (session.isWallMode() || wallMountAction || session.staminaFallFacingWall) {
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:vanilla_climbable_priority] player={} tick={} stage=release mode={} state={} action={}",
                    player.getGameProfile().getName(),
                    player.tickCount,
                    session.mode,
                    session.state,
                    session.action.type
                );
            }
            reset(player, session);
            return true;
        }

        if (session.mode == ClimbMode.NONE) {
            session.wasSpiderClimbing = false;
            session.previousFreeY = player.getY();
            session.clearLowWallJumpCandidate();
            return true;
        }

        return false;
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
            debugAction(player, "request blocked action={} mode={} state={} activeAction={} input=({}, {})",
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
            debugAction(player, "request no_stamina action={}", action);
            return false;
        }

        debugAction(player, "request start action={} mode={} state={} input=({}, {}) wallNormal={} anchor={}",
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

    public static boolean triggerWallStaminaExhaustion(ServerPlayer player) {
        if (player == null || !player.isAlive()) {
            return false;
        }

        ClimbSession session = ClimbRuntime.session(player);
        boolean wallState = session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE;
        if (session.mode != ClimbMode.WALL
            || !wallState
            || session.action.isActive()
            || session.wallNormal.lengthSqr() < 1.0E-6D) {
            debugAction(
                player,
                "wall stamina exhaustion blocked mode={} state={} action={} wallNormal={}",
                session.mode,
                session.state,
                session.action.type,
                session.wallNormal
            );
            return false;
        }

        ClimbActions.StaminaSlip.beginFromWallClimb(player, session);
        ClimbRuntime.syncNow(player, session);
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

    private static boolean requestBackLeap(ServerPlayer player, ClimbSession session, BackLeapDetector.Target target) {
        if (target == null || !canStartAction(session, ClimbActionType.BACK_LEAP)) {
            return false;
        }

        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (container == null) {
            return false;
        }

        boolean exhausted = !container.getExecutor()
            .hasStamina(ClimbActions.staminaCost(ClimbActionType.BACK_LEAP));
        if (!WallClimbSkill.consumeActionStamina(container, ClimbActionType.BACK_LEAP)) {
            return false;
        }

        ClimbActionRuntime.startBackLeap(player, session, target);
        session.action.backLeapExhausted = exhausted;
        if (exhausted) {
            debugAction(player, "back_leap started exhausted, slip scheduled at t={}",
                EpicAscentAnimationConfig.BACK_LEAP_SLIP_TRIGGER_TIME);
        }
        ClimbRuntime.syncAll(container, session);
        return true;
    }

    private static boolean requestTransferToHang(
        ServerPlayer player,
        ClimbSession session,
        BackLeapDetector.TransferTarget target
    ) {
        if (target == null || !canStartAction(session, ClimbActionType.TRANSFER_TO_HANG)) {
            return false;
        }

        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (container == null || !WallClimbSkill.consumeActionStamina(container, ClimbActionType.TRANSFER_TO_HANG)) {
            return false;
        }

        ClimbActionRuntime.startTransferToHang(player, session, target);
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

    private static boolean canStartAction(ClimbSession session, ClimbActionType action) {
        if (action == ClimbActionType.LEAP_UP
            && session.isActionMode()
            && session.action.type == ClimbActionType.JUMP_WALL_MOUNT) {
            return true;
        }

        if (session.mode != ClimbMode.WALL || session.action.isActive()) {
            return false;
        }

        return switch (action) {
            case WALL_MOUNT, JUMP_WALL_MOUNT -> false;
            case WALL_TRANSFER_LEFT, WALL_TRANSFER_RIGHT ->
                session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE;
            case LEAP_UP, BACK_LEAP, TRANSFER_TO_HANG, DROP_DOWN ->
                session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE;
            case WALL_DISMOUNT, LEDGE_CLIMB_UP -> true;
            case WALL_MOUNT_IDLE_BRIDGE, WALL_TRANSFER_IDLE_BRIDGE, WALL_TRANSFER_RIGHT_IDLE_BRIDGE,
                LEDGE_DROP_DOWN, LEDGE_DROP_IDLE_BRIDGE -> false;
            case STAMINA_SLIP, STAMINA_FALL -> false;
            case NONE -> false;
        };
    }

    private static void tickNone(ServerPlayer player, ClimbSession session) {
        if (session.staminaFallFacingWall) {
            if (player.onGround()) {
                debugAction(
                    player,
                    "wall-facing epicfight fall landed pos={} wallNormal={}",
                    player.position(),
                    session.staminaFallWallNormal
                );
                ClimbActionRuntime.releaseModelYaw(player);
                session.staminaFallFacingWall = false;
                session.staminaFallWallNormal = Vec3.ZERO;
                return;
            }

            faceWall(player, session.staminaFallWallNormal, false);
            return;
        }

        boolean spiderActive = WomSpiderClimbCompat.isSpiderWallMovementActive(player);
        if (spiderActive) {
            session.wasSpiderClimbing = true;
            session.previousFreeY = player.getY();
            return;
        }

        double previousY = session.previousFreeY;
        session.previousFreeY = player.getY();
        if (session.lowWallJumpCandidate && player.tickCount > session.lowWallJumpExpiresAtTick) {
            session.clearLowWallJumpCandidate();
        }

        if (ClimbActions.LedgeDrop.tickHold(player, session)) {
            return;
        }

        if (session.wasSpiderClimbing) {
            session.wasSpiderClimbing = false;
            if (deadzone(session.inputY) >= 0.0D
                && ClimbActions.WallMount.tryStartFromSpiderExit(player, session, previousY)) {
                return;
            }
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
        if (tickSpiderHandoff(player, session)) {
            return;
        }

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
        if (inputY > 0.0D) {
            BackLeapDetector.TransitionTarget overheadTarget = BackLeapDetector.findTransitionTarget(player, refreshedContact);
            if (overheadTarget != null && overheadTarget.transferTarget() != null) {
                debugAction(
                    player,
                    "overhead target=TRANSFER_TO_HANG block={} anchor={}",
                    overheadTarget.transferTarget().contact().supportBlock(),
                    overheadTarget.transferTarget().anchorPos()
                );
            } else if (overheadTarget != null && overheadTarget.backLeapTarget() != null) {
                debugAction(
                    player,
                    "overhead target=BACK_LEAP block={} anchor={}",
                    overheadTarget.backLeapTarget().wallBlock(),
                    overheadTarget.backLeapTarget().anchorPos()
                );
            }
            if (overheadTarget != null && requestTransferToHang(player, session, overheadTarget.transferTarget())) {
                return;
            }
            if (overheadTarget != null && requestBackLeap(player, session, overheadTarget.backLeapTarget())) {
                return;
            }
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

    private static void tickCeiling(ServerPlayer player, ClimbSession session) {
        if (!Double.isFinite(session.ceilingSurfaceY) || !Double.isFinite(session.ceilingClearance)) {
            reset(player, session);
            return;
        }

        CeilingContact contact = CeilingContactSolver.findAt(
            player,
            player.position(),
            session.ceilingSurfaceY,
            session.ceilingClearance
        );
        if (contact == null) {
            reset(player, session);
            return;
        }

        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        double inputX = deadzone(session.inputX);
        double inputY = deadzone(session.inputY);
        boolean moving = ClimbMovementDriver.applyCeilingMove(player, session, contact, inputX, inputY);
        ClimbState nextState = moving ? ClimbState.CEILING_MOVE : ClimbState.CEILING_IDLE;
        ClimbStateMachine.transition(player, session, nextState, moving ? "ceiling_input" : "ceiling_no_input");
        if (moving) {
            faceCeiling(player, session.ceilingMoveDirection, false);
        }
    }

    private static void tickAction(ServerPlayer player, ClimbSession session) {
        if (tickSpiderHandoff(player, session)) {
            return;
        }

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

    private static boolean tickSpiderHandoff(ServerPlayer player, ClimbSession session) {
        boolean eligibleState = session.isWallMode()
            && (session.state == ClimbState.WALL_IDLE || session.state == ClimbState.WALL_MOVE);
        boolean eligibleAction = session.isActionMode() && isSpiderInterruptibleMountAction(session.action.type);
        boolean requested = (eligibleState || eligibleAction)
            && session.spiderClimbPriorityInput
            && WomSpiderClimbCompat.shouldYieldWallMount(player, true);
        if (!requested) {
            return false;
        }

        completeSpiderHandoff(player, session);
        return true;
    }

    private static boolean isSpiderInterruptibleMountAction(ClimbActionType action) {
        return action == ClimbActionType.WALL_MOUNT
            || action == ClimbActionType.JUMP_WALL_MOUNT
            || action == ClimbActionType.WALL_MOUNT_IDLE_BRIDGE;
    }

    private static void completeSpiderHandoff(ServerPlayer player, ClimbSession session) {
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:wom_spider_handoff] player={} tick={} stage=immediate pos={} velocity={}",
                player.getGameProfile().getName(),
                player.tickCount,
                player.position(),
                player.getDeltaMovement()
            );
        }
        player.setNoGravity(false);
        ClimbActionRuntime.releaseModelYaw(player);
        session.resetRuntime();
        ClimbRuntime.syncNow(player, session);
    }

    public static void reset(ServerPlayer player, ClimbSession session) {
        ClimbDebug.clearLeapReturnWallWindow(player);
        player.setNoGravity(false);
        ClimbActionRuntime.releaseModelYaw(player);
        session.resetRuntime();
    }

    public static void beginWallFacingFall(ServerPlayer player, ClimbSession session, Vec3 wallNormal) {
        ClimbDebug.clearLeapReturnWallWindow(player);
        player.setNoGravity(false);
        session.resetRuntime();
        session.staminaFallFacingWall = wallNormal != null && wallNormal.lengthSqr() >= 1.0E-6D;
        session.staminaFallWallNormal = session.staminaFallFacingWall ? wallNormal : Vec3.ZERO;
        if (session.staminaFallFacingWall) {
            faceWall(player, wallNormal, true);
        } else {
            ClimbActionRuntime.releaseModelYaw(player);
        }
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

    public static void faceCeiling(ServerPlayer player, Vec3 moveDirection, boolean sendPacket) {
        ClimbActionRuntime.setCeilingFacing(player, moveDirection, sendPacket);
    }

    public static void debugAction(ServerPlayer player, String message, Object... args) {
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2:action] player={} " + message, prependPlayerName(player, args));
        }
    }

    private static Object[] prependPlayerName(ServerPlayer player, Object[] args) {
        Object[] values = new Object[args.length + 1];
        values[0] = player == null ? "<null>" : player.getGameProfile().getName();
        System.arraycopy(args, 0, values, 1, args.length);
        return values;
    }
}
