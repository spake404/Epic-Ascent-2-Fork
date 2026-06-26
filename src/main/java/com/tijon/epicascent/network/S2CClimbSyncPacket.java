package com.tijon.epicascent.network;

import com.tijon.epicascent.client.ClientClimbStateTracker;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class S2CClimbSyncPacket {
    private final boolean latched;
    private final boolean dismounting;
    private final boolean inputLocked;
    private final boolean hardSnapAnchor;
    private final Vec3 wallNormal;
    private final Vec3 anchorPos;

    public S2CClimbSyncPacket(
        boolean latched,
        boolean dismounting,
        boolean inputLocked,
        boolean hardSnapAnchor,
        Vec3 wallNormal,
        Vec3 anchorPos
    ) {
        this.latched = latched;
        this.dismounting = dismounting;
        this.inputLocked = inputLocked;
        this.hardSnapAnchor = hardSnapAnchor;
        this.wallNormal = wallNormal == null ? Vec3.ZERO : wallNormal;
        this.anchorPos = anchorPos == null ? Vec3.ZERO : anchorPos;
    }

    public static void encode(S2CClimbSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.latched);
        buf.writeBoolean(msg.dismounting);
        buf.writeBoolean(msg.inputLocked);
        buf.writeBoolean(msg.hardSnapAnchor);
        buf.writeDouble(msg.wallNormal.x);
        buf.writeDouble(msg.wallNormal.y);
        buf.writeDouble(msg.wallNormal.z);
        buf.writeDouble(msg.anchorPos.x);
        buf.writeDouble(msg.anchorPos.y);
        buf.writeDouble(msg.anchorPos.z);
    }

    public static S2CClimbSyncPacket decode(FriendlyByteBuf buf) {
        boolean latched = buf.readBoolean();
        boolean dismounting = buf.readBoolean();
        boolean inputLocked = buf.readBoolean();
        boolean hardSnapAnchor = buf.readBoolean();
        Vec3 wallNormal = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 anchorPos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        return new S2CClimbSyncPacket(latched, dismounting, inputLocked, hardSnapAnchor, wallNormal, anchorPos);
    }

    public static void handle(S2CClimbSyncPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
            ClientClimbStateTracker.applySync(
                msg.latched,
                msg.dismounting,
                msg.inputLocked,
                msg.hardSnapAnchor,
                msg.wallNormal,
                msg.anchorPos
            )
        ));
        ctx.setPacketHandled(true);
    }
}
