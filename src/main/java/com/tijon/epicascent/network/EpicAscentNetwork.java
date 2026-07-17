package com.tijon.epicascent.network;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class EpicAscentNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(TijonsEpicAscentMod.MOD_ID, "main"),
        () -> PROTOCOL_VERSION,
        PROTOCOL_VERSION::equals,
        PROTOCOL_VERSION::equals
    );
    private static int messageId;

    private EpicAscentNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(
            messageId++,
            DirectLedgeClimbStartS2CPacket.class,
            DirectLedgeClimbStartS2CPacket::encode,
            DirectLedgeClimbStartS2CPacket::decode,
            DirectLedgeClimbStartS2CPacket::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
            messageId++,
            WallMountStartS2CPacket.class,
            WallMountStartS2CPacket::encode,
            WallMountStartS2CPacket::decode,
            WallMountStartS2CPacket::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }

    public static void sendDirectLedgeClimbStart(
        ServerPlayer player,
        int sequence,
        net.minecraft.world.phys.Vec3 anchorPos,
        net.minecraft.world.phys.Vec3 wallNormal
    ) {
        CHANNEL.send(
            PacketDistributor.PLAYER.with(() -> player),
            new DirectLedgeClimbStartS2CPacket(sequence, anchorPos, wallNormal)
        );
    }

    public static void sendWallMountStart(
        ServerPlayer player,
        int sequence,
        net.minecraft.world.phys.Vec3 targetPos,
        net.minecraft.world.phys.Vec3 wallNormal
    ) {
        CHANNEL.send(
            PacketDistributor.PLAYER.with(() -> player),
            new WallMountStartS2CPacket(sequence, targetPos, wallNormal)
        );
    }
}
