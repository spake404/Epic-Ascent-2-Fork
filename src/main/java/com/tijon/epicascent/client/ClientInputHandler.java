package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbSkillAction;
import com.tijon.epicascent.climb2.ClimbState;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import org.lwjgl.glfw.GLFW;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPSkillRequest;
import yesman.epicfight.skill.SkillSlot;

@Mod.EventBusSubscriber(modid = TijonsEpicAscentMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientInputHandler {
    private static final float INPUT_SYNC_EPSILON = 0.001F;
    private static final int ACTION_INPUT_KEEPALIVE_TICKS = 3;
    private static boolean jumpWasDown;
    private static boolean numpad8WasDown;
    private static boolean dropSentForCurrentHold;
    private static float lastSyncedInputX;
    private static float lastSyncedInputY;
    private static int lastInputSyncTick;

    private ClientInputHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        ClientClimbStateTracker.refreshFromSkillData();
        ClientClimbCameraController.tick(Minecraft.getInstance());
        ClientClimbStateTracker.tickLocalFacing();
        ClientClimbPrediction.applyActionMovementControl(
            ClientClimbStateTracker.isActionMode() ? ClientClimbStateTracker.action() : null
        );
        ClientClimbInputBridge.ensureRegistered();

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            jumpWasDown = false;
            numpad8WasDown = false;
            dropSentForCurrentHold = false;
            resetInputSyncState();
            return;
        }

        if (!ClientClimbInputBridge.hasActiveSkill()) {
            jumpWasDown = mc.options.keyJump.isDown();
            resetInputSyncState();
            return;
        }

        boolean climbLatched = ClientClimbStateTracker.isLatched();
        boolean wallMode = ClientClimbStateTracker.isWallMode();
        float[] sampledInput = ClientClimbInputBridge.readVanillaInput();
        float inputX = sampledInput[0];
        float inputY = sampledInput[1];
        if (climbLatched && shouldSyncInput(inputX, inputY, ClientClimbStateTracker.isActionMode(), mc.player.tickCount)) {
            ClientClimbInputBridge.syncInput(inputX, inputY);
            lastSyncedInputX = inputX;
            lastSyncedInputY = inputY;
            lastInputSyncTick = mc.player.tickCount;
        } else if (!climbLatched) {
            resetInputSyncState();
        }

        boolean shiftDown = mc.options.keyShift.isDown();
        boolean jumpDown = mc.options.keyJump.isDown();
        boolean numpad8Down = GLFW.glfwGetKey(mc.getWindow().getWindow(), GLFW.GLFW_KEY_KP_8) == GLFW.GLFW_PRESS;
        if (numpad8Down && !numpad8WasDown) {
            sendSkillAction(ClimbSkillAction.TOGGLE_LEAP_CURVE, inputY, shiftDown);
        }

        boolean canLeap = climbLatched
            && wallMode
            && (ClientClimbStateTracker.state() == ClimbState.WALL_IDLE || ClientClimbStateTracker.state() == ClimbState.WALL_MOVE);
        if (jumpDown && !jumpWasDown && canLeap) {
            sendSkillAction(ClimbSkillAction.LEAP_UP, inputY, shiftDown);
        }

        boolean hasDropDownIntent = inputY <= -0.25F || mc.options.keyDown.isDown();
        boolean wantsDrop = wallMode;
        if (shiftDown && wantsDrop && hasDropDownIntent && !dropSentForCurrentHold) {
            sendSkillAction(ClimbSkillAction.DROP_DOWN, inputY, true);
            dropSentForCurrentHold = true;
        }
        // Only clear hold latch on SHIFT release (or if climb unlatches), so holding SHIFT
        // cannot retrigger drop again immediately after lock ends.
        if (!shiftDown || !wallMode) {
            dropSentForCurrentHold = false;
        }

        jumpWasDown = jumpDown;
        numpad8WasDown = numpad8Down;
    }

    private static void sendSkillAction(ClimbSkillAction action, float inputY, boolean shiftDown) {
        SkillSlot slot = ClientClimbInputBridge.activeSkillSlot();
        if (slot == null) {
            return;
        }

        FriendlyByteBuf args = new FriendlyByteBuf(Unpooled.buffer());
        args.writeEnum(action);
        args.writeFloat(inputY);
        args.writeBoolean(shiftDown);
        EpicFightNetworkManager.sendToServer(new CPSkillRequest(slot, CPSkillRequest.WorkType.CAST, args));
    }

    private static boolean shouldSyncInput(float inputX, float inputY, boolean actionMode, int tick) {
        boolean changed = Math.abs(inputX - lastSyncedInputX) > INPUT_SYNC_EPSILON
            || Math.abs(inputY - lastSyncedInputY) > INPUT_SYNC_EPSILON;
        boolean actionKeepAlive = actionMode && tick - lastInputSyncTick >= ACTION_INPUT_KEEPALIVE_TICKS;
        return changed || actionKeepAlive;
    }

    private static void resetInputSyncState() {
        lastSyncedInputX = 0.0F;
        lastSyncedInputY = 0.0F;
        lastInputSyncTick = 0;
    }
}
