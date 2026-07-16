package com.tijon.epicascent.animation;

import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LinkAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

final class LedgeDropIdleBridgeAnimation extends ActionAnimation {
    private final float bridgeDuration;

    LedgeDropIdleBridgeAnimation(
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
        Pose pose = super.getPoseByTime(entitypatch, 0.0F, partialTicks);
        lockRootTranslation(pose);
        return pose;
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
            var targetRoot = targetPose.get("Root").copy();
            lockRootTranslation(targetRoot.translation());
            lockedPose.putJointData("Root", targetRoot);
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

    private static void lockRootTranslation(Pose pose) {
        if (pose.hasTransform("Root")) {
            lockRootTranslation(pose.get("Root").translation());
        }
    }

    private static void lockRootTranslation(yesman.epicfight.api.utils.math.Vec3f translation) {
        translation.set(
            EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_X,
            EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_Y,
            EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_Z
        );
    }
}
