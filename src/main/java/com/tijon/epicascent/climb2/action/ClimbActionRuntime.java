package com.tijon.epicascent.climb2.action;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import com.tijon.epicascent.climb2.*;
import com.tijon.epicascent.climb2.movement.ClimbMovementDriver;
import com.tijon.epicascent.network.EpicAscentNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

public final class ClimbActionRuntime {
    private static final int ACTION_TIMEOUT_TICKS = 80;

    private ClimbActionRuntime() {
    }

    public static void start(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        session.beginAction(action, player.tickCount);
        startPreparedAction(player, session, action);
    }

    public static void startWallMount(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        session.beginAction(action, player.tickCount);
        if (ClimbDebug.ENABLED && action == ClimbActionType.JUMP_WALL_MOUNT) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:jump_wall_mount] stage=server_start player={} tick={} pos={} target={} normal={} distance={}",
                player.getGameProfile().getName(),
                player.tickCount,
                player.position(),
                session.mountTargetPos,
                session.wallNormal,
                player.position().distanceTo(session.mountTargetPos)
            );
        }
        EpicAscentNetwork.sendWallMountStart(
            player,
            session.action.startedTick,
            session.mountTargetPos,
            session.wallNormal
        );
        ClimbRuntime.syncNow(player, session);
        startPreparedAction(player, session, action);
    }

    public static void startWallTransferLeft(ServerPlayer player, ClimbSession session, WallContact target) {
        session.beginAction(ClimbActionType.WALL_TRANSFER_LEFT, player.tickCount);
        session.action.wallTransferTargetNormal = target.wallNormal();
        session.action.wallTransferTargetAnchor = target.anchorPos();
        startPreparedAction(player, session, ClimbActionType.WALL_TRANSFER_LEFT);
    }

    public static void startWallTransferRight(ServerPlayer player, ClimbSession session, WallContact target) {
        session.beginAction(ClimbActionType.WALL_TRANSFER_RIGHT, player.tickCount);
        session.action.wallTransferTargetNormal = target.wallNormal();
        session.action.wallTransferTargetAnchor = target.anchorPos();
        session.wallTransferIdleReverse = false;
        startPreparedAction(player, session, ClimbActionType.WALL_TRANSFER_RIGHT);
    }

    public static void startBackLeap(ServerPlayer player, ClimbSession session, BackLeapDetector.Target target) {
        session.beginAction(ClimbActionType.BACK_LEAP, player.tickCount);
        session.action.backLeapTargetNormal = target.wallNormal();
        session.action.backLeapTargetAnchor = target.anchorPos();
        session.action.backLeapTargetBlock = target.wallBlock();
        startPreparedAction(player, session, ClimbActionType.BACK_LEAP);
    }

    public static void startTransferToHang(
        ServerPlayer player,
        ClimbSession session,
        BackLeapDetector.TransferTarget target
    ) {
        CeilingContact contact = target.contact();
        session.beginAction(ClimbActionType.TRANSFER_TO_HANG, player.tickCount);
        session.action.transferHangTargetAnchor = contact.anchorPos();
        session.action.transferHangWallNormal = target.wallNormal();
        session.action.transferHangMoveDirection = ClimbOrientation.directionVector(target.outwardDirection());
        session.action.transferHangTargetBlock = contact.supportBlock();
        session.action.transferHangSurfaceY = contact.surfaceY();
        session.action.transferHangClearance = contact.clearance();
        session.action.transferHangRootHeightOffset = Mth.clamp(
            (float) (
                EpicAscentAnimationConfig.TRANSFER_TO_HANG_ROOT_HEIGHT_OFFSET
                    + target.startClearance()
                    - EpicAscentAnimationConfig.TRANSFER_TO_HANG_REFERENCE_HEAD_GAP
            ),
            0.0F,
            0.5F
        );
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:transfer_hang_height] stage=server_start player={} tick={} start={} startClearance={} targetClearance={} targetAnchor={} entityVerticalCorrection={} rootHeightOffset={}",
                player.getGameProfile().getName(),
                player.tickCount,
                player.position(),
                target.startClearance(),
                contact.clearance(),
                contact.anchorPos(),
                contact.anchorPos().y - player.getY(),
                session.action.transferHangRootHeightOffset
            );
        }
        startPreparedAction(player, session, ClimbActionType.TRANSFER_TO_HANG);
    }

    public static void startDirectLedgeClimb(
        ServerPlayer player,
        ClimbSession session,
        Vec3 entryCorrection
    ) {
        session.beginAction(ClimbActionType.LEDGE_CLIMB_UP, player.tickCount);
        session.action.ledgeClimbEntryCorrection = entryCorrection == null ? Vec3.ZERO : entryCorrection;
        EpicAscentNetwork.sendDirectLedgeClimbStart(
            player,
            session.action.startedTick,
            session.anchorPos,
            session.wallNormal
        );
        ClimbRuntime.syncNow(player, session);
        startPreparedAction(player, session, ClimbActionType.LEDGE_CLIMB_UP);
    }

    private static void startPreparedAction(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        session.clearInput();
        boolean wallTransferBridge = action == ClimbActionType.WALL_TRANSFER_IDLE_BRIDGE
            || action == ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE;
        lockModelYaw(player, session, action, !wallTransferBridge);

        if (action == ClimbActionType.LEAP_UP) {
            ClimbActions.LeapUp.prepareServerPlan(player, session);
        }

        if (action.movementControlMode().clearsVelocityOnStart()) {
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
        }

        if (action == ClimbActionType.WALL_TRANSFER_LEFT
            || action == ClimbActionType.WALL_TRANSFER_RIGHT
            || action == ClimbActionType.WALL_MOUNT_IDLE_BRIDGE
            || action == ClimbActionType.WALL_TRANSFER_IDLE_BRIDGE
            || action == ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE
            || action == ClimbActionType.LEDGE_DROP_IDLE_BRIDGE
            || action == ClimbActionType.DROP_DOWN
            || action == ClimbActionType.BACK_LEAP
            || action == ClimbActionType.TRANSFER_TO_HANG
            || action == ClimbActionType.LEDGE_CLIMB_UP
            || action == ClimbActionType.LEDGE_DROP_DOWN
            || action == ClimbActionType.STAMINA_SLIP) {
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
        } else if (!action.returnsToWall()) {
            player.setNoGravity(false);
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
        }

        if (wallTransferBridge || action == ClimbActionType.TRANSFER_TO_HANG) {
            ClimbRuntime.syncNow(player, session);
        }
        playAnimation(player, action);
    }

    public static void tick(ServerPlayer player, ClimbSession session) {
        if (!session.action.isActive()) {
            ClimbSystem.reset(player, session);
            return;
        }

        ClimbActions.LeapUp.onRuntimeTick(player, session);

        boolean timeout = player.tickCount - session.action.startedTick > ACTION_TIMEOUT_TICKS;
        if (session.action.type == ClimbActionType.STAMINA_SLIP && session.action.staminaSlipShortDrop) {
            ClimbActions.StaminaSlip.tickShortDrop(player, session, timeout);
            return;
        }

        if (timeout) {
            finish(player, session, true);
        }
    }

    public static void onAnimationBegin(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        if (!matches(session, action)) {
            return;
        }

        session.action.startedTick = player.tickCount;
        if (ClimbDebug.ENABLED && action == ClimbActionType.LEDGE_CLIMB_UP) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:low_wall_debug] stage=jump_ledge_animation_begin player={} tick={} pos={} targetPos={}",
                player.getGameProfile().getName(), player.tickCount, player.position(), session.mountTargetPos
            );
        }
        lockModelYaw(player, session, action, false);
        if (action == ClimbActionType.WALL_TRANSFER_LEFT
            || action == ClimbActionType.WALL_TRANSFER_RIGHT
            || action == ClimbActionType.WALL_TRANSFER_IDLE_BRIDGE
            || action == ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE
            || action == ClimbActionType.LEDGE_DROP_IDLE_BRIDGE
            || action == ClimbActionType.LEAP_UP
            || action == ClimbActionType.BACK_LEAP
            || action == ClimbActionType.TRANSFER_TO_HANG
            || action == ClimbActionType.DROP_DOWN
            || action == ClimbActionType.WALL_MOUNT
            || action == ClimbActionType.JUMP_WALL_MOUNT
            || action == ClimbActionType.LEDGE_CLIMB_UP
            || action == ClimbActionType.LEDGE_DROP_DOWN
            || action == ClimbActionType.STAMINA_SLIP) {
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
        }

        if (ClimbDebug.ENABLED && action == ClimbActionType.JUMP_WALL_MOUNT) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:jump_wall_mount] stage=animation_begin player={} tick={} pos={} anchor={} distance={}",
                player.getGameProfile().getName(),
                player.tickCount,
                player.position(),
                session.anchorPos,
                player.position().distanceTo(session.anchorPos)
            );
        }

        ClimbActions.LeapUp.onAnimationBegin(player, session, action);
        if (action == ClimbActionType.LEAP_UP) {
            ClimbDebug.logLeapServer("animation_begin", player, session, Float.NaN, 0.0F);
        }
    }

    public static void onAnimationTick(ServerPlayer player, ClimbSession session, ClimbActionType action, float prevElapsed, float elapsed) {
        if (!matches(session, action)) {
            return;
        }

        if (action == ClimbActionType.LEAP_UP) {
            ClimbDebug.logLeapServer("animation_tick", player, session, prevElapsed, elapsed);
        }

        if (action == ClimbActionType.LEAP_UP
            && session.action.leapToLedge
            && elapsed >= session.action.leapToLedgeTime) {
            if (ClimbActions.LeapUp.prepareLedgeTransition(player, session)) {
                start(player, session, ClimbActionType.LEDGE_CLIMB_UP);
            } else {
                session.action.leapToLedge = false;
            }
            return;
        }

        if (action == ClimbActionType.LEDGE_DROP_DOWN
            && elapsed >= EpicAscentAnimationConfig.LEDGE_DROP_CONTACT_TIME) {
            ClimbActions.LedgeDrop.updateContactPull(player, session, elapsed);
        }

        if (action == ClimbActionType.BACK_LEAP
            && session.action.backLeapExhausted
            && elapsed >= EpicAscentAnimationConfig.BACK_LEAP_SLIP_TRIGGER_TIME) {
            ClimbActions.StaminaSlip.beginFromBackLeap(player, session);
            return;
        }

        if (shouldLockModelYaw(action)) {
            lockModelYaw(player, session, action, false);
            return;
        }

    }

    public static boolean onAnimationEnd(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        if (!matches(session, action)) {
            return false;
        }

        if (action == ClimbActionType.LEAP_UP) {
            ClimbDebug.logLeapServer("animation_end", player, session, Float.NaN, Float.NaN);
        }

        finish(player, session, false);
        return true;
    }

    public static void finish(ServerPlayer player, ClimbSession session, boolean timeout) {
        ClimbActionType action = session.action.type;

        if (action == ClimbActionType.LEAP_UP) {
            ClimbDebug.logLeapServer(timeout ? "finish_timeout" : "finish_enter", player, session, Float.NaN, Float.NaN);
        }

        if (action == ClimbActionType.WALL_MOUNT || action == ClimbActionType.JUMP_WALL_MOUNT) {
            if (!timeout) {
                if (ClimbDebug.ENABLED && action == ClimbActionType.JUMP_WALL_MOUNT) {
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:jump_wall_mount] stage=animation_end_bridge_start player={} tick={} pos={} anchor={} distance={}",
                        player.getGameProfile().getName(),
                        player.tickCount,
                        player.position(),
                        session.anchorPos,
                        player.position().distanceTo(session.anchorPos)
                    );
                }
                ClimbActionRuntime.start(player, session, ClimbActionType.WALL_MOUNT_IDLE_BRIDGE);
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.WALL_MOUNT_IDLE_BRIDGE) {
            if (!timeout) {
                session.beginWall(ClimbState.WALL_IDLE);
                player.setNoGravity(true);
                player.fallDistance = 0.0F;
                ClimbSystem.faceWall(player, session.wallNormal, true);
                if (ClimbDebug.ENABLED) {
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:wall_mount_debug] stage=bridge_end_idle player={} tick={} pos={} anchor={} distance={}",
                        player.getGameProfile().getName(),
                        player.tickCount,
                        player.position(),
                        session.anchorPos,
                        player.position().distanceTo(session.anchorPos)
                    );
                }
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.WALL_TRANSFER_LEFT) {
            if (!timeout && ClimbActions.WallTransferLeft.finish(player, session)) {
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.WALL_TRANSFER_RIGHT) {
            if (!timeout && ClimbActions.WallTransferRight.finish(player, session)) {
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.BACK_LEAP) {
            if (!timeout && ClimbActions.BackLeap.finish(player, session)) {
                session.beginWall(ClimbState.WALL_IDLE);
                player.setNoGravity(true);
                player.fallDistance = 0.0F;
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.TRANSFER_TO_HANG) {
            if (!timeout && ClimbActions.TransferToHang.finish(player, session)) {
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.WALL_TRANSFER_IDLE_BRIDGE) {
            if (!timeout) {
                session.beginWall(ClimbState.WALL_IDLE);
                session.wallTransferIdleReverse = true;
                player.setNoGravity(true);
                player.fallDistance = 0.0F;
                ClimbSystem.faceWall(player, session.wallNormal, true);
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE) {
            if (!timeout) {
                session.beginWall(ClimbState.WALL_IDLE);
                session.wallTransferIdleReverse = false;
                player.setNoGravity(true);
                player.fallDistance = 0.0F;
                ClimbSystem.faceWall(player, session.wallNormal, true);
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.LEDGE_DROP_DOWN) {
            if (!timeout && ClimbActions.LedgeDrop.finish(player, session)) {
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.LEDGE_DROP_IDLE_BRIDGE) {
            if (!timeout) {
                session.beginWall(ClimbState.WALL_IDLE);
                session.ledgeHangIdle = true;
                player.setNoGravity(true);
                player.fallDistance = 0.0F;
                ClimbSystem.faceWall(player, session.wallNormal, true);
                ClimbDebug.logLedgeDropStage("server_idle_enter", player, session);
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        if (action == ClimbActionType.STAMINA_SLIP) {
            if (!timeout) {
                ClimbActions.StaminaSlip.finishWithGroundFallRule(player, session);
                return;
            }
            session.clearAction();
            ClimbSystem.reset(player, session);
            return;
        }

        session.clearAction();

        if (action == ClimbActionType.DROP_DOWN && !timeout) {
            ClimbActions.DropDown.finish(player, session);
            return;
        }

        if (action.returnsToWall() && !timeout) {
            session.beginWall(ClimbState.WALL_IDLE);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            if (action == ClimbActionType.LEAP_UP) {
                ClimbDebug.beginLeapReturnWallWindow(player);
                ClimbDebug.logLeapServer("finish_return_wall", player, session, Float.NaN, Float.NaN);
            }
            return;
        }

        ClimbSystem.reset(player, session);
    }

    public static void releaseModelYaw(ServerPlayer player) {
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch != null) {
            patch.disableModelYRot(true);
        }
    }

    public static void onWallFacingTick(ServerPlayer player, Vec3 wallNormal) {
        setModelYaw(player, wallNormal, false);
    }

    public static void setWallFacing(ServerPlayer player, Vec3 wallNormal, boolean sendPacket) {
        setModelYaw(player, wallNormal, sendPacket);
    }

    public static void setCeilingFacing(ServerPlayer player, Vec3 moveDirection, boolean sendPacket) {
        Vec3 direction = ClimbOrientation.normalizeHorizontal(moveDirection);
        if (direction.lengthSqr() < 1.0E-6D) {
            return;
        }

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch != null) {
            patch.setModelYRot(
                ClimbOrientation.modelYawFacingDirection(
                    direction,
                    EpicAscentAnimationConfig.MONKEYBARS_FACING_OFFSET_DEGREES
                ),
                sendPacket
            );
        }
    }

    private static boolean matches(ClimbSession session, ClimbActionType action) {
        return session.isActionMode() && session.action.type == action;
    }

    private static void lockModelYaw(ServerPlayer player, ClimbSession session, ClimbActionType action, boolean sendPacket) {
        if (!shouldLockModelYaw(action) || session.wallNormal.lengthSqr() < 1.0E-6D) {
            return;
        }

        setModelYaw(player, session.wallNormal, sendPacket);
    }

    private static void setModelYaw(ServerPlayer player, Vec3 wallNormal, boolean sendPacket) {
        if (wallNormal == null || wallNormal.lengthSqr() < 1.0E-6D) {
            return;
        }

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch != null) {
            patch.setModelYRot(ClimbOrientation.modelYawFacingWall(wallNormal), sendPacket);
        }
    }

    private static boolean shouldLockModelYaw(ClimbActionType action) {
        return action == ClimbActionType.WALL_MOUNT
            || action == ClimbActionType.JUMP_WALL_MOUNT
            || action == ClimbActionType.WALL_MOUNT_IDLE_BRIDGE
            || action == ClimbActionType.WALL_DISMOUNT
            || action == ClimbActionType.WALL_TRANSFER_IDLE_BRIDGE
            || action == ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE
            || action == ClimbActionType.BACK_LEAP
            || action == ClimbActionType.TRANSFER_TO_HANG
            || action == ClimbActionType.LEDGE_DROP_IDLE_BRIDGE
            || action == ClimbActionType.LEDGE_DROP_DOWN
            || action == ClimbActionType.STAMINA_SLIP
            || action == ClimbActionType.STAMINA_FALL;
    }

    private static void playAnimation(ServerPlayer player, ClimbActionType action) {
        AssetAccessor<? extends StaticAnimation> animation = action.animation();
        if (animation == null) {
            return;
        }

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch == null) {
            return;
        }

        patch.playAnimationSynchronized(animation, 0.0F);
    }

}
