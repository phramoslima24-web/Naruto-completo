package br.nwar.mc;

import br.nwar.NinjaWarsMod;
import br.nwar.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public final class Net {
    /** Versão 2: o snapshot ganhou cabeçalho e a bandeira "abrir tela"; o pedido ganhou "atualização". */
    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(NinjaWarsMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private static final int MAX_TABS = 8, MAX_LINES = 400;
    /** Intervalo mínimo entre dois pedidos do mesmo jogador (ticks). */
    private static final int MIN_INTERVAL_TICKS = 10;
    private static final Map<UUID, Long> LAST_REQUEST = new HashMap<>();

    /** Cliente -> servidor: pede o painel. refresh = true quando é só a atualização automática de uma tela já aberta. */
    public record Request(boolean refresh) {}

    /**
     * Servidor -> cliente: estado diplomático. {@code header} é o resumo do próprio jogador; {@code tabs}, as abas
     * (vilas, guerras, relações, histórico). {@code open} manda abrir a tela; sem ele, só atualiza uma tela aberta.
     */
    public record Snapshot(boolean open, List<Component> header, List<List<Component>> tabs) {
        void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(open);
            writeLines(buf, header);
            buf.writeVarInt(tabs.size());
            for (List<Component> tab : tabs) writeLines(buf, tab);
        }

        static Snapshot decode(FriendlyByteBuf buf) {
            boolean open = buf.readBoolean();
            List<Component> header = readLines(buf);
            List<List<Component>> tabs = new ArrayList<>();
            int count = Math.min(buf.readVarInt(), MAX_TABS);
            for (int i = 0; i < count; i++) tabs.add(readLines(buf));
            return new Snapshot(open, header, tabs);
        }

        private static void writeLines(FriendlyByteBuf buf, List<Component> lines) {
            int n = Math.min(lines.size(), MAX_LINES);
            buf.writeVarInt(n);
            for (int i = 0; i < n; i++) buf.writeComponent(lines.get(i));
        }

        private static List<Component> readLines(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            if (n < 0 || n > MAX_LINES) throw new IllegalArgumentException("painel grande demais: " + n);
            List<Component> lines = new ArrayList<>(n);
            for (int i = 0; i < n; i++) lines.add(buf.readComponent());
            return lines;
        }
    }

    public static void register() {
        CHANNEL.registerMessage(0, Request.class, (m, b) -> b.writeBoolean(m.refresh()),
                b -> new Request(b.readBoolean()), Net::onRequest);
        CHANNEL.registerMessage(1, Snapshot.class, Snapshot::encode, Snapshot::decode, Net::onSnapshot);
    }

    /** Tecla J / botão: abre (ou atualiza) o painel. */
    public static void requestPanel() { CHANNEL.sendToServer(new Request(false)); }

    /** Atualização automática: só faz efeito se a tela continuar aberta. */
    public static void requestRefresh() { CHANNEL.sendToServer(new Request(true)); }

    static void sendPanel(ServerPlayer player, boolean open) {
        var server = player.server;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Snapshot(open,
                Panel.header(server, player),
                List.of(Panel.villages(server), Panel.wars(server), Panel.relations(server), Panel.history(server))));
    }

    static void sendPanel(ServerPlayer player) { sendPanel(player, true); }

    static void forget(UUID player) { LAST_REQUEST.remove(player); }
    static void forgetAll() { LAST_REQUEST.clear(); }

    private static void onRequest(Request msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            long tick = player.server.getTickCount();
            Long last = LAST_REQUEST.get(player.getUUID());
            if (last != null && tick - last >= 0 && tick - last < MIN_INTERVAL_TICKS) return; // anti-spam
            LAST_REQUEST.put(player.getUUID(), tick);
            sendPanel(player, !msg.refresh());
        });
        ctx.get().setPacketHandled(true);
    }

    private static void onSnapshot(Snapshot msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.open(msg)));
        ctx.get().setPacketHandled(true);
    }

    private Net() {}
}
