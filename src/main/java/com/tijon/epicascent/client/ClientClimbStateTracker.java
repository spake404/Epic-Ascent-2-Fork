package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import com.tijon.epicascent.climb2.ClimbDebug;
import com.tijon.epicascent.climb2.ClimbOrientation;
import com.tijon.epicascent.climb2.ClimbMode;
import com.tijon.epicascent.climb2.ClimbState;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import com.tijon.epicascent.skill.EpicAscentSkills;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

public final class ClientClimbStateTracker {
    private static ClimbMode mode = ClimbMode.NONE;
    private static boolean dismounting;
    private static boolean modelYawLocked;
    private static boolean ledgeHangIdle;
    private static boolean wallTransferIdleReverse;
    private static ClimbState state = ClimbState.NONE;
    private static ClimbActionType action = ClimbActionType.NONE;
    private static Vec3 wallNormal = Vec3.ZERO;
    private static boolean staminaFallFacingWall;
    private static Vec3 wallTransferTargetNormal = Vec3.ZERO;
    private static Vec3 anchorPos = Vec3.ZERO;
    private static Vec3 ceilingNormal = Vec3.ZERO;
    private static Vec3 ceilingAnchorPos = Vec3.ZERO;
    private static Vec3 ceilingMoveDirection = Vec3.ZERO;
    private static boolean ledgeDropPullActive;
    private static boolean ledgeDropPending;
    private static Vec3 ledgeDropPullStartPos = Vec3.ZERO;
    private static Vec3 ledgeClimbEntryCorrection = Vec3.ZERO;
    private static ClimbMode lastLoggedMode = ClimbMode.NONE;
    private static ClimbState lastLoggedState = ClimbState.NONE;
    private static ClimbActionType lastLoggedAction = ClimbActionType.NONE;
    private static boolean lastLoggedLedgeHangIdle;
    private static int wallTransferDebugTicks;
    private static int leapDebugTicks;

    private ClientClimbStateTracker() {
    }

    public static void refreshFromSkillData() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            clear();
            return;
        }

        LocalPlayerPatch patch = EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if (patch == null) {
            clear();
            return;
        }

        SkillContainer container = EpicAscentSkills.wallClimbContainer(patch);
        if (container == null) {
            clear();
            return;
        }

        ClimbMode newMode = modeFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_MODE.get()));
        ClimbState newState = stateFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_STATE.get()));
        ClimbActionType newAction = actionFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_ACTION.get()));
        ClimbMode previousMode = mode;
        ClimbState previousState = state;
        ClimbActionType previousAction = action;
        boolean newLedgeHangIdle = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.LEDGE_HANG_IDLE.get());
        boolean newLedgeDropPending = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.LEDGE_DROP_PENDING.get()
        );
        boolean enteringLedgeHangIdle = newLedgeHangIdle && !ledgeHangIdle;
        boolean enteringLedgeDrop = newAction == ClimbActionType.LEDGE_DROP_DOWN
            && action != ClimbActionType.LEDGE_DROP_DOWN;
        boolean wallTransferBridge = newAction == ClimbActionType.WALL_TRANSFER_IDLE_BRIDGE
            || newAction == ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE;
        mode = newMode;
        state = newState;
        action = newAction;
        ledgeHangIdle = newLedgeHangIdle;
        ledgeDropPending = newLedgeDropPending;
        wallTransferIdleReverse = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.WALL_TRANSFER_IDLE_REVERSE.get()
        );
        Vec3 newWallTransferTargetNormal = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.WALL_TRANSFER_TARGET_NORMAL.get()
        );
        if (newWallTransferTargetNormal.lengthSqr() >= 1.0E-6D || !wallTransferBridge) {
            wallTransferTargetNormal = newWallTransferTargetNormal;
        }
        dismounting = state == ClimbState.DETACH;
        boolean previousStaminaFallFacingWall = staminaFallFacingWall;
        staminaFallFacingWall = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.STAMINA_FALL_FACING_WALL.get()
        );
        wallNormal = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get());
        anchorPos = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get());
        ceilingNormal = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CEILING_NORMAL.get());
        ceilingAnchorPos = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CEILING_ANCHOR_POS.get());
        ceilingMoveDirection = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.CEILING_MOVE_DIRECTION.get()
        );
        ledgeDropPullActive = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.LEDGE_DROP_PULL_ACTIVE.get()
        );
        ledgeDropPullStartPos = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.LEDGE_DROP_PULL_START_POS.get()
        );
        ledgeClimbEntryCorrection = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.LEDGE_CLIMB_ENTRY_CORRECTION.get()
        );
        if (ClimbDebug.ENABLED && previousStaminaFallFacingWall != staminaFallFacingWall) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:stamina_fall_facing] side=client enabled={} tick={} wallNormal={} playerYaw={} modelYaw={}",
                staminaFallFacingWall,
                mc.player.tickCount,
                wallNormal,
                mc.player.getYRot(),
                patch.getYRot()
            );
        }
        updateLeapDebugWindow(mc, previousMode, previousState, previousAction);
        if ((wallTransferBridge || newLedgeDropPending || enteringLedgeDrop || enteringLedgeHangIdle)
            && wallNormal.lengthSqr() >= 1.0E-6D) {
            Vec3 facingNormal = wallTransferBridge && wallTransferTargetNormal.lengthSqr() >= 1.0E-6D
                ? wallTransferTargetNormal
                : wallNormal;
            float targetYaw = ClimbOrientation.modelYawFacingWall(facingNormal);
            patch.setYRotO(targetYaw);
            patch.setModelYRot(targetYaw, false);
        }
        logStateChange("refresh");
    }

    private static void updateLeapDebugWindow(
        Minecraft mc,
        ClimbMode previousMode,
        ClimbState previousState,
        ClimbActionType previousAction
    ) {
        if (!ClimbDebug.LEAP_ENABLED || mc.player == null) {
            return;
        }

        if (action == ClimbActionType.LEAP_UP || previousAction == ClimbActionType.LEAP_UP) {
            leapDebugTicks = 12;
        }
        if (leapDebugTicks <= 0) {
            return;
        }

        String stage = action == ClimbActionType.LEAP_UP
            ? "state_refresh_leap"
            : previousAction == ClimbActionType.LEAP_UP ? "state_refresh_exit_leap" : "state_refresh_post_leap";
        ClimbDebug.logLeapClientState(
            stage,
            mc.player.tickCount,
            mc.player.position(),
            mc.player.getDeltaMovement(),
            previousMode,
            previousState,
            previousAction,
            mode,
            state,
            action,
            wallNormal,
            anchorPos
        );
        leapDebugTicks--;
    }

    private static void clear() {
        mode = ClimbMode.NONE;
        dismounting = false;
        ledgeHangIdle = false;
        wallTransferIdleReverse = false;
        state = ClimbState.NONE;
        action = ClimbActionType.NONE;
        wallNormal = Vec3.ZERO;
        staminaFallFacingWall = false;
        wallTransferTargetNormal = Vec3.ZERO;
        anchorPos = Vec3.ZERO;
        ceilingNormal = Vec3.ZERO;
        ceilingAnchorPos = Vec3.ZERO;
        ceilingMoveDirection = Vec3.ZERO;
        ledgeDropPullActive = false;
        ledgeDropPending = false;
        ledgeDropPullStartPos = Vec3.ZERO;
        ledgeClimbEntryCorrection = Vec3.ZERO;
        logStateChange("clear");
    }

    private static void logStateChange(String source) {
        if (mode == lastLoggedMode
            && state == lastLoggedState
            && action == lastLoggedAction
            && ledgeHangIdle == lastLoggedLedgeHangIdle) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayerPatch patch = mc.player == null ? null : EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        ClimbDebug.logLedgeDropClientStateChange(
            source,
            mc.player == null ? -1 : mc.player.tickCount,
            mc.player == null ? Vec3.ZERO : mc.player.position(),
            mode,
            state,
            action,
            ledgeHangIdle,
            wallNormal,
            anchorPos,
            mc.player == null ? Float.NaN : mc.player.getYRot(),
            mc.player == null ? Float.NaN : mc.player.getYHeadRot(),
            patch == null ? Float.NaN : patch.getYRot()
        );
        lastLoggedMode = mode;
        lastLoggedState = state;
        lastLoggedAction = action;
        lastLoggedLedgeHangIdle = ledgeHangIdle;
    }

    private static ClimbMode modeFromId(int id) {
        ClimbMode[] values = ClimbMode.values();
        return id >= 0 && id < values.length ? values[id] : ClimbMode.NONE;
    }

    private static ClimbState stateFromId(int id) {
        ClimbState[] values = ClimbState.values();
        return id >= 0 && id < values.length ? values[id] : ClimbState.NONE;
    }

    private static ClimbActionType actionFromId(int id) {
        ClimbActionType[] values = ClimbActionType.values();
        return id >= 0 && id < values.length ? values[id] : ClimbActionType.NONE;
    }

    public static void tickLocalFacing() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        LocalPlayerPatch patch = EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if (patch == null) {
            return;
        }

        boolean ceilingMode = mode == ClimbMode.CEILING;
        Vec3 facingDirection = ceilingMode ? ceilingMoveDirection : wallNormal;
        if ((!staminaFallFacingWall && mode == ClimbMode.NONE) || facingDirection.lengthSqr() < 1.0E-6D) {
            if (modelYawLocked) {
                patch.disableModelYRot(false);
                modelYawLocked = false;
            }
            return;
        }

        boolean wallTransferAction = mode == ClimbMode.ACTION
            && (action == ClimbActionType.WALL_TRANSFER_LEFT
                || action == ClimbActionType.WALL_TRANSFER_RIGHT);
        boolean inaction = patch.getEntityState().inaction();
        if (ClimbDebug.ENABLED && wallTransferAction) {
            wallTransferDebugTicks = 12;
        }

        Vec3 facingNormal = wallNormal;
        if (wallTransferAction && !inaction) {
            facingNormal = wallTransferFacingNormal();
        }

        float targetYaw = ceilingMode
            ? ClimbOrientation.modelYawFacingDirection(
                ceilingMoveDirection,
                EpicAscentAnimationConfig.MONKEYBARS_FACING_OFFSET_DEGREES
            )
            : ClimbOrientation.modelYawFacingWall(facingNormal);
        boolean logFacing = ClimbDebug.ENABLED && (wallTransferAction || wallTransferDebugTicks > 0);
        float modelYawO = logFacing ? patch.getYRotO() : 0.0F;
        float modelYaw = logFacing ? patch.getYRot() : 0.0F;
        patch.setModelYRot(targetYaw, false);
        if (logFacing) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:wall_transfer_debug] side=client stage=facing_tick tick={} phase={} mode={} state={} action={} inaction={} reverseIdle={} playerYaw={} headYaw={} modelYawOBefore={} modelYawBefore={} modelYawOAfter={} modelYawAfter={} targetYaw={} wallNormal={} targetNormal={} facingNormal={}",
                mc.player.tickCount,
                wallTransferAction ? "action" : wallTransferIdleReverse ? "idle_reverse" : "post_transfer",
                mode,
                state,
                action,
                inaction,
                wallTransferIdleReverse,
                mc.player.getYRot(),
                mc.player.getYHeadRot(),
                modelYawO,
                modelYaw,
                patch.getYRotO(),
                patch.getYRot(),
                targetYaw,
                wallNormal,
                wallTransferTargetNormal,
                facingNormal
            );
        }
        if (ClimbDebug.ENABLED && !wallTransferAction && wallTransferDebugTicks > 0) {
            wallTransferDebugTicks--;
        }
        modelYawLocked = true;
    }

    private static Vec3 wallTransferFacingNormal() {
        if (wallTransferTargetNormal.lengthSqr() > 1.0E-6D) {
            return wallTransferTargetNormal;
        }

        Vec3 rightAxis = ClimbOrientation.wallRightAxis(wallNormal);
        return action == ClimbActionType.WALL_TRANSFER_RIGHT
            || action == ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE
            ? rightAxis.scale(-1.0D)
            : rightAxis;
    }

    public static float wallTransferTargetYaw() {
        return ClimbOrientation.modelYawFacingWall(wallTransferFacingNormal());
    }

    public static Vec3 wallTransferTargetNormal() {
        return wallTransferTargetNormal;
    }

    public static boolean isLatched() {
        return mode != ClimbMode.NONE;
    }

    public static ClimbMode mode() {
        return mode;
    }

    public static boolean isWallMode() {
        return mode == ClimbMode.WALL;
    }

    public static boolean isCeilingMode() {
        return mode == ClimbMode.CEILING;
    }

    public static boolean isActionMode() {
        return mode == ClimbMode.ACTION;
    }

    public static boolean isLedgeHangIdle() {
        return ledgeHangIdle;
    }

    public static boolean isWallTransferIdleReverse() {
        return wallTransferIdleReverse;
    }

    public static boolean isDismounting() {
        return dismounting;
    }

    public static boolean isInputLocked() {
        return mode == ClimbMode.ACTION;
    }

    public static boolean isLeapDebugWindowActive() {
        return ClimbDebug.LEAP_ENABLED && leapDebugTicks > 0;
    }

    public static Vec3 wallNormal() {
        return wallNormal;
    }

    public static Vec3 anchorPos() {
        return anchorPos;
    }

    public static Vec3 ceilingNormal() {
        return ceilingNormal;
    }

    public static Vec3 ceilingAnchorPos() {
        return ceilingAnchorPos;
    }

    public static Vec3 ceilingMoveDirection() {
        return ceilingMoveDirection;
    }

    public static boolean isLedgeDropPullActive() {
        return ledgeDropPullActive;
    }

    public static Vec3 ledgeDropPullStartPos() {
        return ledgeDropPullStartPos;
    }

    public static Vec3 ledgeClimbEntryCorrection() {
        return ledgeClimbEntryCorrection;
    }

    public static ClimbState state() {
        return state;
    }

    public static ClimbActionType action() {
        return action;
    }
}
