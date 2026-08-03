package com.tijon.epicascent.compat.wom.client;

import com.tijon.epicascent.compat.wom.WomSpiderClimbCompat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraftforge.fml.ModList;
import yesman.epicfight.api.client.input.InputManager;
import yesman.epicfight.api.client.input.action.MinecraftInputAction;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.entity.eventlistener.MovementInputEvent;

import java.lang.reflect.Method;
import java.util.Locale;

public final class WomSpiderClimbClientCompat {
    private static final String EPM_MOD_ID = "epic_parcool_momentum";

    private WomSpiderClimbClientCompat() {
    }

    public static boolean shouldYieldToSpiderClimb(MovementInputEvent event) {
        PlayerPatch<?> playerPatch = event == null ? null : event.getPlayerPatch();
        if (!WomSpiderClimbCompat.hasSpiderTechniques(playerPatch)) {
            return false;
        }
        if (!ModList.get().isLoaded(EPM_MOD_ID)) {
            return sprintDown();
        }

        return switch (readEpmMode()) {
            case DEFAULT, WOM -> sprintDown();
            case PARCOOL -> horizontalWallRunDown() && forwardDown(event);
            case UNKNOWN -> false;
        };
    }

    private static boolean sprintDown() {
        return InputManager.isActionActive(MinecraftInputAction.SPRINT);
    }

    private static boolean forwardDown(MovementInputEvent event) {
        Input input = event == null ? null : event.getMovementInput();
        if (input != null && input.up) {
            return true;
        }

        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.options != null && minecraft.options.keyUp.isDown();
    }

    private static EpmMode readEpmMode() {
        Method method = EpmReflection.MODE_METHOD;
        if (method == null) {
            return EpmMode.UNKNOWN;
        }

        try {
            Object mode = method.invoke(null);
            return mode == null
                ? EpmMode.UNKNOWN
                : EpmMode.valueOf(mode.toString().toUpperCase(Locale.ROOT));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return EpmMode.UNKNOWN;
        }
    }

    private static boolean horizontalWallRunDown() {
        Method method = EpmReflection.HORIZONTAL_WALL_RUN_KEY_METHOD;
        if (method == null) {
            return false;
        }

        try {
            Object key = method.invoke(null);
            return key instanceof KeyMapping keyMapping && keyMapping.isDown();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    private static Method resolveMethod(String className, String methodName) {
        try {
            return Class.forName(
                className,
                false,
                WomSpiderClimbClientCompat.class.getClassLoader()
            ).getMethod(methodName);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static final class EpmReflection {
        private static final Method MODE_METHOD = resolveMethod(
            "dev.spake404.epm.config.EPMConfig",
            "spiderTechniquesWallRunMode"
        );
        private static final Method HORIZONTAL_WALL_RUN_KEY_METHOD = resolveMethod(
            "com.alrex.parcool.client.input.KeyBindings",
            "getKeyHorizontalWallRun"
        );
    }

    private enum EpmMode {
        DEFAULT,
        PARCOOL,
        WOM,
        UNKNOWN
    }
}
