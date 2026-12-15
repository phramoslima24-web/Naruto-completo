package com.uchihaultimate.network;

import com.uchihaultimate.UchihaUltimate;
import com.uchihaultimate.core.EyeData;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Canal de rede UNICO do addon (eyes + habilidades do Mangekyou). Ids de mensagem fixos e sem repeticao. */
public final class UUNetwork {
    private UUNetwork() {}

    /** 4 = origem dos olhos (EyeData v3), instalacao com animacao (EyeProcedurePacket) e EyeFeedbackPacket. */
    public static final String VERSION = "4";

    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(UchihaUltimate.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private static boolean registered;

    /** Registra TODOS os pacotes (chamado uma vez no FMLCommonSetupEvent). */
    public static synchronized void register() {
        if (registered) return;
        registered = true;
        int id = 0;
        CH.registerMessage(id++, EyesSyncPacket.class, EyesSyncPacket::encode, EyesSyncPacket::decode, EyesSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, EyeProcedurePacket.class, EyeProcedurePacket::encode, EyeProcedurePacket::decode, EyeProcedurePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, RemoveEyePacket.class, RemoveEyePacket::encode, RemoveEyePacket::decode, RemoveEyePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, InstallEyePacket.class, InstallEyePacket::encode, InstallEyePacket::decode, InstallEyePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, com.uchihaultimate.mangekyou.LearnJutsuPacket.class,
                com.uchihaultimate.mangekyou.LearnJutsuPacket::encode, com.uchihaultimate.mangekyou.LearnJutsuPacket::decode,
                com.uchihaultimate.mangekyou.LearnJutsuPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, com.uchihaultimate.mangekyou.SusanooActionPacket.class,
                com.uchihaultimate.mangekyou.SusanooActionPacket::encode, com.uchihaultimate.mangekyou.SusanooActionPacket::decode,
                com.uchihaultimate.mangekyou.SusanooActionPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, com.uchihaultimate.mangekyou.UseJutsuPacket.class,
                com.uchihaultimate.mangekyou.UseJutsuPacket::encode, com.uchihaultimate.mangekyou.UseJutsuPacket::decode,
                com.uchihaultimate.mangekyou.UseJutsuPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, EyeFeedbackPacket.class, EyeFeedbackPacket::encode, EyeFeedbackPacket::decode, EyeFeedbackPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    // ------------------------------------------------------------------ pacotes de olhos

    /** Servidor -> cliente: estado central dos olhos de um jogador (para ele mesmo e para quem o enxerga). */
    public static final class EyesSyncPacket {
        private final UUID player;
        private final EyeData data;

        public EyesSyncPacket(UUID player, EyeData data) {
            this.player = player;
            this.data = data;
        }

        public static void encode(EyesSyncPacket m, FriendlyByteBuf buf) {
            buf.writeUUID(m.player);
            buf.writeNbt(m.data.toTag());
        }

        public static EyesSyncPacket decode(FriendlyByteBuf buf) {
            UUID id = buf.readUUID();
            return new EyesSyncPacket(id, EyeData.fromTag(buf.readNbt()));
        }

        public static void handle(EyesSyncPacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> com.uchihaultimate.eyes.ClientEyeCache.put(m.player, m.data));
            c.setPacketHandled(true);
        }
    }

    /**
     * Servidor -> cliente: feedback visual de uma instalacao/evolucao (clarao colorido + texto grande).
     * {@code kind}: ver constantes; {@code arg}: ordinal do {@link com.uchihaultimate.eyes.EyeType} (so em INSTALLED).
     */
    public static final class EyeFeedbackPacket {
        public static final int INSTALLED = 0;
        public static final int MANGEKYOU = 1;
        public static final int ETERNAL = 2;
        public static final int RINNEGAN = 3;
        public static final int RINNE_SHARINGAN = 4;
        public static final int SIGHT = 5;

        private final int kind;
        private final int arg;

        public EyeFeedbackPacket(int kind, int arg) {
            this.kind = kind;
            this.arg = arg;
        }

        public static void encode(EyeFeedbackPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.kind);
            buf.writeVarInt(m.arg);
        }

        public static EyeFeedbackPacket decode(FriendlyByteBuf buf) {
            return new EyeFeedbackPacket(buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(EyeFeedbackPacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.uchihaultimate.eyes.client.EyeClientHooks.feedback(m.kind, m.arg)));
            c.setPacketHandled(true);
        }
    }
}
