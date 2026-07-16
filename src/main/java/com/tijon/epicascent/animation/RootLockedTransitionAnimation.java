package com.tijon.epicascent.animation;

import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LinkAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.function.Supplier;

final class RootLockedTransitionAnimation extends StaticAnimation {
    private final Supplier<AssetAccessor<? extends StaticAnimation>> lockedSource;
    private final Vec3f targetRootOverride;

    RootLockedTransitionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<StaticAnimation> accessor,
        AssetAccessor<? extends Armature> armature
    ) {
        this(transitionTime, accessor, armature, () -> EpicAscentAnimations.WALL_TRANSFER_LEFT, null);
    }

    RootLockedTransitionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<StaticAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> lockedSource,
        Vec3f targetRootOverride
    ) {
        super(transitionTime, true, accessor, armature);
        this.lockedSource = lockedSource;
        this.targetRootOverride = targetRootOverride == null ? null : targetRootOverride.copy();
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
        boolean lockRoot = shouldLockRoot(fromAnimation);
        Pose linkSourcePose = lockRoot
            ? lockRootToTargetPose(sourcePose)
            : sourcePose;
        if (lockRoot) {
            entitypatch.setYRotO(entitypatch.getYRot());
        }
        super.setLinkAnimation(
            fromAnimation,
            linkSourcePose,
            isOnSameLayer,
            convertTimeModifier,
            entitypatch,
            linkAnimation
        );
    }

    private boolean shouldLockRoot(AssetAccessor<? extends DynamicAnimation> animation) {
        AssetAccessor<? extends StaticAnimation> source = lockedSource.get();
        return source != null && animation.get() == source.get();
    }

    private Pose lockRootToTargetPose(Pose sourcePose) {
        Pose lockedPose = new Pose();
        sourcePose.getJointTransformData().forEach((jointName, transform) ->
            lockedPose.putJointData(jointName, transform.copy())
        );

        Pose targetPose = getRawPose(0.0F);
        if (targetPose.hasTransform("Root")) {
            var targetRoot = targetPose.get("Root").copy();
            if (targetRootOverride != null) {
                targetRoot.translation().set(
                    targetRootOverride.x,
                    targetRootOverride.y,
                    targetRootOverride.z
                );
            }
            lockedPose.putJointData("Root", targetRoot);
        }
        return lockedPose;
    }
}
