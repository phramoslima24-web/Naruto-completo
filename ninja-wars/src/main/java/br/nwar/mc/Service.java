package br.nwar.mc;

import br.nwar.api.NationNewsEvent;
import br.nwar.core.Msg;
import br.nwar.core.Politics;
import br.nwar.core.Village;
import br.nwar.core.War;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Service {
    /** Vila já consultada num instante (usado pela IA dos NPCs, que pergunta várias vezes por segundo). */
    private record Seen(String village, int tick) {}
    private static final Map<UUID, Seen> VILLAGE_CACHE = new HashMap<>();
    private static final int CACHE_TICKS = 20;

    public static Politics politics(MinecraftServer server) { return Store.get(server).politics; }

    /** Relógio do mundo em milissegundos: para quando o servidor está desligado. */
    public static long now(MinecraftServer server) { return server.overworld().getGameTime() * 50L; }

    /**
     * A vila vem do advancement que o próprio NarutoTo concede ao escolher a vila. Se mais de um estiver
     * concluído (troca de vila sem o advancement antigo ser revogado), vale o concedido mais recentemente.
     */
    public static String villageOf(ServerPlayer player) {
        String best = null;
        long bestTime = Long.MIN_VALUE;
        for (Village village : Village.all()) {
            Advancement adv = player.server.getAdvancements().getAdvancement(new ResourceLocation(village.advancement()));
            if (adv == null) continue;
            AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
            if (!progress.isDone()) continue;
            Date date = progress.getFirstProgressDate();
            long time = date == null ? 0L : date.getTime();
            if (best == null || time > bestTime) {
                best = village.id();
                bestTime = time;
            }
        }
        return best;
    }

    /** Igual a {@link #villageOf}, mas reaproveita a resposta por 1 segundo. Só para consultas frequentes. */
    static String villageOfCached(ServerPlayer player) {
        int tick = player.server.getTickCount();
        Seen seen = VILLAGE_CACHE.get(player.getUUID());
        if (seen != null && tick - seen.tick() >= 0 && tick - seen.tick() < CACHE_TICKS) return seen.village();
        String village = villageOf(player);
        VILLAGE_CACHE.put(player.getUUID(), new Seen(village, tick));
        return village;
    }

    static void forget(UUID player) { VILLAGE_CACHE.remove(player); }
    static void forgetAll() { VILLAGE_CACHE.clear(); }

    /** false quando nenhum advancement de vila existe (NarutoTo ausente ou com outros ids): não dá para julgar ninguém. */
    static boolean villagesKnown(MinecraftServer server) {
        for (Village v : Village.all()) {
            if (server.getAdvancements().getAdvancement(new ResourceLocation(v.advancement())) != null) return true;
        }
        return false;
    }

    public static Component villageName(String id) { return Component.translatable("nwar.village." + id); }

    public static MutableComponent text(Msg msg) {
        Object[] args = msg.args().clone();
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof Msg.VillageRef ref) args[i] = villageName(ref.id());
            else if (!(args[i] instanceof Component)) args[i] = String.valueOf(args[i]);
        }
        return Component.translatable(msg.key(), args);
    }

    /** Publica notícias, paga recompensas e marca os dados para salvar. */
    public static void flush(MinecraftServer server) {
        Store store = Store.get(server);
        Politics p = store.politics;
        for (Msg news : p.drain()) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("nwar.news.prefix").withStyle(ChatFormatting.GOLD).append(" ")
                            .append(text(news).withStyle(ChatFormatting.YELLOW)), false);
            MinecraftForge.EVENT_BUS.post(new NationNewsEvent(news));
        }
        if (!p.pending.isEmpty()) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) pay(server, p, player);
        }
        if (p.dirty) {
            store.setDirty();
            p.dirty = false;
        }
    }

    /**
     * Paga a recompensa pendente de um jogador online. A pendência só é removida depois de ter certeza de que
     * os dois comandos do NarutoTo existem; assim nada se perde se o NarutoTo ainda não os registrou.
     */
    private static void pay(MinecraftServer server, Politics p, ServerPlayer player) {
        Politics.Reward reward = p.pending.get(player.getUUID());
        if (reward == null) return;
        var root = server.getCommands().getDispatcher().getRoot();
        if (root.getChild("nnw_addNinjaExperience") == null || root.getChild("nnw_addMoney") == null) return;
        p.pending.remove(player.getUUID());
        p.dirty = true;
        var source = server.createCommandSourceStack().withSuppressedOutput();
        String name = player.getGameProfile().getName();
        server.getCommands().performPrefixedCommand(source, "nnw_addNinjaExperience " + name + " " + reward.xp);
        server.getCommands().performPrefixedCommand(source, "nnw_addMoney " + name + " " + reward.money);
        player.sendSystemMessage(Component.translatable("nwar.reward", reward.xp, reward.money)
                .withStyle(ChatFormatting.GREEN));
    }

    /** Avisa os jogadores de uma vila em guerra que ela está sob ataque (no máximo 1x a cada 2 min). */
    static void defenseAlert(MinecraftServer server, String village) {
        Politics p = politics(server);
        War war = p.activeWar(village);
        long now = now(server);
        if (war == null || p.cooldowns.getOrDefault("alert:" + village, 0L) > now) return;
        p.cooldowns.put("alert:" + village, now + 120_000L);
        p.dirty = true;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (village.equals(villageOf(player))) {
                player.sendSystemMessage(Component.translatable("nwar.defense", villageName(village))
                        .withStyle(ChatFormatting.RED));
            }
        }
    }

    private Service() {}
}
