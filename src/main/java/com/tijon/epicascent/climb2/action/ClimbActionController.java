package com.tijon.epicascent.climb2.action;

import com.tijon.epicascent.climb2.ClimbSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import yesman.epicfight.api.animation.property.AnimationEvent;
import yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public final class ClimbActionController {
    private static ClientLedgeDropPullHandler clientLedgeDropPullHandler = elapsed -> {
    };

    private ClimbActionController() {
    }

    public static void setClientLedgeDropPullHandler(ClientLedgeDropPullHandler handler) {
        clientLedgeDropPullHandler = handler == null ? elapsed -> {
        } : handler;
    }

    public static ActionAnimation attach(ActionAnimation animation, ClimbActionType action) {
        animation.addEvents(
            StaticAnimationProperty.ON_BEGIN_EVENTS,
            AnimationEvent.SimpleEvent.create((entitypatch, asset, params) -> onBegin(entitypatch, action), AnimationEvent.Side.SERVER)
        );
        animation.addEvents(
            StaticAnimationProperty.TICK_EVENTS,
            AnimationEvent.SimpleEvent.create((entitypatch, asset, params) -> onTick(entitypatch, action, asset), AnimationEvent.Side.BOTH)
        );
        animation.addEvents(
            StaticAnimationProperty.ON_END_EVENTS,
            AnimationEvent.SimpleEvent.create((entitypatch, asset, params) -> onEnd(entitypatch, action), AnimationEvent.Side.SERVER)
        );
        return animation;
    }

    public static ActionAnimation attachStepMoveEvent(ActionAnimation animation, ClimbActionType action, float time) {
        animation.addEvents(
            StaticAnimationProperty.TICK_EVENTS,
            AnimationEvent.InTimeEvent.create(time, (entitypatch, asset, params) -> onStepMove(entitypatch, action), AnimationEvent.Side.BOTH)
        );
        return animation;
    }

    private static void onBegin(LivingEntityPatch<?> entitypatch, ClimbActionType action) {
        ServerPlayer player = serverPlayer(entitypatch);
        if (player != null) {
            ClimbSystem.onAnimationActionBegin(player, action);
        }
    }

    private static void onTick(
        LivingEntityPatch<?> entitypatch,
        ClimbActionType action,
        yesman.epicfight.api.asset.AssetAccessor<? extends yesman.epicfight.api.animation.types.StaticAnimation> animation
    ) {
        entitypatch.getAnimator().getPlayer(animation).ifPresent(animationPlayer ->
            onAnimationPlayerTick(
                entitypatch,
                action,
                animationPlayer.getPrevElapsedTime(),
                animationPlayer.getElapsedTime()
            )
        );
    }

    private static void onAnimationPlayerTick(
        LivingEntityPatch<?> entitypatch,
        ClimbActionType action,
        float prevElapsed,
        float elapsed
    ) {
        ServerPlayer player = serverPlayer(entitypatch);
        if (player != null) {
            ClimbSystem.onAnimationActionTick(player, action, prevElapsed, elapsed);
            return;
        }
        if (action == ClimbActionType.LEDGE_DROP_DOWN && entitypatch.getOriginal().level().isClientSide) {
            runClientLedgeDropPull(elapsed);
        }
    }

    private static void runClientLedgeDropPull(float elapsed) {
        clientLedgeDropPullHandler.apply(elapsed);
    }

    private static void onEnd(LivingEntityPatch<?> entitypatch, ClimbActionType action) {
        ServerPlayer player = serverPlayer(entitypatch);
        if (player != null) {
            ClimbSystem.onAnimationActionEnd(player, action);
        }
    }

    private static ServerPlayer serverPlayer(LivingEntityPatch<?> entitypatch) {
        Entity entity = entitypatch.getOriginal();
        return entity instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    private static void onStepMove(LivingEntityPatch<?> entitypatch, ClimbActionType action) {
        ServerPlayer player = serverPlayer(entitypatch);
        if (player == null) {
            return;
        }

        ClimbSystem.debugStep(player, "animation step event action={} tick={} pos={}",
            action,
            player.tickCount,
            player.position()
        );
        ClimbSystem.onStepMove(player, action);
    }

    @FunctionalInterface
    public interface ClientLedgeDropPullHandler {
        void apply(float elapsed);
    }

}
