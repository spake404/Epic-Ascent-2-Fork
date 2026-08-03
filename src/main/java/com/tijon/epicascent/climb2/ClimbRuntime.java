package com.tijon.epicascent.climb2;

import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import com.tijon.epicascent.skill.EpicAscentSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClimbRuntime {
    private static final Map<UUID, ClimbSession> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, SyncDebugState> LAST_SYNC_DEBUG = new ConcurrentHashMap<>();
    private static final Map<UUID, LeapSyncDebugState> LAST_LEAP_SYNC_DEBUG = new ConcurrentHashMap<>();
    private static final int INPUT_TTL_TICKS = 8;

    private ClimbRuntime() {
    }

    public static void tickFromSkill(SkillContainer container) {
        if (container == null || container.getExecutor().isLogicalClient()) {
            return;
        }

        ServerPlayer player = container.getServerExecutor().getOriginal();
        if (player == null) {
            return;
        }

        ClimbSession session = session(player);
        if (!session.resumeChecked) {
            session.resumeChecked = true;
            if (ClimbResumeStorage.restoreOrRepair(player, session)) {
                syncAll(container, session);
                return;
            }
        }
        session.clearInputIfExpired(player.tickCount);

        if (!ClimbSystem.canClimb(player)) {
            if (session.isClimbControlled()) {
                ClimbSystem.reset(player, session);
                syncAll(container, session);
            }
            return;
        }

        readSkillInput(container, session, player.tickCount);
        ClimbSystem.tickMode(player, session);
        session.stateTicks++;
        syncAll(container, session);
    }

    public static ClimbSession session(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player.getUUID(), id -> new ClimbSession());
    }

    public static void remove(ServerPlayer player) {
        if (player == null) {
            return;
        }

        UUID playerId = player.getUUID();
        ClimbSession session = SESSIONS.remove(playerId);
        LAST_SYNC_DEBUG.remove(playerId);
        LAST_LEAP_SYNC_DEBUG.remove(playerId);
        if (session != null && session.isClimbControlled()) {
            ClimbSystem.reset(player, session);
        }
    }

    public static void captureForLogout(ServerPlayer player) {
        if (player == null) {
            return;
        }

        ClimbResumeStorage.capture(player, SESSIONS.get(player.getUUID()));
    }

    public static void syncNow(ServerPlayer player, ClimbSession session) {
        SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
        if (container != null) {
            syncAll(container, session);
        }
    }

    static void syncAll(SkillContainer container, ClimbSession session) {
        boolean hasWallData = session.mode == ClimbMode.WALL
            || session.mode == ClimbMode.ACTION
            || session.staminaFallFacingWall;
        boolean hasCeilingData = session.mode == ClimbMode.CEILING
            || session.action.type == ClimbActionType.TRANSFER_TO_HANG;
        ClimbMode modeValue = session.mode == null ? ClimbMode.NONE : session.mode;
        ClimbState stateValue = session.state == null ? ClimbState.NONE : session.state;
        syncIfChanged(container, EpicAscentSkillDataKeys.WALL_CLIMBING.get(), modeValue != ClimbMode.NONE);
        syncIfChanged(container, EpicAscentSkillDataKeys.CLIMB_MODE.get(), modeValue.ordinal());
        syncIfChanged(container, EpicAscentSkillDataKeys.CLIMB_STATE.get(), stateValue.ordinal());
        syncIfChanged(container, EpicAscentSkillDataKeys.CLIMB_ACTION.get(), session.action.type.ordinal());
        syncIfChanged(container, EpicAscentSkillDataKeys.LEDGE_HANG_IDLE.get(), session.ledgeHangIdle);
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.WALL_TRANSFER_IDLE_REVERSE.get(),
            session.wallTransferIdleReverse
        );
        Vec3 wallTransferTargetNormal = session.action.type == ClimbActionType.WALL_TRANSFER_LEFT
            || session.action.type == ClimbActionType.WALL_TRANSFER_RIGHT
            ? session.action.wallTransferTargetNormal
            : Vec3.ZERO;
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.WALL_TRANSFER_TARGET_NORMAL.get(),
            wallTransferTargetNormal
        );
        Vec3 syncedWallNormal = session.staminaFallFacingWall
            ? session.staminaFallWallNormal
            : hasWallData ? session.wallNormal : Vec3.ZERO;
        syncIfChanged(container, EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get(), syncedWallNormal);
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.STAMINA_FALL_FACING_WALL.get(),
            session.staminaFallFacingWall
        );
        syncIfChanged(container, EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get(), hasWallData ? session.anchorPos : Vec3.ZERO);
        Vec3 ceilingNormal = session.mode == ClimbMode.CEILING
            ? session.ceilingNormal
            : session.action.type == ClimbActionType.TRANSFER_TO_HANG ? new Vec3(0.0D, -1.0D, 0.0D) : Vec3.ZERO;
        Vec3 ceilingAnchor = session.mode == ClimbMode.CEILING
            ? session.ceilingAnchorPos
            : session.action.type == ClimbActionType.TRANSFER_TO_HANG
                ? session.action.transferHangTargetAnchor
                : Vec3.ZERO;
        Vec3 ceilingMoveDirection = session.mode == ClimbMode.CEILING
            ? session.ceilingMoveDirection
            : session.action.type == ClimbActionType.TRANSFER_TO_HANG
                ? session.action.transferHangMoveDirection
                : Vec3.ZERO;
        syncIfChanged(container, EpicAscentSkillDataKeys.CEILING_NORMAL.get(), hasCeilingData ? ceilingNormal : Vec3.ZERO);
        syncIfChanged(container, EpicAscentSkillDataKeys.CEILING_ANCHOR_POS.get(), hasCeilingData ? ceilingAnchor : Vec3.ZERO);
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.CEILING_MOVE_DIRECTION.get(),
            hasCeilingData ? ceilingMoveDirection : Vec3.ZERO
        );
        float transferHangRootHeightOffset = session.action.type == ClimbActionType.TRANSFER_TO_HANG
            ? session.action.transferHangRootHeightOffset
            : EpicAscentAnimationConfig.TRANSFER_TO_HANG_ROOT_HEIGHT_OFFSET;
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.TRANSFER_HANG_ROOT_HEIGHT_OFFSET.get(),
            transferHangRootHeightOffset
        );
        boolean ledgeDropPullActive = session.action.type == ClimbActionType.LEDGE_DROP_DOWN
            && session.action.ledgeDropContactLocked
            && !session.action.ledgeDropPullComplete;
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.LEDGE_DROP_PULL_ACTIVE.get(),
            ledgeDropPullActive
        );
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.LEDGE_DROP_PENDING.get(),
            session.ledgeDropPending
        );
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.LEDGE_DROP_PULL_START_POS.get(),
            ledgeDropPullActive ? session.action.ledgeDropPullStartPos : Vec3.ZERO
        );
        Vec3 ledgeClimbEntryCorrection = session.action.type == ClimbActionType.LEDGE_CLIMB_UP
            ? session.action.ledgeClimbEntryCorrection
            : Vec3.ZERO;
        syncIfChanged(
            container,
            EpicAscentSkillDataKeys.LEDGE_CLIMB_ENTRY_CORRECTION.get(),
            ledgeClimbEntryCorrection
        );
        logLedgeDropSync(container, session, modeValue, stateValue);
        logLeapSync(container, session, modeValue, stateValue);
    }

    private static void logLeapSync(
        SkillContainer container,
        ClimbSession session,
        ClimbMode modeValue,
        ClimbState stateValue
    ) {
        if (!ClimbDebug.LEAP_ENABLED) {
            return;
        }
        ServerPlayer player = container.getServerExecutor().getOriginal();
        if (player == null) {
            return;
        }

        UUID playerId = player.getUUID();
        LeapSyncDebugState previous = LAST_LEAP_SYNC_DEBUG.get(playerId);
        if (session.action.type == ClimbActionType.LEAP_UP) {
            LeapSyncDebugState current = new LeapSyncDebugState(modeValue, stateValue, session.action.type);
            if (!current.equals(previous)) {
                ClimbDebug.logLeapServer("sync_leap_state", player, session, Float.NaN, Float.NaN);
                LAST_LEAP_SYNC_DEBUG.put(playerId, current);
            }
            return;
        }

        if (previous != null) {
            ClimbDebug.logLeapServer("sync_exit_leap", player, session, Float.NaN, Float.NaN);
            LAST_LEAP_SYNC_DEBUG.remove(playerId);
        }
    }

    private static void logLedgeDropSync(
        SkillContainer container,
        ClimbSession session,
        ClimbMode modeValue,
        ClimbState stateValue
    ) {
        if (!ClimbDebug.ENABLED) {
            return;
        }
        ServerPlayer player = container.getServerExecutor().getOriginal();
        if (player == null) {
            return;
        }

        SyncDebugState previous = LAST_SYNC_DEBUG.get(player.getUUID());
        boolean interesting = session.ledgeHangIdle
            || session.action.type == ClimbActionType.LEDGE_DROP_DOWN
            || modeValue == ClimbMode.ACTION
            || (previous != null && previous.ledgeHangIdle);
        if (!interesting) {
            return;
        }

        if (previous != null
            && previous.mode == modeValue
            && previous.state == stateValue
            && previous.action == session.action.type
            && previous.ledgeHangIdle == session.ledgeHangIdle) {
            return;
        }

        ClimbDebug.logLedgeDropServerSync(
            player.getGameProfile().getName(),
            player.tickCount,
            player.position(),
            modeValue,
            stateValue,
            session.action.type,
            session.ledgeHangIdle,
            session.wallNormal,
            session.anchorPos
        );
        LAST_SYNC_DEBUG.put(player.getUUID(), new SyncDebugState(modeValue, stateValue, session.action.type, session.ledgeHangIdle));
    }

    private static <T> void syncIfChanged(SkillContainer container, SkillDataKey<T> key, T value) {
        T currentValue = container.getDataManager().getDataValue(key);
        if (!Objects.equals(currentValue, value)) {
            container.getDataManager().setDataSync(key, value);
        }
    }

    private static void readSkillInput(SkillContainer container, ClimbSession session, int tickCount) {
        float inputX = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_INPUT_X.get());
        float inputY = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_INPUT_Y.get());
        float inputCameraYaw = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.CLIMB_INPUT_CAMERA_YAW.get()
        );
        boolean spiderClimbPriorityInput = container.getDataManager().getDataValue(
            EpicAscentSkillDataKeys.SPIDER_CLIMB_PRIORITY_INPUT.get()
        );
        session.inputX = Mth.clamp(inputX, -1.0F, 1.0F);
        session.inputY = Mth.clamp(inputY, -1.0F, 1.0F);
        session.inputCameraYaw = Float.isFinite(inputCameraYaw)
            ? Mth.wrapDegrees(inputCameraYaw)
            : Float.NaN;
        session.spiderClimbPriorityInput = spiderClimbPriorityInput;
        session.inputExpiresAtTick = tickCount + INPUT_TTL_TICKS;
    }

    private record SyncDebugState(
        ClimbMode mode,
        ClimbState state,
        ClimbActionType action,
        boolean ledgeHangIdle
    ) {
    }

    private record LeapSyncDebugState(
        ClimbMode mode,
        ClimbState state,
        ClimbActionType action
    ) {
    }
}
