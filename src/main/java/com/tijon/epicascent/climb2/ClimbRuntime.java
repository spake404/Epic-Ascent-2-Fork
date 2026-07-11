package com.tijon.epicascent.climb2;

import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.skill.SkillContainer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClimbRuntime {
    private static final Map<UUID, ClimbSession> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, SyncDebugState> LAST_SYNC_DEBUG = new ConcurrentHashMap<>();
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

    static void syncAll(SkillContainer container, ClimbSession session) {
        boolean hasWallData = session.mode == ClimbMode.WALL || session.mode == ClimbMode.ACTION;
        ClimbMode modeValue = session.mode == null ? ClimbMode.NONE : session.mode;
        ClimbState stateValue = session.state == null ? ClimbState.NONE : session.state;
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.WALL_CLIMBING.get(), modeValue != ClimbMode.NONE);
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_MODE.get(), modeValue.ordinal());
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_STATE.get(), stateValue.ordinal());
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_ACTION.get(), session.action.type.ordinal());
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_STEP_MOVEMENT.get(), false);
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.LEDGE_HANG_IDLE.get(), session.ledgeHangIdle);
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get(), hasWallData ? session.wallNormal : Vec3.ZERO);
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get(), hasWallData ? session.anchorPos : Vec3.ZERO);
        logLedgeDropSync(container, session, modeValue, stateValue);
    }

    private static void logLedgeDropSync(
        SkillContainer container,
        ClimbSession session,
        ClimbMode modeValue,
        ClimbState stateValue
    ) {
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

    private static void readSkillInput(SkillContainer container, ClimbSession session, int tickCount) {
        float inputX = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_INPUT_X.get());
        float inputY = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_INPUT_Y.get());
        session.inputX = Mth.clamp(inputX, -1.0F, 1.0F);
        session.inputY = Mth.clamp(inputY, -1.0F, 1.0F);
        session.inputExpiresAtTick = tickCount + INPUT_TTL_TICKS;
    }

    private record SyncDebugState(
        ClimbMode mode,
        ClimbState state,
        ClimbActionType action,
        boolean ledgeHangIdle
    ) {
    }
}
