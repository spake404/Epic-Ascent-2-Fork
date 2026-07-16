package com.tijon.epicascent.animation;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbDebug;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LinkAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.function.ToDoubleFunction;

public final class WallTransferIdleBridgeAnimation extends ActionAnimation {
    private static ToDoubleFunction<LivingEntityPatch<?>> clientTargetYawResolver = entitypatch -> Double.NaN;
    private final float bridgeDuration;

    public static void setClientTargetYawResolver(ToDoubleFunction<LivingEntityPatch<?>> resolver) {
        clientTargetYawResolver = resolver == null ? entitypatch -> Double.NaN : resolver;
    }

    WallTransferIdleBridgeAnimation(
        float bridgeDuration,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature
    ) {
        super(bridgeDuration, accessor, armature);
        this.bridgeDuration = bridgeDuration;
    }

    @Override
    public float getTotalTime() {
        return bridgeDuration;
    }

    @Override
    public Pose getPoseByTime(LivingEntityPatch<?> entitypatch, float time, float partialTicks) {
        return super.getPoseByTime(entitypatch, 0.0F, partialTicks);
    }

    @Override
    public void correctRootJoint(
        DynamicAnimation animation,
        Pose pose,
        LivingEntityPatch<?> entitypatch,
        float time,
        float partialTicks
    ) {
    }

    @Override
    public void setLinkAnimation(
        AssetAccessor<? extends DynamicAnimation> fromAnimation,
        Pose sourcePose,
        boolean isOnSameLayer,
        float convertTimeModifier,
        LivingEntityPatch<?> entitypatch,
        LinkAnimation linkAnimation
    ) {
        float targetYaw = syncClientTargetYaw(entitypatch);
        Pose lockedPose = lockRootToTargetPose(sourcePose);
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
            "[epicascent:wall_transfer_debug] side={} stage=bridge_link source={} modelYawO={} modelYaw={} targetYaw={} duration={}",
            entitypatch.isLogicalClient() ? "client" : "server",
            fromAnimation.get().getClass().getSimpleName(),
            entitypatch.getYRotO(),
            entitypatch.getYRot(),
            targetYaw,
            bridgeDuration
            );
        }
        super.setLinkAnimation(
            fromAnimation,
            lockedPose,
            isOnSameLayer,
            convertTimeModifier,
            entitypatch,
            linkAnimation
        );
    }

    private static float syncClientTargetYaw(LivingEntityPatch<?> entitypatch) {
        if (!entitypatch.isLogicalClient() || !(entitypatch instanceof PlayerPatch<?> playerPatch)) {
            return Float.NaN;
        }

        float targetYaw = (float) clientTargetYawResolver.applyAsDouble(entitypatch);
        if (!Float.isFinite(targetYaw)) {
            return Float.NaN;
        }

        playerPatch.setYRotO(targetYaw);
        playerPatch.setModelYRot(targetYaw, false);
        return targetYaw;
    }

    private Pose lockRootToTargetPose(Pose sourcePose) {
        Pose lockedPose = new Pose();
        sourcePose.getJointTransformData().forEach((jointName, transform) ->
            lockedPose.putJointData(jointName, transform.copy())
        );

        Pose targetPose = getRawPose(0.0F);
        if (targetPose.hasTransform("Root")) {
            lockedPose.putJointData("Root", targetPose.get("Root").copy());
        }
        return lockedPose;
    }
}
