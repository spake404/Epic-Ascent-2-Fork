package com.tijon.epicascent.climb2.action;

import net.minecraft.world.phys.Vec3;

public final class DirectLedgeClimbCurveCache {
    private static final int FRESH_TICKS = 3;
    private static final Snapshot EMPTY = new Snapshot(-1, Vec3.ZERO, Vec3.ZERO);

    private static Snapshot current = EMPTY;
    private static int expiresAtTick = Integer.MIN_VALUE;

    private DirectLedgeClimbCurveCache() {
    }

    public static void store(int sequence, int receivedTick, Vec3 entryCorrection, Vec3 wallNormal) {
        current = new Snapshot(sequence, entryCorrection, wallNormal);
        expiresAtTick = receivedTick + FRESH_TICKS;
    }

    public static Snapshot read(int currentTick) {
        return current.sequence() >= 0 && currentTick <= expiresAtTick ? current : EMPTY;
    }

    public record Snapshot(int sequence, Vec3 entryCorrection, Vec3 wallNormal) {
    }
}
