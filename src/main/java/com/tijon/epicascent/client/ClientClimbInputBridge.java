package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbDebug;
import com.tijon.epicascent.climb2.ClimbState;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.compat.wom.client.WomSpiderClimbClientCompat;
import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import com.tijon.epicascent.skill.EpicAscentSkills;
import com.tijon.epicascent.skill.WallClimbSkill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlot;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.entity.eventlistener.MovementInputEvent;
import yesman.epicfight.world.entity.eventlistener.PlayerEventListener.EventType;

import java.util.UUID;

public final class ClientClimbInputBridge {
    private static UUID registeredPlayerId;
    private static LocalPlayerPatch registeredPatch;
    private static SkillContainer activeContainer;
    private static LocalPlayerPatch pendingPatch;
    private static SkillContainer pendingContainer;
    private static boolean registrationPending;
    private static boolean unregistrationPending;
    private static float currentInputX;
    private static float currentInputY;
    private static float currentCameraYaw;
    private static boolean currentSpiderClimbPriorityInput;
    private static float lastSyncedInputX = Float.NaN;
    private static float lastSyncedInputY = Float.NaN;
    private static float lastSyncedCameraYaw = Float.NaN;
    private static Boolean lastSyncedSpiderClimbPriorityInput;

    private ClientClimbInputBridge() {
    }

    public static void ensureRegistered() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            requestUnregistration();
            processRegistrationRequests();
            return;
        }

        LocalPlayerPatch patch = EpicFightCapabilities.getLocalPlayerPatch(player);
        if (patch == null) {
            requestUnregistration();
            processRegistrationRequests();
            return;
        }

        SkillContainer container = EpicAscentSkills.wallClimbContainer(patch);
        if (container == null) {
            requestUnregistration();
            processRegistrationRequests();
            return;
        }

        requestRegistration(patch, container);
        processRegistrationRequests();
    }

    public static void registerFromSkill(SkillContainer container) {
        if (container == null || !container.getExecutor().isLogicalClient()) {
            return;
        }

        LocalPlayerPatch patch = container.getClientExecutor();
        if (patch == null) {
            return;
        }

        requestRegistration(patch, container);
    }

    public static void unregisterFromSkill(SkillContainer container) {
        if (container == null) {
            return;
        }
        if (container == pendingContainer
            || (container == activeContainer && !registrationPending)) {
            requestUnregistration();
        }
    }

    private static void requestRegistration(LocalPlayerPatch patch, SkillContainer container) {
        pendingPatch = patch;
        pendingContainer = container;
        registrationPending = true;
        unregistrationPending = false;
    }

    private static void requestUnregistration() {
        pendingPatch = null;
        pendingContainer = null;
        registrationPending = false;
        unregistrationPending = true;
    }

    private static void processRegistrationRequests() {
        if (unregistrationPending) {
            unregisterCurrent();
            unregistrationPending = false;
        }
        if (!registrationPending) {
            return;
        }

        LocalPlayerPatch patch = pendingPatch;
        SkillContainer container = pendingContainer;
        pendingPatch = null;
        pendingContainer = null;
        registrationPending = false;
        if (patch != null && container != null) {
            register(patch, container);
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
        currentSpiderClimbPriorityInput = false;
        lastSyncedInputX = Float.NaN;
        lastSyncedInputY = Float.NaN;
        lastSyncedCameraYaw = Float.NaN;
        lastSyncedSpiderClimbPriorityInput = null;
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
        currentCameraYaw = 0.0F;
        currentSpiderClimbPriorityInput = false;
        lastSyncedInputX = Float.NaN;
        lastSyncedInputY = Float.NaN;
        lastSyncedCameraYaw = Float.NaN;
        lastSyncedSpiderClimbPriorityInput = null;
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

    public static SkillSlot activeSkillSlot() {
        return activeContainer == null ? null : activeContainer.getSlot();
    }

    public static float[] readVanillaInput() {
        return ClientClimbInputSampler.readVanillaInput();
    }

    public static void syncInput(float inputX, float inputY) {
        currentInputX = inputX;
        currentInputY = inputY;
        currentCameraYaw = readCameraYaw();
        syncClientInputSkillData();
    }

    private static void onMovementInput(MovementInputEvent event) {
        boolean climbControlled = ClientClimbStateTracker.isLatched();
        boolean wallMode = ClientClimbStateTracker.isWallMode();
        boolean ceilingMode = ClientClimbStateTracker.isCeilingMode();
        Input input = event.getMovementInput();
        float[] sampled = ClientClimbInputSampler.sampleEventInput(input);
        currentInputX = sampled[0];
        currentInputY = sampled[1];
        currentCameraYaw = readCameraYaw();
        currentSpiderClimbPriorityInput = WomSpiderClimbClientCompat.shouldYieldToSpiderClimb(event);
        boolean spiderHandoffEligible = (wallMode
            && (ClientClimbStateTracker.state() == ClimbState.WALL_IDLE
                || ClientClimbStateTracker.state() == ClimbState.WALL_MOVE))
            || (ClientClimbStateTracker.isActionMode()
                && isSpiderInterruptibleMountAction(ClientClimbStateTracker.action()));
        boolean spiderHandoffRequested = spiderHandoffEligible
            && currentSpiderClimbPriorityInput;

        if (!climbControlled) {
            syncClientInputSkillData();
            return;
        }

        if (event.getPlayerPatch().isVanillaMode()) {
            event.getPlayerPatch().toEpicFightMode(true);
        }
        if (spiderHandoffRequested) {
            syncClientInputSkillData();
            return;
        }
        ClientClimbPrediction.suppressVanillaInput(input);
        if (!wallMode && !ceilingMode) {
            syncClientInputSkillData();
            return;
        }

        if (!event.getPlayerPatch().getEntityState().inaction()) {
            if (ceilingMode) {
                ClientClimbPrediction.applyCeilingMotion(currentInputX, currentInputY);
            } else {
                ClientClimbPrediction.applyWallMotion(currentInputX, currentInputY);
            }
        }
        syncClientInputSkillData();
    }

    private static boolean isSpiderInterruptibleMountAction(ClimbActionType action) {
        return action == ClimbActionType.WALL_MOUNT
            || action == ClimbActionType.JUMP_WALL_MOUNT
            || action == ClimbActionType.WALL_MOUNT_IDLE_BRIDGE;
    }

    public static void suppressLocalPlayerMovement() {
        ClientClimbPrediction.suppressLocalPlayerMovement();
    }

    private static void syncClientInputSkillData() {
        SkillContainer container = activeContainer;
        if (container == null) {
            return;
        }

        if (lastSyncedSpiderClimbPriorityInput == null
            || lastSyncedSpiderClimbPriorityInput.booleanValue() != currentSpiderClimbPriorityInput) {
            container.getDataManager().setDataSync(
                EpicAscentSkillDataKeys.SPIDER_CLIMB_PRIORITY_INPUT.get(),
                currentSpiderClimbPriorityInput
            );
            lastSyncedSpiderClimbPriorityInput = currentSpiderClimbPriorityInput;
        }

        if (Math.abs(currentInputX) + Math.abs(currentInputY) > 0.001F
            && Float.compare(lastSyncedCameraYaw, currentCameraYaw) != 0) {
            container.getDataManager().setDataSync(
                EpicAscentSkillDataKeys.CLIMB_INPUT_CAMERA_YAW.get(),
                currentCameraYaw
            );
            lastSyncedCameraYaw = currentCameraYaw;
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

    private static float readCameraYaw() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? 0.0F : mc.gameRenderer.getMainCamera().getYRot();
    }

}
