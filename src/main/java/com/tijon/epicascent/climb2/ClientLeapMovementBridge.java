package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

final class ClientLeapMovementBridge {
    private static Method applyMethod;
    private static Method wallDistanceMethod;
    private static boolean lookupFailed;

    private ClientLeapMovementBridge() {
    }

    static void apply(Entity entity, float prevElapsed, float elapsed, float moveStart, float moveEnd, float startSpeed, float endSpeed) {
        Method method = applyMethod();
        if (method == null) {
            return;
        }

        try {
            method.invoke(null, entity, prevElapsed, elapsed, moveStart, moveEnd, startSpeed, endSpeed);
        } catch (IllegalAccessException | InvocationTargetException exception) {
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] client leap prediction failed", exception);
            }
        }
    }

    static void applyWallDistanceOnBegin(Entity entity) {
        Method method = wallDistanceMethod();
        if (method == null) {
            return;
        }

        try {
            method.invoke(null, entity);
        } catch (IllegalAccessException | InvocationTargetException exception) {
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] client leap wall distance prediction failed", exception);
            }
        }
    }

    private static Method applyMethod() {
        if (lookupFailed) {
            return null;
        }

        if (applyMethod != null) {
            return applyMethod;
        }

        try {
            Class<?> type = Class.forName("com.tijon.epicascent.client.ClientLeapMovementPrediction");
            applyMethod = type.getMethod(
                "apply",
                Entity.class,
                float.class,
                float.class,
                float.class,
                float.class,
                float.class,
                float.class
            );
            return applyMethod;
        } catch (ClassNotFoundException | NoSuchMethodException exception) {
            lookupFailed = true;
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] client leap prediction unavailable", exception);
            }
            return null;
        }
    }

    private static Method wallDistanceMethod() {
        if (lookupFailed) {
            return null;
        }

        if (wallDistanceMethod != null) {
            return wallDistanceMethod;
        }

        try {
            Class<?> type = Class.forName("com.tijon.epicascent.client.ClientLeapMovementPrediction");
            wallDistanceMethod = type.getMethod(
                "applyWallDistanceOnBegin",
                Entity.class
            );
            return wallDistanceMethod;
        } catch (ClassNotFoundException | NoSuchMethodException exception) {
            lookupFailed = true;
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] client leap wall distance prediction unavailable", exception);
            }
            return null;
        }
    }

}
