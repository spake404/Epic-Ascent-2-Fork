package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

final class ClientStepMovementBridge {
    private static Method applyMethod;
    private static Method applyEventTriggerMethod;
    private static boolean lookupFailed;

    private ClientStepMovementBridge() {
    }

    static void apply(Entity entity, ClimbActionType action) {
        Method method = applyMethod();
        if (method == null) {
            return;
        }

        try {
            method.invoke(null, entity, action);
        } catch (IllegalAccessException | InvocationTargetException exception) {
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] client step prediction failed", exception);
            }
        }
    }

    static void applyEventTrigger(Entity entity, ClimbActionType action) {
        Method method = applyEventTriggerMethod();
        if (method == null) {
            return;
        }

        try {
            method.invoke(null, entity, action);
        } catch (IllegalAccessException | InvocationTargetException exception) {
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] client event step trigger failed", exception);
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
            Class<?> type = Class.forName("com.tijon.epicascent.client.ClientStepMovementPrediction");
            applyMethod = type.getMethod("apply", Entity.class, ClimbActionType.class);
            return applyMethod;
        } catch (ClassNotFoundException | NoSuchMethodException exception) {
            lookupFailed = true;
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] client step prediction unavailable", exception);
            }
            return null;
        }
    }

    private static Method applyEventTriggerMethod() {
        if (lookupFailed) {
            return null;
        }

        if (applyEventTriggerMethod != null) {
            return applyEventTriggerMethod;
        }

        try {
            Class<?> type = Class.forName("com.tijon.epicascent.client.ClientStepMovementPrediction");
            applyEventTriggerMethod = type.getMethod("applyEventTrigger", Entity.class, ClimbActionType.class);
            return applyEventTriggerMethod;
        } catch (ClassNotFoundException | NoSuchMethodException exception) {
            lookupFailed = true;
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug("[epicascent:climb2] client event step trigger unavailable", exception);
            }
            return null;
        }
    }
}
