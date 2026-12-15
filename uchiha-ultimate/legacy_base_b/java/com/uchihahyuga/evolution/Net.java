package com.uchihahyuga.evolution;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;
import java.util.function.Supplier;

public final class Net {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(UheMod.MODID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private Net() {}

    public static void register() {
        int id = 0;
        CH.registerMessage(id++, AdvancePacket.class, AdvancePacket::encode, AdvancePacket::decode, AdvancePacket::handle);
        CH.registerMessage(id++, SyncPacket.class, SyncPacket::encode, SyncPacket::decode, SyncPacket::handle);
    }

    /** Envia a fase de {@code subject} para quem o rastreia e para ele mesmo. */
    public static void broadcastPhase(ServerPlayer subject, int phase) {
        CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> subject), new SyncPacket(subject.getUUID(), phase));
    }

    public static void sendPhaseTo(ServerPlayer viewer, UUID subject, int phase) {
        CH.send(PacketDistributor.PLAYER.with(() -> viewer), new SyncPacket(subject, phase));
    }

    /** Cliente -> servidor: seta para cima pressionada com a pre-condicao do modo cumprida. O servidor revalida tudo. */
    public static final class AdvancePacket {
        public AdvancePacket() {}

        public static void encode(AdvancePacket msg, FriendlyByteBuf buf) {}

        public static AdvancePacket decode(FriendlyByteBuf buf) {
            return new AdvancePacket();
        }

        public static void handle(AdvancePacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p != null) EyeEvolution.advance(p);
            });
            c.setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: fase dos olhos de um jogador (0 nenhuma, 1 Byakugan, 2 Combinado). */
    public static final class SyncPacket {
        private final UUID id;
        private final int phase;

        public SyncPacket(UUID id, int phase) {
            this.id = id;
            this.phase = phase;
        }

        public static void encode(SyncPacket msg, FriendlyByteBuf buf) {
            buf.writeUUID(msg.id);
            buf.writeVarInt(msg.phase);
        }

        public static SyncPacket decode(FriendlyByteBuf buf) {
            return new SyncPacket(buf.readUUID(), buf.readVarInt());
        }

        public static void handle(SyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> ClientState.set(msg.id, msg.phase));
            c.setPacketHandled(true);
        }
    }
}
