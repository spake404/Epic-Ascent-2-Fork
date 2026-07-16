package com.tijon.epicascent.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Camera.class)
public interface CameraPositionAccessor {
    @Invoker("setPosition")
    void epicascent$setPosition(Vec3 position);
}
