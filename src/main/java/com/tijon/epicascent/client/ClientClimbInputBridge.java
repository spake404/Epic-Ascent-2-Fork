package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbDebug;
import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import com.tijon.epicascent.skill.EpicAscentSkills;
import com.tijon.epicascent.skill.WallClimbSkill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.entity.eventlistener.MovementInputEvent;
import yesman.epicfight.world.entity.eventlistener.PlayerEventListener.EventType;

import java.util.UUID;

public final class ClientClimbInputBridge {
    private static UUID registeredPlayerId;
    private static LocalPlayerPatch registeredPatch;
    private static SkillContainer activeContainer;
    private static float currentInputX;
    private static float currentInputY;
    private static float lastSyncedInputX = Float.NaN;
    private static float lastSyncedInputY = Float.NaN;

    private ClientClimbInputBridge() {
    }

    public static void ensureRegistered() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            registeredPlayerId = null;
            registeredPatch = null;
            currentInputX = 0.0F;
            currentInputY = 0.0F;
            return;
        }

        LocalPlayerPatch patch = EpicFightCapabilities.getLocalPlayerPatch(player);
        if (patch == null) {
            return;
        }

        SkillContainer mover = patch.getSkill(SkillSlots.MOVER);
        if (mover == null || EpicAscentSkills.WALL_CLIMB == null || !mover.hasSkill(EpicAscentSkills.WALL_CLIMB)) {
            unregisterCurrent();
            return;
        }

        register(patch, mover);
    }

    public static void registerFromSkill(SkillContainer container) {
        if (container == null || !container.getExecutor().isLogicalClient()) {
            return;
        }

        LocalPlayerPatch patch = container.getClientExecutor();
        if (patch == null) {
            return;
        }

        register(patch, container);
    }

    public static void unregisterFromSkill(SkillContainer container) {
        if (container != null && container == activeContainer) {
            unregisterCurrent();
        }
    }

    private static void register(LocalPlayerPatch patch, SkillContainer container) {
        LocalPlayer player = patch.getOriginal();
        UUID playerId = player.getUUID();
        if (playerId.equals(registeredPlayerId) && patch == registeredPatch && container == activeContainer) {
            return;
        }

        if (registeredPatch != null && registeredPatch != patch) {
            registeredPatch.getEventListener().removeListener(EventType.MOVEMENT_INPUT_EVENT, WallClimbSkill.EVENT_UUID);
        }
        patch.getEventListener().removeListener(EventType.MOVEMENT_INPUT_EVENT, WallClimbSkill.EVENT_UUID);
        patch.getEventListener().addEventListener(EventType.MOVEMENT_INPUT_EVENT, WallClimbSkill.EVENT_UUID, ClientClimbInputBridge::onMovementInput);
        registeredPlayerId = playerId;
        registeredPatch = patch;
        activeContainer = container;
        lastSyncedInputX = Float.NaN;
        lastSyncedInputY = Float.NaN;
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] registered Epic Fight movement input listener");
        }
    }

    private static void unregisterCurrent() {
        if (registeredPatch != null) {
            registeredPatch.getEventListener().removeListener(EventType.MOVEMENT_INPUT_EVENT, WallClimbSkill.EVENT_UUID);
        }
        registeredPlayerId = null;
        registeredPatch = null;
        activeContainer = null;
        currentInputX = 0.0F;
        currentInputY = 0.0F;
        lastSyncedInputX = Float.NaN;
        lastSyncedInputY = Float.NaN;
    }

    public static float currentInputX() {
        return currentInputX;
    }

    public static float currentInputY() {
        return currentInputY;
    }

    public static boolean hasActiveSkill() {
        return activeContainer != null;
    }

    public static float[] readVanillaInput() {
        return ClientClimbInputSampler.readVanillaInput();
    }

    public static void syncInput(float inputX, float inputY) {
        currentInputX = inputX;
        currentInputY = inputY;
        syncClientInputSkillData();
    }

    private static void onMovementInput(MovementInputEvent event) {
        ensureRegistered();

        boolean climbControlled = ClientClimbStateTracker.isLatched();
        boolean wallMode = ClientClimbStateTracker.isWallMode();
        Input input = event.getMovementInput();
        float[] sampled = ClientClimbInputSampler.sampleEventInput(input);
        currentInputX = sampled[0];
        currentInputY = sampled[1];

        if (!climbControlled) {
            syncClientInputSkillData();
            return;
        }

        if (event.getPlayerPatch().isVanillaMode()) {
            event.getPlayerPatch().toEpicFightMode(true);
        }
        ClientClimbPrediction.suppressVanillaInput(input);
        if (!wallMode) {
            syncClientInputSkillData();
            return;
        }

        if (!event.getPlayerPatch().getEntityState().inaction()) {
            ClientClimbPrediction.applyWallMotion(currentInputX, currentInputY);
        }
        syncClientInputSkillData();
    }

    public static void suppressLocalPlayerMovement() {
        ClientClimbPrediction.suppressLocalPlayerMovement();
    }

    private static void syncClientInputSkillData() {
        SkillContainer container = activeContainer;
        if (container == null) {
            return;
        }

        if (Float.compare(lastSyncedInputX, currentInputX) != 0) {
            container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_INPUT_X.get(), currentInputX);
            lastSyncedInputX = currentInputX;
        }
        if (Float.compare(lastSyncedInputY, currentInputY) != 0) {
            container.getDataManager().setDataSync(EpicAscentSkillDataKeys.CLIMB_INPUT_Y.get(), currentInputY);
            lastSyncedInputY = currentInputY;
        }
    }

}
