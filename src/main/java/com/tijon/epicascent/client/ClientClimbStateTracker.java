package com.tijon.epicascent.client;

import com.tijon.epicascent.climb2.ClimbOrientation;
import com.tijon.epicascent.climb2.ClimbMode;
import com.tijon.epicascent.climb2.ClimbMovementMode;
import com.tijon.epicascent.climb2.ClimbState;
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
    private static ClimbMovementMode movementMode = ClimbMovementMode.CONTINUOUS;
    private static ClimbState state = ClimbState.NONE;
    private static Vec3 wallNormal = Vec3.ZERO;
    private static Vec3 anchorPos = Vec3.ZERO;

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

        mode = modeFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_MODE.get()));
        state = stateFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_STATE.get()));
        stepMovement = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_STEP_MOVEMENT.get());
        movementMode = movementModeFromId(container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_MOVEMENT_MODE.get()));
        dismounting = state == ClimbState.DETACH;
        wallNormal = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get());
        anchorPos = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get());
    }

    private static void clear() {
        mode = ClimbMode.NONE;
        dismounting = false;
        stepMovement = false;
        movementMode = ClimbMovementMode.CONTINUOUS;
        state = ClimbState.NONE;
        wallNormal = Vec3.ZERO;
        anchorPos = Vec3.ZERO;
    }

    private static ClimbMode modeFromId(int id) {
        ClimbMode[] values = ClimbMode.values();
        return id >= 0 && id < values.length ? values[id] : ClimbMode.NONE;
    }

    private static ClimbState stateFromId(int id) {
        ClimbState[] values = ClimbState.values();
        return id >= 0 && id < values.length ? values[id] : ClimbState.NONE;
    }

    private static ClimbMovementMode movementModeFromId(int id) {
        ClimbMovementMode[] values = ClimbMovementMode.values();
        return id >= 0 && id < values.length ? values[id] : ClimbMovementMode.CONTINUOUS;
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

        if (mode != ClimbMode.WALL || wallNormal.lengthSqr() < 1.0E-6D) {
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

    public static ClimbMovementMode movementMode() {
        return movementMode;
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
}
