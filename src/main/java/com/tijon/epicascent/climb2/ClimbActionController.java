package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import yesman.epicfight.api.animation.property.AnimationEvent;
import yesman.epicfight.api.animation.property.AnimationParameters;
import yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public final class ClimbActionController {
    private ClimbActionController() {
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

    public static ActionAnimation attachLeapMovementEvent(
        ActionAnimation animation,
        float start,
        float end,
        float startSpeed,
        float endSpeed,
        float wallStickSpeed
    ) {
        AnimationEvent.E5<Float, Float, Float, Float, Float> leapMovement = ClimbActionController::onLeapMovement;
        animation.addEvents(
            StaticAnimationProperty.TICK_EVENTS,
            AnimationEvent.InPeriodEvent.create(
                start,
                end,
                leapMovement,
                AnimationEvent.Side.BOTH
            ).params(start, end, startSpeed, endSpeed, wallStickSpeed)
        );
        return animation;
    }

    public static ActionAnimation attachLeapWallDistanceBeginEvent(ActionAnimation animation) {
        animation.addEvents(
            StaticAnimationProperty.ON_BEGIN_EVENTS,
            AnimationEvent.SimpleEvent.create((entitypatch, asset, params) -> onLeapWallDistanceBegin(entitypatch), AnimationEvent.Side.BOTH)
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

    public static StaticAnimation attachEventContinuousMoveTrigger(
        StaticAnimation animation,
        ClimbEventStepProfiles.Trigger trigger
    ) {
        animation.addEvents(
            StaticAnimationProperty.TICK_EVENTS,
            AnimationEvent.InTimeEvent.create(
                trigger.timeSeconds(),
                (entitypatch, asset, params) -> onEventContinuousTrigger(entitypatch, trigger),
                AnimationEvent.Side.BOTH
            )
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
        ServerPlayer player = serverPlayer(entitypatch);
        if (player == null) {
            return;
        }

        entitypatch.getAnimator().getPlayer(animation).ifPresent(animationPlayer ->
            ClimbSystem.onAnimationActionTick(
                player,
                action,
                animationPlayer.getPrevElapsedTime(),
                animationPlayer.getElapsedTime()
            )
        );
    }

    private static void onLeapMovement(
        LivingEntityPatch<?> entitypatch,
        AssetAccessor<? extends StaticAnimation> animation,
        AnimationParameters<Float, Float, Float, Float, Float, Void, Void, Void, Void, Void> params
    ) {
        ServerPlayer player = serverPlayer(entitypatch);
        if (player == null) {
            onClientLeapMovement(entitypatch, animation, params);
            return;
        }

        entitypatch.getAnimator().getPlayer(animation).ifPresent(animationPlayer ->
            ClimbSystem.onLeapAnimationMove(
                player,
                animationPlayer.getPrevElapsedTime(),
                animationPlayer.getElapsedTime(),
                params.first(),
                params.second(),
                params.third(),
                params.fourth(),
                params.fifth()
            )
        );

        if (ClimbDebug.ENABLED && entitypatch.getAnimator().getPlayer(animation).isEmpty()) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] leap event has no animation player player={}",
                player.getGameProfile().getName()
            );
        }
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
            ClientStepMovementBridge.apply(entitypatch.getOriginal(), action);
            return;
        }

        ClimbSystem.debugStep(player, "animation step event action={} tick={} pos={}",
            action,
            player.tickCount,
            player.position()
        );
        ClimbSystem.onStepMove(player, action);
    }

    private static void onEventContinuousTrigger(
        LivingEntityPatch<?> entitypatch,
        ClimbEventStepProfiles.Trigger trigger
    ) {
        ServerPlayer player = serverPlayer(entitypatch);
        if (player == null) {
            ClientStepMovementBridge.applyEventTrigger(entitypatch.getOriginal(), trigger.action());
            return;
        }

        ClimbSystem.onEventContinuousAnimationTrigger(player, trigger.action());
    }

    private static void onLeapWallDistanceBegin(LivingEntityPatch<?> entitypatch) {
        ServerPlayer player = serverPlayer(entitypatch);
        if (player == null) {
            ClientLeapMovementBridge.applyWallDistanceOnBegin(entitypatch.getOriginal());
            return;
        }

        ClimbSystem.onLeapWallDistanceBegin(player);
    }

    private static void onClientLeapMovement(
        LivingEntityPatch<?> entitypatch,
        AssetAccessor<? extends StaticAnimation> animation,
        AnimationParameters<Float, Float, Float, Float, Float, Void, Void, Void, Void, Void> params
    ) {
        entitypatch.getAnimator().getPlayer(animation).ifPresentOrElse(
            animationPlayer -> ClientLeapMovementBridge.apply(
                entitypatch.getOriginal(),
                animationPlayer.getPrevElapsedTime(),
                animationPlayer.getElapsedTime(),
                params.first(),
                params.second(),
                params.third(),
                params.fourth()
            ),
            () -> {
                if (ClimbDebug.ENABLED) {
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:climb2] client leap event has no animation player entity={}",
                        entitypatch.getOriginal().getName().getString()
                    );
                }
            }
        );
    }
}
