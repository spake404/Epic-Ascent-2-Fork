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

final class WallMountIdleBridgeAnimation extends ActionAnimation {
    private final float bridgeDuration;

    WallMountIdleBridgeAnimation(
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
        Pose lockedPose = copyPose(sourcePose);
        Pose targetPose = getRawPose(0.0F);
        if (targetPose.hasTransform("Root")) {
            lockedPose.putJointData("Root", targetPose.get("Root").copy());
        }
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:wall_mount_debug] stage=bridge_link side={} source={} pos={} sourceRoot={} targetRoot={} modelYawO={} modelYaw={} duration={}",
                entitypatch.isLogicalClient() ? "client" : "server",
                fromAnimation.get().getClass().getSimpleName(),
                entitypatch.getOriginal().position(),
                sourcePose.hasTransform("Root") ? sourcePose.get("Root").translation() : null,
                targetPose.hasTransform("Root") ? targetPose.get("Root").translation() : null,
                entitypatch.getYRotO(),
                entitypatch.getYRot(),
                bridgeDuration
            );
        }
        entitypatch.setYRotO(entitypatch.getYRot());
        super.setLinkAnimation(
            fromAnimation,
            lockedPose,
            isOnSameLayer,
            convertTimeModifier,
            entitypatch,
            linkAnimation
        );
    }

    private static Pose copyPose(Pose sourcePose) {
        Pose copiedPose = new Pose();
        sourcePose.getJointTransformData().forEach((jointName, transform) ->
            copiedPose.putJointData(jointName, transform.copy())
        );
        return copiedPose;
    }
}
