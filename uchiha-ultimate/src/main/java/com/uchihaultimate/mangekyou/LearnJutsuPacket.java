package com.uchihaultimate.mangekyou;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public class LearnJutsuPacket {
    private final String abilityId;
    /** Slot da barra do Narutoto escolhido no menu (1..15); 0 = o slot selecionado na barra. */
    private final int slot;

    public LearnJutsuPacket(String abilityId, int slot) {
        this.abilityId = abilityId;
        this.slot = slot;
    }

    public LearnJutsuPacket(String abilityId) {
        this(abilityId, 0);
    }

    public static void encode(LearnJutsuPacket m, FriendlyByteBuf buf) {
        buf.writeUtf(m.abilityId);
        buf.writeByte(m.slot);
    }

    public static LearnJutsuPacket decode(FriendlyByteBuf buf) {
        String id = buf.readUtf();
        return new LearnJutsuPacket(id, buf.readByte());
    }

    public static void handle(LearnJutsuPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer sp = c.getSender();
            if (sp != null) Implants.learn(sp, m.abilityId, m.slot);
        });
        c.setPacketHandled(true);
    }
}
