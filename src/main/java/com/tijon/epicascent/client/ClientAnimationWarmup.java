package com.tijon.epicascent.client;

import com.tijon.epicascent.animation.EpicAscentAnimationWarmup;
import net.minecraft.client.Minecraft;

final class ClientAnimationWarmup {
    private static boolean requested = true;

    private ClientAnimationWarmup() {
    }

    static void request() {
        requested = true;
    }

    static void warmNow() {
        requested = !EpicAscentAnimationWarmup.warmCoreAnimations();
    }

    static void tick() {
        if (requested && Minecraft.getInstance().player != null) {
            warmNow();
        }
    }
}
