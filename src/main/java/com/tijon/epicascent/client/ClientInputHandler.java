package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbMovementMode;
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
import yesman.epicfight.skill.SkillSlots;

@Mod.EventBusSubscriber(modid = TijonsEpicAscentMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientInputHandler {
    private static boolean jumpWasDown;
    private static boolean numpad8WasDown;
    private static boolean numpad9WasDown;
    private static boolean dropSentForCurrentHold;

    private ClientInputHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        ClientClimbStateTracker.refreshFromSkillData();
        ClientClimbStateTracker.tickLocalFacing();
        ClientClimbInputBridge.ensureRegistered();

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            jumpWasDown = false;
            numpad8WasDown = false;
            numpad9WasDown = false;
            dropSentForCurrentHold = false;
            return;
        }

        if (!ClientClimbInputBridge.hasActiveSkill()) {
            jumpWasDown = mc.options.keyJump.isDown();
            return;
        }

        boolean climbLatched = ClientClimbStateTracker.isWallMode();
        float[] sampledInput = climbLatched
            ? new float[] {ClientClimbInputBridge.currentInputX(), ClientClimbInputBridge.currentInputY()}
            : ClientClimbInputBridge.readVanillaInput();
        float inputX = sampledInput[0];
        float inputY = sampledInput[1];

        boolean shiftDown = mc.options.keyShift.isDown();
        boolean jumpDown = mc.options.keyJump.isDown();
        boolean numpad8Down = GLFW.glfwGetKey(mc.getWindow().getWindow(), GLFW.GLFW_KEY_KP_8) == GLFW.GLFW_PRESS;
        boolean numpad9Down = GLFW.glfwGetKey(mc.getWindow().getWindow(), GLFW.GLFW_KEY_KP_9) == GLFW.GLFW_PRESS;
        if (numpad8Down && !numpad8WasDown) {
            sendSkillAction(ClimbSkillAction.TOGGLE_LEAP_CURVE, inputY, shiftDown);
        }
        if (numpad9Down && !numpad9WasDown) {
            sendSkillAction(ClimbSkillAction.TOGGLE_MOVEMENT_MODE, inputY, shiftDown);
        }

        boolean canLeap = climbLatched
            && (ClientClimbStateTracker.state() == ClimbState.WALL_IDLE || ClientClimbStateTracker.state() == ClimbState.WALL_MOVE);
        if (jumpDown && !jumpWasDown && canLeap) {
            sendSkillAction(ClimbSkillAction.LEAP_UP, inputY, shiftDown);
        }

        boolean hasDropDownIntent = inputY <= -0.25F || mc.options.keyDown.isDown();
        boolean wantsDrop = climbLatched;
        if (shiftDown && wantsDrop && hasDropDownIntent && !dropSentForCurrentHold) {
            sendSkillAction(ClimbSkillAction.DROP_DOWN, inputY, true);
            dropSentForCurrentHold = true;
        }
        // Only clear hold latch on SHIFT release (or if climb unlatches), so holding SHIFT
        // cannot retrigger drop again immediately after lock ends.
        if (!shiftDown || !ClientClimbStateTracker.isWallMode()) {
            dropSentForCurrentHold = false;
        }

        if (climbLatched && ClientClimbStateTracker.movementMode() == ClimbMovementMode.EVENT_CONTINUOUS) {
            ClientStepMovementPrediction.tickEventContinuous(inputX, inputY);
        } else {
            ClientStepMovementPrediction.resetEventContinuous();
        }

        jumpWasDown = jumpDown;
        numpad8WasDown = numpad8Down;
        numpad9WasDown = numpad9Down;
    }

    private static void sendSkillAction(ClimbSkillAction action, float inputY, boolean shiftDown) {
        FriendlyByteBuf args = new FriendlyByteBuf(Unpooled.buffer());
        args.writeEnum(action);
        args.writeFloat(inputY);
        args.writeBoolean(shiftDown);
        EpicFightNetworkManager.sendToServer(new CPSkillRequest(SkillSlots.MOVER, CPSkillRequest.WorkType.CAST, args));
    }
}
