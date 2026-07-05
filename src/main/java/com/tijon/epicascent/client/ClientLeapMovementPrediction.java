package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbDebug;
import com.tijon.epicascent.climb2.ClimbMovementProfile;
import com.tijon.epicascent.climb2.ClimbOrientation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class ClientLeapMovementPrediction {
    private ClientLeapMovementPrediction() {
    }

    public static void apply(
        Entity entity,
        float prevElapsed,
        float elapsed,
        float moveStart,
        float moveEnd,
        float startSpeed,
        float endSpeed
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (!(entity instanceof LocalPlayer player) || player != mc.player || !ClientClimbStateTracker.isActionMode()) {
            return;
        }

        double verticalSpeed = leapVerticalSpeed(prevElapsed, elapsed, moveStart, moveEnd, startSpeed, endSpeed);
        Vec3 before = player.getDeltaMovement();
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        player.setDeltaMovement(new Vec3(0.0D, verticalSpeed, 0.0D));

        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] client leap prediction prevElapsed={} elapsed={} window={}-{} speed={}->{} pos={} wallNormal={} anchor={} normalOffset={} beforeDelta={} afterDelta={}",
                prevElapsed,
                elapsed,
                moveStart,
                moveEnd,
                startSpeed,
                endSpeed,
                player.position(),
                ClientClimbStateTracker.wallNormal(),
                ClientClimbStateTracker.anchorPos(),
                normalOffset(player.position(), ClientClimbStateTracker.anchorPos(), ClientClimbStateTracker.wallNormal()),
                before,
                player.getDeltaMovement()
            );
        }
    }

    public static void applyWallDistanceOnBegin(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (!(entity instanceof LocalPlayer player) || player != mc.player || !ClientClimbStateTracker.isActionMode()) {
            return;
        }

        Vec3 wallNormal = ClientClimbStateTracker.wallNormal();
        Vec3 anchor = ClientClimbStateTracker.anchorPos();
        Vec3 normalCorrection = normalDistanceCorrection(player.position(), anchor, wallNormal);
        Vec3 before = player.getDeltaMovement();
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        player.setDeltaMovement(new Vec3(0.0D, before.y, 0.0D).add(normalCorrection));

        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] client leap begin wall distance pos={} wallNormal={} anchor={} normalOffset={} normalCorrection={} beforeDelta={} afterDelta={}",
                player.position(),
                wallNormal,
                anchor,
                normalOffset(player.position(), anchor, wallNormal),
                normalCorrection,
                before,
                player.getDeltaMovement()
            );
        }
    }

    private static double leapVerticalSpeed(float prevElapsed, float elapsed, float moveStart, float moveEnd, float startSpeed, float endSpeed) {
        float frameStep = Math.max(0.0F, elapsed - prevElapsed);
        float sampleElapsed = Math.min(elapsed + frameStep, moveEnd);
        double duration = Math.max(0.001D, moveEnd - moveStart);
        double t = Mth.clamp((sampleElapsed - moveStart) / duration, 0.0D, 1.0D);
        double speedFactor = 1.0D - easeOutCubic(t);
        return Mth.lerp(speedFactor, endSpeed, startSpeed);
    }

    private static double easeOutCubic(double t) {
        double remaining = 1.0D - t;
        return 1.0D - remaining * remaining * remaining;
    }

    private static double normalOffset(Vec3 position, Vec3 anchor, Vec3 wallNormal) {
        Vec3 normal = ClimbOrientation.normalizeHorizontal(wallNormal);
        if (position == null || anchor == null || normal.lengthSqr() < 1.0E-6D || anchor.lengthSqr() < 1.0E-6D) {
            return 0.0D;
        }

        return anchor.subtract(position).dot(normal);
    }

    private static Vec3 normalDistanceCorrection(Vec3 position, Vec3 anchor, Vec3 wallNormal) {
        Vec3 normal = ClimbOrientation.normalizeHorizontal(wallNormal);
        if (position == null || anchor == null || normal.lengthSqr() < 1.0E-6D || anchor.lengthSqr() < 1.0E-6D) {
            return Vec3.ZERO;
        }

        double correction = Mth.clamp(
            anchor.subtract(position).dot(normal),
            -ClimbMovementProfile.WALL_CORRECTION_LIMIT,
            ClimbMovementProfile.WALL_CORRECTION_LIMIT
        );
        return normal.scale(correction);
    }
}
