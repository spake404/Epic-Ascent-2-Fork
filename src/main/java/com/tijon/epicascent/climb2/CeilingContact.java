package com.tijon.epicascent.climb2;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public record CeilingContact(
    BlockPos supportBlock,
    double surfaceY,
    double clearance,
    Vec3 anchorPos
) {
    public Vec3 supportNormal() {
        return new Vec3(0.0D, -1.0D, 0.0D);
    }
}
