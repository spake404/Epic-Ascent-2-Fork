package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.network.C2SClimbActionPacket;
import com.tijon.epicascent.network.C2SClimbInputPacket;
import com.tijon.epicascent.network.ModNet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TijonsEpicAscentMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientInputHandler {
    private static final boolean DEBUG_FORCE_LEAP_DROP_ALWAYS_TRUE = false;
    private static boolean jumpWasDown;
    private static boolean shiftWasDown;
    private static boolean dropSentForCurrentHold;
    private static int lastInputMask = -1;
    private static int lastProbeTick = Integer.MIN_VALUE;
    private static float lastSentX;
    private static float lastSentY;
    private static int lastSentTick = Integer.MIN_VALUE;

    private ClientInputHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        ClientClimbStateTracker.tickLocalVisualLock();

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            jumpWasDown = false;
            shiftWasDown = false;
            dropSentForCurrentHold = false;
            lastInputMask = -1;
            lastProbeTick = Integer.MIN_VALUE;
            return;
        }

        int inputMask = 0;
        if (mc.options.keyUp.isDown()) {
            inputMask |= 1;
        }
        if (mc.options.keyLeft.isDown()) {
            inputMask |= 2;
        }
        if (mc.options.keyDown.isDown()) {
            inputMask |= 4;
        }
        if (mc.options.keyRight.isDown()) {
            inputMask |= 8;
        }
        if (mc.options.keyJump.isDown()) {
            inputMask |= 16;
        }
        if (mc.options.keyShift.isDown()) {
            inputMask |= 32;
        }
        if (mc.options.keySprint.isDown()) {
            inputMask |= 64;
        }

        int gameTick = mc.player.tickCount;
        float keyInputX = ((inputMask & 8) != 0 ? 1.0F : 0.0F) + ((inputMask & 2) != 0 ? -1.0F : 0.0F);
        float keyInputY = ((inputMask & 1) != 0 ? 1.0F : 0.0F) + ((inputMask & 4) != 0 ? -1.0F : 0.0F);
        float analogX = 0.0F;
        float analogY = 0.0F;
        if (mc.player.input != null) {
            analogX = mc.player.input.leftImpulse;
            analogY = mc.player.input.forwardImpulse;
        }
        float inputX = Math.abs(keyInputX) > 0.001F ? keyInputX : analogX;
        float inputY = Math.abs(keyInputY) > 0.001F ? keyInputY : analogY;
        inputX = Math.max(-1.0F, Math.min(1.0F, inputX));
        inputY = Math.max(-1.0F, Math.min(1.0F, inputY));
        if (inputX != lastSentX || inputY != lastSentY || gameTick - lastSentTick >= 1) {
            ModNet.CHANNEL.sendToServer(new C2SClimbInputPacket(inputX, inputY));
            lastSentX = inputX;
            lastSentY = inputY;
            lastSentTick = gameTick;
        }

        // While wall-latched, aggressively suppress vanilla local movement prediction.
        // This prevents camera turn/input coupling from visually sliding the player on the wall.
        if (ClientClimbStateTracker.isLatched()) {
            if (mc.player.input != null) {
                mc.player.input.leftImpulse = 0.0F;
                mc.player.input.forwardImpulse = 0.0F;
                // Fully suppress vanilla locomotion/jump/sneak state while wall-latched.
                mc.player.input.up = false;
                mc.player.input.down = false;
                mc.player.input.left = false;
                mc.player.input.right = false;
                mc.player.input.jumping = false;
                mc.player.input.shiftKeyDown = false;
            }
            mc.player.xxa = 0.0F;
            mc.player.zza = 0.0F;
            mc.player.setJumping(false);
            mc.player.setShiftKeyDown(false);
            mc.player.setSprinting(false);
            if (mc.player.getAbilities().flying) {
                mc.player.getAbilities().flying = false;
                mc.player.onUpdateAbilities();
            }
            Vec3 motion = mc.player.getDeltaMovement();
            mc.player.setDeltaMovement(0.0D, motion.y, 0.0D);
        }

        if (inputMask != lastInputMask || gameTick - lastProbeTick >= 20) {
            TijonsEpicAscentMod.LOGGER.info(
                "[epicascent:input] tick={} keys={} x={} y={} latched={} dismounting={} locked={} upDown={} downDown={} leftDown={} rightDown={}",
                gameTick,
                formatKeys(inputMask),
                inputX,
                inputY,
                ClientClimbStateTracker.isLatched(),
                ClientClimbStateTracker.isDismounting(),
                ClientClimbStateTracker.isInputLocked(),
                mc.options.keyUp.isDown(),
                mc.options.keyDown.isDown(),
                mc.options.keyLeft.isDown(),
                mc.options.keyRight.isDown()
            );
            lastInputMask = inputMask;
            lastProbeTick = gameTick;
        }

        boolean jumpDown = mc.options.keyJump.isDown();
        boolean shiftDown = mc.options.keyShift.isDown();
        boolean wantsLeap = ClientClimbStateTracker.isLatched() && !ClientClimbStateTracker.isInputLocked();
        if (jumpDown && !jumpWasDown && wantsLeap) {
            ModNet.CHANNEL.sendToServer(new C2SClimbActionPacket(C2SClimbActionPacket.Action.LEAP, inputY, shiftDown));
        }

        boolean hasDropDownIntent = inputY <= -0.25F || mc.options.keyDown.isDown();
        boolean wantsDrop = ClientClimbStateTracker.isLatched() && !ClientClimbStateTracker.isInputLocked();
        // Fire drop when SHIFT is held with downward intent.
        // This makes hold and tap behavior equivalent while still sending only one request per qualifying hold.
        if (shiftDown && wantsDrop && !dropSentForCurrentHold) {
            ModNet.CHANNEL.sendToServer(new C2SClimbActionPacket(C2SClimbActionPacket.Action.DROP, inputY, shiftDown));
            dropSentForCurrentHold = true;
        }
        // Only clear hold latch on SHIFT release (or if climb unlatches), so holding SHIFT
        // cannot retrigger drop again immediately after lock ends.
        if (!shiftDown || !ClientClimbStateTracker.isLatched()) {
            dropSentForCurrentHold = false;
        }
        if ((jumpDown && !jumpWasDown) || (shiftDown && !shiftWasDown)) {
            TijonsEpicAscentMod.LOGGER.info(
                "[epicascent:input] action_edge jump={} shift={} upCombo={} downCombo={} latched={} y={} dropDownIntent={}",
                jumpDown && !jumpWasDown,
                shiftDown && !shiftWasDown,
                wantsLeap,
                wantsDrop,
                ClientClimbStateTracker.isLatched(),
                inputY,
                hasDropDownIntent
            );
        }

        if (ClientClimbStateTracker.isLatched() && ClientClimbStateTracker.isInputLocked()) {
            // Keep local prediction from injecting movement while server is in an uninterruptible clip.
            mc.player.xxa = 0.0F;
            mc.player.zza = 0.0F;
            if (mc.player.input != null) {
                mc.player.input.leftImpulse = 0.0F;
                mc.player.input.forwardImpulse = 0.0F;
                mc.player.input.jumping = false;
                mc.player.input.shiftKeyDown = false;
            }
            mc.player.setJumping(false);
            mc.player.setShiftKeyDown(false);
        }

        jumpWasDown = jumpDown;
        shiftWasDown = shiftDown;
    }

    private static String formatKeys(int mask) {
        StringBuilder out = new StringBuilder();
        if ((mask & 1) != 0) out.append("W,");
        if ((mask & 2) != 0) out.append("A,");
        if ((mask & 4) != 0) out.append("S,");
        if ((mask & 8) != 0) out.append("D,");
        if ((mask & 16) != 0) out.append("SPACE,");
        if ((mask & 32) != 0) out.append("SHIFT,");
        if ((mask & 64) != 0) out.append("SPRINT,");
        if (out.length() == 0) {
            return "none";
        }
        out.setLength(out.length() - 1);
        return out.toString();
    }
}
