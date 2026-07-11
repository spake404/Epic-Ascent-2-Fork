package com.tijon.epicascent.climb2.action;

import net.minecraft.world.phys.Vec3;

public final class ClimbActionContext {
    public ClimbActionType type = ClimbActionType.NONE;
    public int startedTick;
    public boolean stepMoved;
    public boolean leapToLedge;
    public float leapToLedgeTime;
    public Vec3 leapTargetPos = Vec3.ZERO;
    public Vec3 leapLedgeProbePos = Vec3.ZERO;
    public Vec3 wallNormal = Vec3.ZERO;
    public Vec3 anchorPos = Vec3.ZERO;

    public boolean isActive() {
        return type != ClimbActionType.NONE;
    }

    public void set(ClimbActionType type, int startedTick, Vec3 wallNormal, Vec3 anchorPos) {
        this.type = type == null ? ClimbActionType.NONE : type;
        this.startedTick = startedTick;
        this.stepMoved = false;
        this.leapToLedge = false;
        this.leapToLedgeTime = 0.0F;
        this.leapTargetPos = Vec3.ZERO;
        this.leapLedgeProbePos = Vec3.ZERO;
        this.wallNormal = wallNormal == null ? Vec3.ZERO : wallNormal;
        this.anchorPos = anchorPos == null ? Vec3.ZERO : anchorPos;
    }

    public void clear() {
        type = ClimbActionType.NONE;
        startedTick = 0;
        stepMoved = false;
        leapToLedge = false;
        leapToLedgeTime = 0.0F;
        leapTargetPos = Vec3.ZERO;
        leapLedgeProbePos = Vec3.ZERO;
        wallNormal = Vec3.ZERO;
        anchorPos = Vec3.ZERO;
    }
}
