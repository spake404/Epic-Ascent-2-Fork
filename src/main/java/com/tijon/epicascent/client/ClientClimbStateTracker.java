package com.tijon.epicascent.client;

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
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

public final class ClientClimbStateTracker {
    private static ClimbMode mode = ClimbMode.NONE;
    private static boolean dismounting;
    private static boolean modelYawLocked;
    private static boolean stepMovement;
    private static boolean ledgeHangIdle;
    private static ClimbState state = ClimbState.NONE;
    private static ClimbActionType action = ClimbActionType.NONE;
    private static Vec3 wallNormal = Vec3.ZERO;
    private static Vec3 anchorPos = Vec3.ZERO;
    private static ClimbMode lastLoggedMode = ClimbMode.NONE;
    private static ClimbState lastLoggedState = ClimbState.NONE;
    private static boolean lastLoggedLedgeHangIdle;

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

        SkillContainer container = patch.getSkill(SkillSlots.MOVER);
        if (container == null || EpicAscentSkills.WALL_CLIMB == null || !container.hasSkill(EpicAscentSkills.WALL_CLIMB)) {
            clear();
            return;
        }

        ClimbMode newMode = modeFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_MODE.get()));
        ClimbState newState = stateFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_STATE.get()));
        ClimbActionType newAction = actionFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_ACTION.get()));
        stepMovement = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_STEP_MOVEMENT.get());
        boolean newLedgeHangIdle = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.LEDGE_HANG_IDLE.get());
        mode = newMode;
        state = newState;
        action = newAction;
        ledgeHangIdle = newLedgeHangIdle;
        dismounting = state == ClimbState.DETACH;
        wallNormal = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get());
        anchorPos = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get());
        logStateChange("refresh");
    }

    private static void clear() {
        mode = ClimbMode.NONE;
        dismounting = false;
        stepMovement = false;
        ledgeHangIdle = false;
        state = ClimbState.NONE;
        action = ClimbActionType.NONE;
        wallNormal = Vec3.ZERO;
        anchorPos = Vec3.ZERO;
        logStateChange("clear");
    }

    private static void logStateChange(String source) {
        if (mode == lastLoggedMode && state == lastLoggedState && ledgeHangIdle == lastLoggedLedgeHangIdle) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        ClimbDebug.logLedgeDropClientStateChange(
            source,
            mc.player == null ? -1 : mc.player.tickCount,
            mc.player == null ? Vec3.ZERO : mc.player.position(),
            mode,
            state,
            ledgeHangIdle,
            wallNormal,
            anchorPos
        );
        lastLoggedMode = mode;
        lastLoggedState = state;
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

        if (mode == ClimbMode.NONE || wallNormal.lengthSqr() < 1.0E-6D) {
            if (modelYawLocked) {
                patch.disableModelYRot(false);
                modelYawLocked = false;
            }
            return;
        }

        patch.setModelYRot(ClimbOrientation.modelYawFacingWall(wallNormal), false);
        modelYawLocked = true;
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

    public static boolean isActionMode() {
        return mode == ClimbMode.ACTION;
    }

    public static boolean isStepMovement() {
        return stepMovement;
    }

    public static boolean isLedgeHangIdle() {
        return ledgeHangIdle;
    }

    public static boolean isDismounting() {
        return dismounting;
    }

    public static boolean isInputLocked() {
        return mode == ClimbMode.ACTION;
    }

    public static Vec3 wallNormal() {
        return wallNormal;
    }

    public static Vec3 anchorPos() {
        return anchorPos;
    }

    public static ClimbState state() {
        return state;
    }

    public static ClimbActionType action() {
        return action;
    }
}
