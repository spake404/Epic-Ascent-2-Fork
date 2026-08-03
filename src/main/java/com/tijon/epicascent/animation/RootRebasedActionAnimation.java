package com.tijon.epicascent.animation;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbDebug;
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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

final class RootRebasedActionAnimation extends ActionAnimation {
    private final Supplier<AssetAccessor<? extends StaticAnimation>> baseSource;
    private final Vec3f rootVisualOffset;
    private final float entryRootBlendDuration;
    private final Map<RootOffsetKey, Vec3f> entryRootOffsets = new ConcurrentHashMap<>();
    private volatile StaticAnimation cachedBaseAnimation;
    private volatile Vec3f cachedBaseRoot;
    private float lastDebugLogTime = -1.0F;

    RootRebasedActionAnimation(
        float transitionTime,
        AnimationManager.AnimationAccessor<? extends ActionAnimation> accessor,
        AssetAccessor<? extends Armature> armature,
        Supplier<AssetAccessor<? extends StaticAnimation>> baseSource,
        Vec3f rootVisualOffset,
        float entryRootBlendDuration
    ) {
        super(transitionTime, accessor, armature);
        this.baseSource = baseSource;
        this.rootVisualOffset = rootVisualOffset == null ? new Vec3f() : rootVisualOffset.copy();
        this.entryRootBlendDuration = Math.max(0.0F, entryRootBlendDuration);
    }

    @Override
    public void correctRootJoint(
        DynamicAnimation animation,
        Pose pose,
        LivingEntityPatch<?> entitypatch,
        float time,
        float partialTicks
    ) {
        if (animation.isLinkAnimation()) {
            return;
        }

        if (!pose.hasTransform("Root")) {
            return;
        }

        Vec3f base = baseRoot();
        Vec3f translation = pose.orElseEmpty("Root").translation();
        if (base != null) {
            translation.add(-base.x, -base.y, -base.z);
        }
        translation.add(rootVisualOffset.x, rootVisualOffset.y, rootVisualOffset.z);
        RootOffsetKey key = rootOffsetKey(entitypatch);
        Vec3f entryOffset = entryRootOffsets.get(key);
        float entryOffsetScale = entryRootOffsetScale(time);
        if (entryOffset != null) {
            translation.add(
                entryOffset.x * entryOffsetScale,
                entryOffset.y * entryOffsetScale,
                entryOffset.z * entryOffsetScale
            );
            if (entryOffsetScale <= 1.0E-4F) {
                entryRootOffsets.remove(key, entryOffset);
            }
        }

        if (ClimbDebug.ENABLED && (time < lastDebugLogTime || time - lastDebugLogTime >= 0.5F)) {
            lastDebugLogTime = time;
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:root_rebased] anim={} side={} time={} base={} entryOffset={} entryScale={} root={} entityPos={}",
                getRegistryName(),
                entitypatch.isLogicalClient() ? "client" : "server",
                time,
                base,
                entryOffset,
                entryOffsetScale,
                translation,
                entitypatch.getOriginal().position()
            );
        }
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
        Pose linkSourcePose = copyPose(sourcePose);
        Vec3f sourceRoot = sourcePose.hasTransform("Root")
            ? sourcePose.get("Root").translation().copy()
            : null;
        Vec3f targetRoot = correctedRoot(getRawPose(0.0F));
        RootOffsetKey key = rootOffsetKey(entitypatch);
        Vec3f entryOffset = null;
        if (entryRootBlendDuration > 0.0F && sourceRoot != null && targetRoot != null) {
            entryOffset = sourceRoot.copy();
            entryOffset.add(-targetRoot.x, -targetRoot.y, -targetRoot.z);
            if (isNearlyZero(entryOffset)) {
                entryRootOffsets.remove(key);
                entryOffset = null;
            } else {
                entryRootOffsets.put(key, entryOffset);
            }
        } else {
            entryRootOffsets.remove(key);
        }
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:root_rebased] link anim={} side={} from={} sourceRoot={} targetRoot={} entryOffset={} blendDuration={} entityPos={}",
                getRegistryName(),
                entitypatch.isLogicalClient() ? "client" : "server",
                fromAnimation.get().getClass().getSimpleName(),
                sourceRoot,
                targetRoot,
                entryOffset,
                entryRootBlendDuration,
                entitypatch.getOriginal().position()
            );
        }
        entitypatch.setYRotO(entitypatch.getYRot());
        super.setLinkAnimation(
            fromAnimation,
            linkSourcePose,
            isOnSameLayer,
            convertTimeModifier,
            entitypatch,
            linkAnimation
        );
    }

    private Vec3f correctedRoot(Pose pose) {
        if (!pose.hasTransform("Root")) {
            return null;
        }

        Vec3f translation = pose.get("Root").translation().copy();
        Vec3f base = baseRoot();
        if (base != null) {
            translation.add(-base.x, -base.y, -base.z);
        }
        translation.add(rootVisualOffset.x, rootVisualOffset.y, rootVisualOffset.z);
        return translation;
    }

    private float entryRootOffsetScale(float time) {
        if (entryRootBlendDuration <= 0.0F) {
            return 0.0F;
        }
        float progress = Mth.clamp(time / entryRootBlendDuration, 0.0F, 1.0F);
        float eased = progress * progress * (3.0F - 2.0F * progress);
        return 1.0F - eased;
    }

    private static RootOffsetKey rootOffsetKey(LivingEntityPatch<?> entitypatch) {
        return new RootOffsetKey(
            entitypatch.getOriginal().getUUID(),
            entitypatch.isLogicalClient()
        );
    }

    private static boolean isNearlyZero(Vec3f value) {
        return Math.abs(value.x) < 1.0E-5F
            && Math.abs(value.y) < 1.0E-5F
            && Math.abs(value.z) < 1.0E-5F;
    }

    private Vec3f baseRoot() {
        AssetAccessor<? extends StaticAnimation> accessor = baseSource.get();
        if (accessor == null || accessor.get() == null) {
            return null;
        }

        StaticAnimation baseAnimation = accessor.get();
        Vec3f baseRootValue = cachedBaseRoot;
        if (baseAnimation != cachedBaseAnimation || baseRootValue == null) {
            baseRootValue = cacheBaseRoot(baseAnimation);
        }
        return baseRootValue == null ? null : baseRootValue.copy();
    }

    private synchronized Vec3f cacheBaseRoot(StaticAnimation baseAnimation) {
        if (baseAnimation == cachedBaseAnimation && cachedBaseRoot != null) {
            return cachedBaseRoot;
        }

        Pose basePose = baseAnimation.getRawPose(0.0F);
        if (!basePose.hasTransform("Root")) {
            return null;
        }

        cachedBaseAnimation = baseAnimation;
        cachedBaseRoot = basePose.get("Root").translation().copy();
        return cachedBaseRoot;
    }

    private static Pose copyPose(Pose sourcePose) {
        Pose copiedPose = new Pose();
        sourcePose.getJointTransformData().forEach((jointName, transform) ->
            copiedPose.putJointData(jointName, transform.copy())
        );
        return copiedPose;
    }

    private record RootOffsetKey(UUID entityId, boolean logicalClient) {
    }
}
