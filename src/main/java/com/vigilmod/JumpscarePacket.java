package com.vigilmod;

import com.vigilmod.client.ClientHaunt;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class JumpscarePacket {
    public static void encode(JumpscarePacket packet, FriendlyByteBuf buf) {}

    public static JumpscarePacket decode(FriendlyByteBuf buf) {
        return new JumpscarePacket();
    }

    public static void handle(JumpscarePacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHaunt.start()));
        context.get().setPacketHandled(true);
    }
}
