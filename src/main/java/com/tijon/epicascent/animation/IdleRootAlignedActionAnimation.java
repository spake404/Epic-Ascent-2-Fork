package com.tijon.epicascent.animation;

import net.minecraft.util.Mth;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LinkAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.function.Supplier;

final class IdleRootAlignedActionAnimation extends ActionAnimation {
    private final Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle;
    private final Vec3f targetRootOverride;
    private final float targetBasisDegrees;
    private final float alignStart;
    private final float alignEnd;

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd
    ) {
        super(transitionTime, accessor, armature);
        this.targetIdle = targetIdle;
        this.targetRootOverride = null;
        this.targetBasisDegrees = targetBasisDegrees;
        this.alignStart = alignStart;
        this.alignEnd = alignEnd;
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Vec3f targetRootOverride,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd
    ) {
        super(transitionTime, accessor, armature);
        this.targetIdle = null;
        this.targetRootOverride = targetRootOverride.copy();
        this.targetBasisDegrees = targetBasisDegrees;
        this.alignStart = alignStart;
        this.alignEnd = alignEnd;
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
        if (targetRootOverride != null) {
            entitypatch.setYRotO(entitypatch.getYRot());
        }
        super.setLinkAnimation(
            fromAnimation,
            sourcePose,
            isOnSameLayer,
            convertTimeModifier,
            entitypatch,
            linkAnimation
        );
    }

    @Override
    public void correctRootJoint(
        DynamicAnimation animation,
        Pose pose,
        LivingEntityPatch<?> entitypatch,
        float time,
        float partialTicks
    ) {
        super.correctRootJoint(animation, pose, entitypatch, time, partialTicks);
        Vec3f offset;
        if (targetRootOverride != null) {
            offset = targetRootOverride.copy();
        } else {
            AssetAccessor<? extends StaticAnimation> targetAccessor = targetIdle.get();
            if (targetAccessor == null) {
                return;
            }

            Pose targetPose = targetAccessor.get().getRawPose(0.0F);
            if (!targetPose.hasTransform("Root")) {
                return;
            }
            offset = targetPose.get("Root").translation().copy();
        }

        float duration = Math.max(0.001F, alignEnd - alignStart);
        float progress = Mth.clamp((time - alignStart) / duration, 0.0F, 1.0F);
        progress = progress * progress * (3.0F - 2.0F * progress);
        if (Math.abs(targetBasisDegrees) > 1.0E-4F) {
            offset.rotateDegree(Vec3f.Y_AXIS, targetBasisDegrees);
        }
        Vec3f rootTranslation = pose.orElseEmpty("Root").translation();
        if (targetRootOverride != null) {
            rootTranslation.set(
                rootTranslation.x + (offset.x - rootTranslation.x) * progress,
                rootTranslation.y + (offset.y - rootTranslation.y) * progress,
                rootTranslation.z + (offset.z - rootTranslation.z) * progress
            );
        } else {
            rootTranslation.add(
                offset.x * progress,
                offset.y * progress,
                offset.z * progress
            );
        }
    }
}
