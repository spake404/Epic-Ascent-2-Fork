package com.tijon.epicascent.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;

public final class ClientClimbStateTracker {
    private static final int POST_LOCK_SMOOTH_TICKS = 8;
    private static boolean latched;
    private static boolean dismounting;
    private static boolean inputLocked;
    private static boolean hardSnapAnchor;
    private static Vec3 wallNormal = Vec3.ZERO;
    private static Vec3 anchorPos = Vec3.ZERO;
    private static Vec3 prevAnchorPos = Vec3.ZERO;
    private static int postLockSmoothTicks;

    private ClientClimbStateTracker() {
    }

    public static void applySync(
        boolean latchedNow,
        boolean dismountingNow,
        boolean inputLockedNow,
        boolean hardSnapAnchorNow,
        Vec3 normal,
        Vec3 anchorPosNow
    ) {
        if (inputLockedNow) {
            postLockSmoothTicks = POST_LOCK_SMOOTH_TICKS;
        } else if (postLockSmoothTicks > 0) {
            postLockSmoothTicks--;
        }
        latched = latchedNow;
        dismounting = dismountingNow;
        inputLocked = inputLockedNow;
        hardSnapAnchor = hardSnapAnchorNow;
        wallNormal = normal == null ? Vec3.ZERO : normal;
        prevAnchorPos = anchorPos;
        anchorPos = anchorPosNow == null ? Vec3.ZERO : anchorPosNow;
    }

    public static void tickLocalVisualLock() {
        if (!latched || wallNormal.lengthSqr() < 1.0E-6D) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }

        if (anchorPos.lengthSqr() > 1.0E-6D) {
            Vec3 current = player.position();
            double distSqr = current.distanceToSqr(anchorPos);
            boolean preserveSmooth = inputLocked || postLockSmoothTicks > 0;
            // Never hard-snap during/just-after leap lock; keep continuous camera motion.
            if (dismounting || hardSnapAnchor) {
                player.setPos(anchorPos.x, anchorPos.y, anchorPos.z);
            } else if (distSqr > 1.0E-4D) {
                double dy = anchorPos.y - current.y;
                // Quicker continuous follow from first-to-last leap root motion.
                double followAlpha;
                if (preserveSmooth) {
                    followAlpha = dy > 0.18D ? 0.985D : (dy > 0.04D ? 0.955D : 0.86D);
                } else {
                    followAlpha = dy > 0.18D ? 0.92D : (dy > 0.04D ? 0.82D : 0.58D);
                }
                Vec3 blended = current.lerp(anchorPos, followAlpha);
                player.setPos(blended.x, blended.y, blended.z);
            }
            if (dismounting || inputLocked) {
                player.setDeltaMovement(Vec3.ZERO);
            }
        }

        Vec3 intoWall = wallNormal.scale(-1.0D);
        float yaw = (float) (Mth.atan2(intoWall.x, intoWall.z) * (180.0D / Math.PI));
        // Lock body only; keep camera/head free while latched.
        player.setYBodyRot(yaw);
        player.yBodyRotO = yaw;
    }

    public static boolean isLatched() {
        return latched;
    }

    public static boolean isDismounting() {
        return dismounting;
    }

    public static boolean isInputLocked() {
        return inputLocked;
    }
}
