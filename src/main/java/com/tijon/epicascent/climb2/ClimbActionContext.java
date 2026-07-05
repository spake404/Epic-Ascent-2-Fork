package com.tijon.epicascent.climb2;

import net.minecraft.world.phys.Vec3;

public final class ClimbActionContext {
    ClimbActionType type = ClimbActionType.NONE;
    int startedTick;
    boolean stepMoved;
    Vec3 wallNormal = Vec3.ZERO;
    Vec3 anchorPos = Vec3.ZERO;

    boolean isActive() {
        return type != ClimbActionType.NONE;
    }

    void set(ClimbActionType type, int startedTick, Vec3 wallNormal, Vec3 anchorPos) {
        this.type = type == null ? ClimbActionType.NONE : type;
        this.startedTick = startedTick;
        this.stepMoved = false;
        this.wallNormal = wallNormal == null ? Vec3.ZERO : wallNormal;
        this.anchorPos = anchorPos == null ? Vec3.ZERO : anchorPos;
    }

    void clear() {
        type = ClimbActionType.NONE;
        startedTick = 0;
        stepMoved = false;
        wallNormal = Vec3.ZERO;
        anchorPos = Vec3.ZERO;
    }
}
