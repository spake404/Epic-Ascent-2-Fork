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
import java.util.function.ToDoubleFunction;

final class IdleRootAlignedActionAnimation extends ActionAnimation {
    private final Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle;
    private final Vec3f targetRootOverride;
    private final boolean interpolateToTargetRoot;
    private final boolean lockHorizontalToTargetRoot;
    private final boolean interpolateVerticalToTargetRoot;
    private final Vec3f rootVisualOffset;
    private final ToDoubleFunction<LivingEntityPatch<?>> rootVisualOffsetYProvider;
    private final float rootVisualOffsetFadeInStart;
    private final float rootVisualOffsetFadeInEnd;
    private final boolean fadeRootVisualOffsetDuringAlignment;
    private final float targetBasisDegrees;
    private final float alignStart;
    private final float alignEnd;
    private volatile StaticAnimation cachedTargetAnimation;
    private volatile Vec3f cachedTargetRoot;

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd
    ) {
        this(
            transitionTime,
            accessor,
            armature,
            targetIdle,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            false,
            false,
            false
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        boolean interpolateToTargetRoot
    ) {
        this(
            transitionTime,
            accessor,
            armature,
            targetIdle,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            interpolateToTargetRoot,
            false,
            false
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        boolean interpolateToTargetRoot,
        boolean lockHorizontalToTargetRoot
    ) {
        this(
            transitionTime,
            accessor,
            armature,
            targetIdle,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            interpolateToTargetRoot,
            lockHorizontalToTargetRoot,
            false
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        boolean interpolateToTargetRoot,
        boolean lockHorizontalToTargetRoot,
        boolean interpolateVerticalToTargetRoot
    ) {
        this(
            transitionTime,
            accessor,
            armature,
            targetIdle,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            interpolateToTargetRoot,
            lockHorizontalToTargetRoot,
            interpolateVerticalToTargetRoot,
            null
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        boolean interpolateToTargetRoot,
        boolean lockHorizontalToTargetRoot,
        boolean interpolateVerticalToTargetRoot,
        Vec3f rootVisualOffset
    ) {
        this(
            transitionTime,
            accessor,
            armature,
            targetIdle,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            interpolateToTargetRoot,
            lockHorizontalToTargetRoot,
            interpolateVerticalToTargetRoot,
            rootVisualOffset,
            false
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> targetIdle,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        boolean interpolateToTargetRoot,
        boolean lockHorizontalToTargetRoot,
        boolean interpolateVerticalToTargetRoot,
        Vec3f rootVisualOffset,
        boolean fadeRootVisualOffsetDuringAlignment
    ) {
        super(transitionTime, accessor, armature);
        this.targetIdle = targetIdle;
        this.targetRootOverride = null;
        this.interpolateToTargetRoot = interpolateToTargetRoot;
        this.lockHorizontalToTargetRoot = lockHorizontalToTargetRoot;
        this.interpolateVerticalToTargetRoot = interpolateVerticalToTargetRoot;
        this.targetBasisDegrees = targetBasisDegrees;
        this.alignStart = alignStart;
        this.alignEnd = alignEnd;
        this.rootVisualOffset = rootVisualOffset == null ? new Vec3f() : rootVisualOffset.copy();
        this.rootVisualOffsetYProvider = null;
        this.rootVisualOffsetFadeInStart = 0.0F;
        this.rootVisualOffsetFadeInEnd = 0.0F;
        this.fadeRootVisualOffsetDuringAlignment = fadeRootVisualOffsetDuringAlignment;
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
        this(
            transitionTime,
            accessor,
            armature,
            targetRootOverride,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            null
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Vec3f targetRootOverride,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        Vec3f rootVisualOffset
    ) {
        this(
            transitionTime,
            accessor,
            armature,
            targetRootOverride,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            rootVisualOffset,
            false
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Vec3f targetRootOverride,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        Vec3f rootVisualOffset,
        boolean fadeRootVisualOffsetDuringAlignment
    ) {
        this(
            transitionTime,
            accessor,
            armature,
            targetRootOverride,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            rootVisualOffset,
            fadeRootVisualOffsetDuringAlignment,
            null
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Vec3f targetRootOverride,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        Vec3f rootVisualOffset,
        boolean fadeRootVisualOffsetDuringAlignment,
        ToDoubleFunction<LivingEntityPatch<?>> rootVisualOffsetYProvider
    ) {
        this(
            transitionTime,
            accessor,
            armature,
            targetRootOverride,
            targetBasisDegrees,
            alignStart,
            alignEnd,
            rootVisualOffset,
            fadeRootVisualOffsetDuringAlignment,
            rootVisualOffsetYProvider,
            0.0F,
            0.0F
        );
    }

    IdleRootAlignedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Vec3f targetRootOverride,
        float targetBasisDegrees,
        float alignStart,
        float alignEnd,
        Vec3f rootVisualOffset,
        boolean fadeRootVisualOffsetDuringAlignment,
        ToDoubleFunction<LivingEntityPatch<?>> rootVisualOffsetYProvider,
        float rootVisualOffsetFadeInStart,
        float rootVisualOffsetFadeInEnd
    ) {
        super(transitionTime, accessor, armature);
        this.targetIdle = null;
        this.targetRootOverride = targetRootOverride.copy();
        this.interpolateToTargetRoot = true;
        this.lockHorizontalToTargetRoot = false;
        this.interpolateVerticalToTargetRoot = false;
        this.targetBasisDegrees = targetBasisDegrees;
        this.alignStart = alignStart;
        this.alignEnd = alignEnd;
        this.rootVisualOffset = rootVisualOffset == null ? new Vec3f() : rootVisualOffset.copy();
        this.rootVisualOffsetYProvider = rootVisualOffsetYProvider;
        this.rootVisualOffsetFadeInStart = rootVisualOffsetFadeInStart;
        this.rootVisualOffsetFadeInEnd = rootVisualOffsetFadeInEnd;
        this.fadeRootVisualOffsetDuringAlignment = fadeRootVisualOffsetDuringAlignment;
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
        if (interpolateToTargetRoot) {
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
        float duration = Math.max(0.001F, alignEnd - alignStart);
        float progress = Mth.clamp((time - alignStart) / duration, 0.0F, 1.0F);
        progress = progress * progress * (3.0F - 2.0F * progress);
        Vec3f offset;
        if (targetRootOverride != null) {
            offset = targetRootOverride.copy();
        } else {
            offset = targetRoot();
            if (offset == null) {
                applyRootVisualOffset(pose.orElseEmpty("Root").translation(), entitypatch, time, progress);
                return;
            }
        }

        if (Math.abs(targetBasisDegrees) > 1.0E-4F) {
            offset.rotateDegree(Vec3f.Y_AXIS, targetBasisDegrees);
        }
        Vec3f rootTranslation = pose.orElseEmpty("Root").translation();
        if (lockHorizontalToTargetRoot) {
            rootTranslation.x = offset.x;
            rootTranslation.z = offset.z;
            if (interpolateVerticalToTargetRoot) {
                rootTranslation.y += (offset.y - rootTranslation.y) * progress;
            }
            applyRootVisualOffset(rootTranslation, entitypatch, time, progress);
            return;
        }
        if (interpolateToTargetRoot) {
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
        applyRootVisualOffset(rootTranslation, entitypatch, time, progress);
    }

    private void applyRootVisualOffset(
        Vec3f rootTranslation,
        LivingEntityPatch<?> entitypatch,
        float time,
        float alignmentProgress
    ) {
        float fadeInProgress = rootVisualOffsetFadeInEnd > rootVisualOffsetFadeInStart
            ? Mth.clamp(
                (time - rootVisualOffsetFadeInStart)
                    / (rootVisualOffsetFadeInEnd - rootVisualOffsetFadeInStart),
                0.0F,
                1.0F
            )
            : 1.0F;
        fadeInProgress = fadeInProgress * fadeInProgress * (3.0F - 2.0F * fadeInProgress);
        float fadeOutScale = fadeRootVisualOffsetDuringAlignment ? 1.0F - alignmentProgress : 1.0F;
        float scale = fadeInProgress * fadeOutScale;
        float offsetY = rootVisualOffsetYProvider == null
            ? rootVisualOffset.y
            : (float) rootVisualOffsetYProvider.applyAsDouble(entitypatch);
        rootTranslation.add(
            rootVisualOffset.x * scale,
            offsetY * scale,
            rootVisualOffset.z * scale
        );
    }

    private Vec3f targetRoot() {
        AssetAccessor<? extends StaticAnimation> targetAccessor = targetIdle.get();
        if (targetAccessor == null) {
            return null;
        }

        StaticAnimation targetAnimation = targetAccessor.get();
        Vec3f targetRoot = cachedTargetRoot;
        if (targetAnimation != cachedTargetAnimation || targetRoot == null) {
            targetRoot = cacheTargetRoot(targetAnimation);
        }
        return targetRoot == null ? null : targetRoot.copy();
    }

    private synchronized Vec3f cacheTargetRoot(StaticAnimation targetAnimation) {
        if (targetAnimation == cachedTargetAnimation && cachedTargetRoot != null) {
            return cachedTargetRoot;
        }

        Pose targetPose = targetAnimation.getRawPose(0.0F);
        if (!targetPose.hasTransform("Root")) {
            return null;
        }

        cachedTargetAnimation = targetAnimation;
        cachedTargetRoot = targetPose.get("Root").translation().copy();
        return cachedTargetRoot;
    }
}
