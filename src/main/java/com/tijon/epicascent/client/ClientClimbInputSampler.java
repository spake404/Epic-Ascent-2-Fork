package com.tijon.epicascent.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;

public final class ClientClimbInputSampler {
    private ClientClimbInputSampler() {
    }

    public static float[] readVanillaInput() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return new float[] {0.0F, 0.0F};
        }

        float keyInputX = (mc.options.keyRight.isDown() ? 1.0F : 0.0F) + (mc.options.keyLeft.isDown() ? -1.0F : 0.0F);
        float keyInputY = (mc.options.keyUp.isDown() ? 1.0F : 0.0F) + (mc.options.keyDown.isDown() ? -1.0F : 0.0F);

        Input input = mc.player.input;
        float analogX = input == null ? 0.0F : input.leftImpulse;
        float analogY = input == null ? 0.0F : input.forwardImpulse;
        return new float[] {
            clampInput(Math.abs(keyInputX) > 0.001F ? keyInputX : analogX),
            clampInput(Math.abs(keyInputY) > 0.001F ? keyInputY : analogY)
        };
    }

    public static float[] sampleEventInput(Input input) {
        float keyInputX = 0.0F;
        float keyInputY = 0.0F;
        if (input != null) {
            keyInputX = (input.right ? 1.0F : 0.0F) + (input.left ? -1.0F : 0.0F);
            keyInputY = (input.up ? 1.0F : 0.0F) + (input.down ? -1.0F : 0.0F);
        }

        float analogX = input == null ? 0.0F : input.leftImpulse;
        float analogY = input == null ? 0.0F : input.forwardImpulse;
        return new float[] {
            clampInput(Math.abs(keyInputX) > 0.001F ? keyInputX : analogX),
            clampInput(Math.abs(keyInputY) > 0.001F ? keyInputY : analogY)
        };
    }

    private static float clampInput(float value) {
        return Math.max(-1.0F, Math.min(1.0F, value));
    }
}
