package com.tijon.epicascent.climb2;

import com.tijon.epicascent.compat.EpicFightCompat;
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
    private static final int INPUT_TTL_TICKS = 8;
    private static final double INPUT_DEADZONE = 0.15D;

    private ClimbRuntime() {
    }

    public static void tickFromSkill(SkillContainer container) {
        if (container == null || container.getExecutor().isLogicalClient() || !EpicFightCompat.isEpicFightLoaded()) {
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

    static ClimbSession session(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player.getUUID(), id -> new ClimbSession());
    }

    static void syncAll(SkillContainer container, ClimbSession session) {
        boolean hasWallData = session.mode == ClimbMode.WALL || session.mode == ClimbMode.ACTION;
        ClimbMode modeValue = session.mode == null ? ClimbMode.NONE : session.mode;
        ClimbState stateValue = session.state == null ? ClimbState.NONE : session.state;
        ClimbAnimationKey animation = animationForStamina(session);
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.WALL_CLIMBING.get(), modeValue != ClimbMode.NONE);
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_MODE.get(), modeValue.ordinal());
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_STATE.get(), stateValue.ordinal());
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_ANIMATION.get(), animation == null ? 0 : animation.ordinal());
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_STEP_MOVEMENT.get(), false);
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_MOVEMENT_MODE.get(), session.movementMode.ordinal());
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get(), hasWallData ? session.wallNormal : Vec3.ZERO);
        container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get(), hasWallData ? session.anchorPos : Vec3.ZERO);
    }

    private static void readSkillInput(SkillContainer container, ClimbSession session, int tickCount) {
        float inputX = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_INPUT_X.get());
        float inputY = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_INPUT_Y.get());
        session.inputX = Mth.clamp(inputX, -1.0F, 1.0F);
        session.inputY = Mth.clamp(inputY, -1.0F, 1.0F);
        session.inputExpiresAtTick = tickCount + INPUT_TTL_TICKS;
    }

    private static ClimbAnimationKey animationForStamina(ClimbSession session) {
        if (session.isActionMode()) {
            return session.action.type.animationKey();
        }

        return switch (session.state) {
            case NONE -> ClimbAnimationKey.IDLE;
            case WALL_MOUNT -> ClimbAnimationKey.MOUNT;
            case DETACH -> ClimbAnimationKey.DISMOUNT;
            case WALL_IDLE, WALL_MOVE -> animationForInput(session.inputX, session.inputY);
        };
    }

    private static ClimbAnimationKey animationForInput(float inputX, float inputY) {
        float x = Math.abs(inputX) < INPUT_DEADZONE ? 0.0F : inputX;
        float y = Math.abs(inputY) < INPUT_DEADZONE ? 0.0F : inputY;

        if (y > 0.0F && x < 0.0F) return ClimbAnimationKey.UP_LEFT;
        if (y > 0.0F && x > 0.0F) return ClimbAnimationKey.UP_RIGHT;
        if (y < 0.0F && x < 0.0F) return ClimbAnimationKey.DOWN_LEFT;
        if (y < 0.0F && x > 0.0F) return ClimbAnimationKey.DOWN_RIGHT;
        if (y > 0.0F) return ClimbAnimationKey.UP;
        if (y < 0.0F) return ClimbAnimationKey.DOWN;
        if (x < 0.0F) return ClimbAnimationKey.LEFT;
        if (x > 0.0F) return ClimbAnimationKey.RIGHT;
        return ClimbAnimationKey.IDLE;
    }
}
