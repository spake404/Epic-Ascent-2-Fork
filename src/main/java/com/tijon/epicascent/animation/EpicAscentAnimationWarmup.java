package com.tijon.epicascent.animation;

import com.tijon.epicascent.TijonsEpicAscentMod;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.StaticAnimation;

public final class EpicAscentAnimationWarmup {
    private static StaticAnimation warmedClimbIdle;
    private static StaticAnimation warmedWallMount;
    private static StaticAnimation warmedWallMountBridge;
    private static StaticAnimation warmedWallTransferRightBridge;

    private EpicAscentAnimationWarmup() {
    }

    public static synchronized boolean warmCoreAnimations() {
        try {
            StaticAnimation climbIdle = resolve(EpicAscentAnimations.CLIMB_IDLE, "CLIMB_IDLE");
            StaticAnimation wallMount = resolve(EpicAscentAnimations.WALL_MOUNT, "WALL_MOUNT");
            StaticAnimation wallMountBridge = resolve(
                EpicAscentAnimations.WALL_MOUNT_IDLE_BRIDGE,
                "WALL_MOUNT_IDLE_BRIDGE"
            );
            StaticAnimation wallTransferRightBridge = resolve(
                EpicAscentAnimations.WALL_TRANSFER_RIGHT_IDLE_BRIDGE,
                "WALL_TRANSFER_RIGHT_IDLE_BRIDGE"
            );

            if (climbIdle == warmedClimbIdle
                && wallMount == warmedWallMount
                && wallMountBridge == warmedWallMountBridge
                && wallTransferRightBridge == warmedWallTransferRightBridge) {
                return true;
            }

            long startedAt = System.nanoTime();
            climbIdle.getAnimationClip();
            wallMount.getAnimationClip();
            wallMountBridge.getAnimationClip();
            wallTransferRightBridge.getAnimationClip();

            warmedClimbIdle = climbIdle;
            warmedWallMount = wallMount;
            warmedWallMountBridge = wallMountBridge;
            warmedWallTransferRightBridge = wallTransferRightBridge;

            TijonsEpicAscentMod.LOGGER.debug(
                "Warmed Wall Mount animation clips in {} ms",
                (System.nanoTime() - startedAt) / 1_000_000L
            );
            return true;
        } catch (RuntimeException exception) {
            TijonsEpicAscentMod.LOGGER.error("Failed to warm Wall Mount animation clips", exception);
            return false;
        }
    }

    private static StaticAnimation resolve(
        AnimationManager.AnimationAccessor<? extends StaticAnimation> accessor,
        String name
    ) {
        if (accessor == null) {
            throw new IllegalStateException(name + " is not registered");
        }

        StaticAnimation animation = accessor.get();
        if (animation == null) {
            throw new IllegalStateException(name + " is unavailable");
        }
        return animation;
    }
}
