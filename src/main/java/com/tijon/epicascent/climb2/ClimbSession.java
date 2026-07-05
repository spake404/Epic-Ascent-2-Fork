package com.tijon.epicascent.climb2;

import net.minecraft.world.phys.Vec3;

public final class ClimbSession {
    ClimbMode mode = ClimbMode.NONE;
    ClimbState state = ClimbState.NONE;
    int stateTicks;
    int lostWallTicks;
    float inputX;
    float inputY;
    int inputExpiresAtTick;
    Vec3 wallNormal = Vec3.ZERO;
    Vec3 mountStartPos = Vec3.ZERO;
    Vec3 mountTargetPos = Vec3.ZERO;
    Vec3 anchorPos = Vec3.ZERO;
    Vec3 candidateWallNormal = Vec3.ZERO;
    int candidateWallTicks;
    final ClimbActionContext action = new ClimbActionContext();
    LeapCurveMode leapCurveMode = LeapCurveMode.EASE_OUT_CUBIC;
    ClimbMovementMode movementMode = ClimbMovementMode.CONTINUOUS;
    ClimbActionType eventStepAction = ClimbActionType.NONE;
    int nextEventStepTick;
    Vec3 eventSmoothDelta = Vec3.ZERO;
    int eventSmoothTicksRemaining;
    boolean eventMoveWindowActive;
    ClimbActionType eventMoveWindowAction = ClimbActionType.NONE;
    float eventMoveAppliedFraction;
    int eventMoveLastCallbackTick;
    boolean restoredGravity;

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

    void beginWall(ClimbState nextState) {
        mode = ClimbMode.WALL;
        state = nextState == null ? ClimbState.WALL_IDLE : nextState;
        stateTicks = 0;
        lostWallTicks = 0;
        action.clear();
    }

    void beginAction(ClimbActionType type, int tick) {
        mode = ClimbMode.ACTION;
        action.set(type, tick, wallNormal, anchorPos);
        stateTicks = 0;
        lostWallTicks = 0;
        eventStepAction = ClimbActionType.NONE;
        nextEventStepTick = 0;
        eventSmoothDelta = Vec3.ZERO;
        eventSmoothTicksRemaining = 0;
        eventMoveWindowActive = false;
        eventMoveWindowAction = ClimbActionType.NONE;
        eventMoveAppliedFraction = 0.0F;
        eventMoveLastCallbackTick = 0;
    }

    void clearAction() {
        action.clear();
    }

    void clearInputIfExpired(int tick) {
        if (inputExpiresAtTick > 0 && tick > inputExpiresAtTick) {
            inputX = 0.0F;
            inputY = 0.0F;
            inputExpiresAtTick = 0;
        }
    }

    void clearInput() {
        inputX = 0.0F;
        inputY = 0.0F;
        inputExpiresAtTick = 0;
    }

    void resetRuntime() {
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
        eventStepAction = ClimbActionType.NONE;
        nextEventStepTick = 0;
        eventSmoothDelta = Vec3.ZERO;
        eventSmoothTicksRemaining = 0;
        eventMoveWindowActive = false;
        eventMoveWindowAction = ClimbActionType.NONE;
        eventMoveAppliedFraction = 0.0F;
        eventMoveLastCallbackTick = 0;
        restoredGravity = false;
    }
}
