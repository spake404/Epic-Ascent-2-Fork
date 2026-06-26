package com.tijon.epicascent.network;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNet {
    private static final String PROTOCOL = "1";
    private static int nextId;

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(TijonsEpicAscentMod.MOD_ID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

    private ModNet() {
    }

    public static void init() {
        CHANNEL.registerMessage(
                nextId++,
                C2SClimbActionPacket.class,
                C2SClimbActionPacket::encode,
                C2SClimbActionPacket::decode,
                C2SClimbActionPacket::handle
        );
        CHANNEL.registerMessage(
                nextId++,
                C2SClimbInputPacket.class,
                C2SClimbInputPacket::encode,
                C2SClimbInputPacket::decode,
                C2SClimbInputPacket::handle
        );
        CHANNEL.registerMessage(
                nextId++,
                S2CClimbSyncPacket.class,
                S2CClimbSyncPacket::encode,
                S2CClimbSyncPacket::decode,
                S2CClimbSyncPacket::handle
        );
    }
}
