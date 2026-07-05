package com.tijon.epicascent.client;

import com.tijon.epicascent.climb2.ClimbActionType;
import com.tijon.epicascent.climb2.ClimbMovementProfile;
import com.tijon.epicascent.climb2.ClimbMovementMode;
import com.tijon.epicascent.climb2.ClimbOrientation;
import com.tijon.epicascent.climb2.ClimbSkillAction;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.client.CPSkillRequest;
import yesman.epicfight.skill.SkillSlots;

public final class ClientStepMovementPrediction {
    private static final double INPUT_DEADZONE = 0.15D;
    private static ClimbActionType eventAction = ClimbActionType.NONE;
    private static int nextEventStepTick;
    private static Vec3 eventSmoothDelta = Vec3.ZERO;
    private static int eventSmoothTicksRemaining;

    private ClientStepMovementPrediction() {
    }

    public static void tickEventContinuous(float inputX, float inputY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null
            || !ClientClimbStateTracker.isWallMode()
            || ClientClimbStateTracker.movementMode() != ClimbMovementMode.EVENT_CONTINUOUS) {
            resetEventContinuous();
            return;
        }
        LocalPlayer player = mc.player;

        boolean moving = Math.abs(inputX) >= INPUT_DEADZONE || Math.abs(inputY) >= INPUT_DEADZONE;
        if (!moving || eventSmoothTicksRemaining <= 0) {
            resetEventContinuous();
            return;
        }

        tickSmoothStep(player);
    }

    public static void resetEventContinuous() {
        eventAction = ClimbActionType.NONE;
        nextEventStepTick = 0;
        eventSmoothDelta = Vec3.ZERO;
        eventSmoothTicksRemaining = 0;
    }

    public static void apply(Entity entity, ClimbActionType action) {
        // Legacy ActionAnimation step prediction is disabled with the STEP movement mode removed.
    }

    public static void applyEventTrigger(Entity entity, ClimbActionType action) {
        Minecraft mc = Minecraft.getInstance();
        if (!(entity instanceof LocalPlayer player)
            || player != mc.player
            || action == null
            || !action.isStepMove()
            || !ClientClimbStateTracker.isWallMode()
            || ClientClimbStateTracker.movementMode() != ClimbMovementMode.EVENT_CONTINUOUS) {
            return;
        }

        if (eventSmoothTicksRemaining > 0) {
            return;
        }
        beginSmoothStep(player, action);
        sendEventStepTrigger(action);
    }

    private static void beginSmoothStep(LocalPlayer player, ClimbActionType action) {
        Vec3 wallNormal = ClientClimbStateTracker.wallNormal();
        Vec3 anchor = ClientClimbStateTracker.anchorPos();
        if (wallNormal.lengthSqr() < 1.0E-6D || anchor.lengthSqr() < 1.0E-6D) {
            resetEventContinuous();
            return;
        }

        StepMovePlan plan = planStepMove(player, action, wallNormal, anchor);
        if (plan == null) {
            resetEventContinuous();
            return;
        }

        eventSmoothDelta = plan.delta();
        eventSmoothTicksRemaining = Math.max(1, ClimbMovementProfile.EVENT_STEP_MOVE_TICKS);
        eventAction = action;
    }

    private static void tickSmoothStep(LocalPlayer player) {
        if (eventSmoothTicksRemaining <= 0 || eventSmoothDelta.lengthSqr() < 1.0E-8D) {
            eventSmoothDelta = Vec3.ZERO;
            eventSmoothTicksRemaining = 0;
            return;
        }

        Vec3 frameDelta = eventSmoothDelta.scale(1.0D / eventSmoothTicksRemaining);
        eventSmoothDelta = eventSmoothDelta.subtract(frameDelta);
        eventSmoothTicksRemaining--;
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        player.move(MoverType.SELF, frameDelta);
        player.setDeltaMovement(Vec3.ZERO);
        if (eventSmoothTicksRemaining <= 0) {
            eventSmoothDelta = Vec3.ZERO;
        }
    }

    private static StepMovePlan planStepMove(LocalPlayer player, ClimbActionType action, Vec3 wallNormal, Vec3 anchor) {
        if (action == null || !action.isStepMove()) {
            return null;
        }

        Vec3 step = stepVector(action.stepInputX(), action.stepInputY(), wallNormal);
        Vec3 predictedAnchor = anchor.add(step);
        Vec3 correction = normalDistanceCorrection(player.position().add(step), predictedAnchor, wallNormal);
        return new StepMovePlan(step, correction, step.add(correction), predictedAnchor);
    }

    private static Vec3 stepVector(double inputX, double inputY, Vec3 wallNormal) {
        double length = Math.max(1.0D, Math.sqrt(inputX * inputX + inputY * inputY));
        Vec3 wallRight = ClimbOrientation.wallRightAxis(wallNormal);
        return wallRight.scale((inputX / length) * ClimbMovementProfile.STEP_SIDE_DISTANCE)
            .add(0.0D, (inputY / length) * ClimbMovementProfile.STEP_VERTICAL_DISTANCE, 0.0D);
    }

    private static ClimbActionType stepActionForInput(double inputX, double inputY) {
        double x = Math.abs(inputX) < INPUT_DEADZONE ? 0.0D : inputX;
        double y = Math.abs(inputY) < INPUT_DEADZONE ? 0.0D : inputY;

        if (y > 0.0D && x < 0.0D) return ClimbActionType.STEP_UP_LEFT;
        if (y > 0.0D && x > 0.0D) return ClimbActionType.STEP_UP_RIGHT;
        if (y < 0.0D && x < 0.0D) return ClimbActionType.STEP_DOWN_LEFT;
        if (y < 0.0D && x > 0.0D) return ClimbActionType.STEP_DOWN_RIGHT;
        if (y > 0.0D) return ClimbActionType.STEP_UP;
        if (y < 0.0D) return ClimbActionType.STEP_DOWN;
        if (x < 0.0D) return ClimbActionType.STEP_LEFT;
        if (x > 0.0D) return ClimbActionType.STEP_RIGHT;
        return ClimbActionType.NONE;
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

    private static void sendEventStepTrigger(ClimbActionType action) {
        FriendlyByteBuf args = new FriendlyByteBuf(Unpooled.buffer());
        args.writeEnum(ClimbSkillAction.EVENT_WINDOW_MOVE);
        args.writeEnum(action);
        EpicFightNetworkManager.sendToServer(new CPSkillRequest(SkillSlots.MOVER, CPSkillRequest.WorkType.CAST, args));
    }

    private record StepMovePlan(Vec3 step, Vec3 correction, Vec3 delta, Vec3 predictedAnchor) {
    }
}
