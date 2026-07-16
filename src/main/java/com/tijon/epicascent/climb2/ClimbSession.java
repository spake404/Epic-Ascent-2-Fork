package com.tijon.epicascent.climb2;

import com.tijon.epicascent.climb2.action.ClimbActionContext;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.climb2.movement.LeapCurveMode;
import net.minecraft.world.phys.Vec3;

public final class ClimbSession {
    public ClimbMode mode = ClimbMode.NONE;
    public ClimbState state = ClimbState.NONE;
    public int stateTicks;
    public int lostWallTicks;
    public float inputX;
    public float inputY;
    public int inputExpiresAtTick;
    public Vec3 wallNormal = Vec3.ZERO;
    public Vec3 mountStartPos = Vec3.ZERO;
    public Vec3 mountTargetPos = Vec3.ZERO;
    public Vec3 anchorPos = Vec3.ZERO;
    public Vec3 candidateWallNormal = Vec3.ZERO;
    public int candidateWallTicks;
    public final ClimbActionContext action = new ClimbActionContext();
    public LeapCurveMode leapCurveMode = LeapCurveMode.EASE_OUT_CUBIC;
    public int ledgeDropHoldTicks;
    public WallContact ledgeDropContact;
    public int ledgeDropMissTicks;
    public boolean ledgeDropPlayedForHold;
    public boolean ledgeDropPending;
    public int ledgeDropStartTick;
    public boolean ledgeHangIdle;
    public boolean wallTransferIdleReverse;
    public boolean resumeChecked;
    public double previousFreeY = Double.NaN;
    public boolean lowWallJumpCandidate;
    public int lowWallJumpBlockX;
    public int lowWallJumpBlockZ;
    public double lowWallJumpTopY = Double.NaN;
    public int lowWallJumpExpiresAtTick;

    public ClimbMode mode() {
        return mode;
    }

    public ClimbState state() {
        return state;
    }

    public Vec3 wallNormal() {
        return wallNormal;
    }

    public Vec3 anchorPos() {
        return anchorPos;
    }

    public boolean isWallMode() {
        return mode == ClimbMode.WALL;
    }

    public boolean isActionMode() {
        return mode == ClimbMode.ACTION && action.isActive();
    }

    public boolean isClimbControlled() {
        return mode == ClimbMode.WALL || mode == ClimbMode.ACTION;
    }

    public void beginWall(ClimbState nextState) {
        mode = ClimbMode.WALL;
        state = nextState == null ? ClimbState.WALL_IDLE : nextState;
        stateTicks = 0;
        lostWallTicks = 0;
        action.clear();
        clearLowWallJumpCandidate();
    }

    public void beginAction(ClimbActionType type, int tick) {
        mode = ClimbMode.ACTION;
        ledgeDropPending = false;
        ledgeDropStartTick = 0;
        action.set(type, tick, wallNormal, anchorPos);
        stateTicks = 0;
        lostWallTicks = 0;
        ledgeDropHoldTicks = 0;
        ledgeDropContact = null;
        ledgeDropMissTicks = 0;
        ledgeDropPlayedForHold = false;
        ledgeHangIdle = false;
        wallTransferIdleReverse = false;
        clearLowWallJumpCandidate();
    }

    public void clearAction() {
        action.clear();
    }

    public void clearInputIfExpired(int tick) {
        if (inputExpiresAtTick > 0 && tick > inputExpiresAtTick) {
            inputX = 0.0F;
            inputY = 0.0F;
            inputExpiresAtTick = 0;
        }
    }

    public void clearInput() {
        inputX = 0.0F;
        inputY = 0.0F;
        inputExpiresAtTick = 0;
    }

    public void rememberLowWallJumpCandidate(int blockX, int blockZ, double wallTopY, int expiresAtTick) {
        lowWallJumpCandidate = true;
        lowWallJumpBlockX = blockX;
        lowWallJumpBlockZ = blockZ;
        lowWallJumpTopY = wallTopY;
        lowWallJumpExpiresAtTick = expiresAtTick;
    }

    public void clearLowWallJumpCandidate() {
        lowWallJumpCandidate = false;
        lowWallJumpBlockX = 0;
        lowWallJumpBlockZ = 0;
        lowWallJumpTopY = Double.NaN;
        lowWallJumpExpiresAtTick = 0;
    }

    public void resetRuntime() {
        mode = ClimbMode.NONE;
        state = ClimbState.NONE;
        stateTicks = 0;
        lostWallTicks = 0;
        clearInput();
        wallNormal = Vec3.ZERO;
        mountStartPos = Vec3.ZERO;
        mountTargetPos = Vec3.ZERO;
        anchorPos = Vec3.ZERO;
        candidateWallNormal = Vec3.ZERO;
        candidateWallTicks = 0;
        action.clear();
        ledgeDropHoldTicks = 0;
        ledgeDropContact = null;
        ledgeDropMissTicks = 0;
        ledgeDropPlayedForHold = false;
        ledgeHangIdle = false;
        wallTransferIdleReverse = false;
        previousFreeY = Double.NaN;
        clearLowWallJumpCandidate();
    }
}
