package com.tijon.epicascent.client;

import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import com.tijon.epicascent.climb2.movement.ClimbMovementProfile;
import com.tijon.epicascent.climb2.ClimbOrientation;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.climb2.action.ClimbMovementControlMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class ClientClimbPrediction {
    private static ClimbActionType lastControlledAction = ClimbActionType.NONE;

    private ClientClimbPrediction() {
    }

    public static void suppressVanillaInput(Input input) {
        clearInput(input);
        suppressLocalPlayerMovement();
    }

    public static void suppressLocalPlayerMovement() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        clearInput(mc.player.input);
        mc.player.xxa = 0.0F;
        mc.player.zza = 0.0F;
        mc.player.setJumping(false);
        mc.player.setShiftKeyDown(false);
        mc.player.setSprinting(false);
        if (mc.player.getAbilities().flying) {
            mc.player.getAbilities().flying = false;
            mc.player.onUpdateAbilities();
        }
    }

    public static void applyActionMovementControl(ClimbActionType action) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        ClimbActionType currentAction = action == null ? ClimbActionType.NONE : action;
        boolean actionChanged = currentAction != lastControlledAction;
        lastControlledAction = currentAction;
        if (currentAction == ClimbActionType.NONE) {
            return;
        }

        if (currentAction == ClimbActionType.LEDGE_CLIMB_UP && actionChanged) {
            mc.player.setDeltaMovement(Vec3.ZERO);
        }

        ClimbMovementControlMode mode = currentAction.movementControlMode();
        if (mode == ClimbMovementControlMode.TARGET_CORRECTION) {
            Vec3 anchor = ClientClimbStateTracker.anchorPos();
            if (anchor.lengthSqr() < 1.0E-6D) {
                mc.player.setDeltaMovement(Vec3.ZERO);
                return;
            }

            Vec3 delta = anchor.subtract(mc.player.position());
            double limit = ClimbMovementProfile.MOUNT_CORRECTION_LIMIT;
            mc.player.setDeltaMovement(new Vec3(
                Mth.clamp(delta.x, -limit, limit),
                Mth.clamp(delta.y, -limit, limit),
                Mth.clamp(delta.z, -limit, limit)
            ));
        } else if (mode == ClimbMovementControlMode.CLEAR && actionChanged) {
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
    }

    public static void applyLedgeDropPull(float elapsed) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientClimbStateTracker.isLedgeDropPullActive()) {
            return;
        }

        Vec3 startPos = ClientClimbStateTracker.ledgeDropPullStartPos();
        Vec3 targetPos = ClientClimbStateTracker.anchorPos();
        if (startPos.lengthSqr() < 1.0E-6D || targetPos.lengthSqr() < 1.0E-6D) {
            return;
        }

        float duration = Math.max(
            0.001F,
            EpicAscentAnimationConfig.LEDGE_DROP_PULL_END_TIME
                - EpicAscentAnimationConfig.LEDGE_DROP_CONTACT_TIME
        );
        double progress = Mth.clamp(
            (elapsed - EpicAscentAnimationConfig.LEDGE_DROP_CONTACT_TIME) / duration,
            0.0F,
            1.0F
        );
        Vec3 expectedPos = startPos.lerp(targetPos, progress);
        mc.player.setPos(expectedPos.x, expectedPos.y, expectedPos.z);
        mc.player.setDeltaMovement(Vec3.ZERO);
    }

    public static void applyWallMotion(float inputX, float inputY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        Vec3 wallNormal = ClientClimbStateTracker.wallNormal();
        if (wallNormal.lengthSqr() < 1.0E-6D) {
            mc.player.setDeltaMovement(Vec3.ZERO);
            return;
        }

        double x = Math.abs(inputX) < 0.15F ? 0.0D : inputX;
        double y = Math.abs(inputY) < 0.15F ? 0.0D : inputY;
        double length = Math.max(1.0D, Math.sqrt(x * x + y * y));
        Vec3 wallRight = wallRightAxis(wallNormal);
        Vec3 alongWall = wallRight.scale((x / length) * ClimbMovementProfile.SIDE_SPEED)
            .add(0.0D, (y / length) * ClimbMovementProfile.CLIMB_SPEED, 0.0D);
        Vec3 normalCorrection = normalDistanceCorrection(
            mc.player.position(),
            ClientClimbStateTracker.anchorPos(),
            wallNormal
        );
        mc.player.setDeltaMovement(alongWall.add(normalCorrection));
    }

    public static void applyCeilingMotion(float inputX, float inputY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        double x = Math.abs(inputX) < 0.15F ? 0.0D : inputX;
        double y = Math.abs(inputY) < 0.15F ? 0.0D : inputY;
        Vec3 direction = ClimbOrientation.ceilingInputWorldVector(mc.player.getYRot(), x, y);
        Vec3 horizontal = direction.scale(ClimbMovementProfile.CEILING_SPEED);
        Vec3 anchor = ClientClimbStateTracker.ceilingAnchorPos();
        double vertical = anchor.lengthSqr() < 1.0E-6D
            ? 0.0D
            : Mth.clamp(
                anchor.y - mc.player.getY(),
                -ClimbMovementProfile.CEILING_CORRECTION_LIMIT,
                ClimbMovementProfile.CEILING_CORRECTION_LIMIT
            );
        mc.player.setDeltaMovement(horizontal.add(0.0D, vertical, 0.0D));
    }

    private static void clearInput(Input input) {
        if (input != null) {
            input.leftImpulse = 0.0F;
            input.forwardImpulse = 0.0F;
            input.up = false;
            input.down = false;
            input.left = false;
            input.right = false;
            input.jumping = false;
            input.shiftKeyDown = false;
        }
    }

    private static Vec3 wallRightAxis(Vec3 wallNormal) {
        Vec3 side = new Vec3(0.0D, 1.0D, 0.0D).cross(wallNormal);
        return side.lengthSqr() < 1.0E-6D ? new Vec3(1.0D, 0.0D, 0.0D) : side.normalize();
    }

    private static Vec3 normalDistanceCorrection(Vec3 current, Vec3 anchor, Vec3 wallNormal) {
        Vec3 normal = ClimbOrientation.normalizeHorizontal(wallNormal);
        if (anchor.lengthSqr() < 1.0E-6D || normal.lengthSqr() < 1.0E-6D) {
            return Vec3.ZERO;
        }

        double correction = Mth.clamp(
            anchor.subtract(current).dot(normal),
            -ClimbMovementProfile.WALL_CORRECTION_LIMIT,
            ClimbMovementProfile.WALL_CORRECTION_LIMIT
        );
        return normal.scale(correction);
    }
}
