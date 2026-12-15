package br.nwar.mc;

import br.nwar.core.Politics;
import br.nwar.core.Village;
import br.nwar.core.War;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Monta os textos usados pelos comandos e pelo painel. */
final class Panel {
    private static final long DAY_MS = 1_200_000L; // 24000 ticks

    /** Resumo do próprio jogador: vila, cargo e situação na guerra. */
    static List<Component> header(MinecraftServer server, ServerPlayer player) {
        Politics p = Service.politics(server);
        List<Component> out = new ArrayList<>();
        String village = Service.villageOf(player);
        if (village == null) {
            out.add(Component.translatable("nwar.hdr.no_village").withStyle(ChatFormatting.GRAY));
            return out;
        }
        UUID id = player.getUUID();
        out.add(Component.translatable(p.isKage(id, village) ? "nwar.hdr.village_kage" : "nwar.hdr.village",
                Service.villageName(village)).withStyle(ChatFormatting.WHITE));
        War war = p.activeWar(village);
        if (war == null) {
            out.add(Component.translatable("nwar.hdr.peace").withStyle(ChatFormatting.GREEN));
            return out;
        }
        War.Participant me = war.participants.get(id);
        if (me != null && me.enrolled && me.village.equals(village)) {
            out.add(Component.translatable("nwar.hdr.in_war", war.id, me.points, me.playerKills, me.npcKills, me.deaths)
                    .withStyle(ChatFormatting.GOLD));
        } else if (me != null && me.banned) {
            out.add(Component.translatable("nwar.hdr.dismissed", war.id).withStyle(ChatFormatting.RED));
        } else {
            out.add(Component.translatable("nwar.hdr.war_open", war.id).withStyle(ChatFormatting.YELLOW));
        }
        return out;
    }

    /** Lista curta (/kage info): vila e Kage. */
    static List<Component> kages(MinecraftServer server) {
        Politics p = Service.politics(server);
        List<Component> out = new ArrayList<>();
        for (Village v : Village.all()) {
            Politics.Kage k = p.kages.get(v.id());
            out.add(Component.translatable("nwar.line.village", Service.villageName(v.id()),
                    k == null ? Component.translatable("nwar.none") : Component.literal(k.name)));
        }
        return out;
    }

    /** Situação política de cada vila: Kage, guerra, trégua, aliadas e rivais. */
    static List<Component> villages(MinecraftServer server) {
        Politics p = Service.politics(server);
        long now = Service.now(server);
        List<Component> out = new ArrayList<>();
        for (Village v : Village.all()) {
            Politics.Kage k = p.kages.get(v.id());
            out.add(Component.translatable("nwar.line.village", Service.villageName(v.id()),
                    k == null ? Component.translatable("nwar.none") : Component.literal(k.name))
                    .withStyle(ChatFormatting.GOLD));
            War war = p.activeWar(v.id());
            if (war != null) {
                out.add(Component.translatable("nwar.line.vstate_war", war.id, side(war.sideA), side(war.sideB))
                        .withStyle(ChatFormatting.RED));
            } else {
                long truce = p.truceLeft(v.id(), now);
                out.add(truce > 0
                        ? Component.translatable("nwar.line.vstate_truce", truce / 60_000 + 1).withStyle(ChatFormatting.AQUA)
                        : Component.translatable("nwar.line.vstate_peace").withStyle(ChatFormatting.GREEN));
            }
            out.add(Component.translatable("nwar.line.allies", names(p.alliesOf(v.id()))));
            out.add(Component.translatable("nwar.line.rivals", names(p.rivalsOf(v.id()))));
        }
        return out;
    }

    private static Component names(Collection<String> villages) {
        if (villages.isEmpty()) return Component.translatable("nwar.none");
        MutableComponent c = Component.empty();
        boolean first = true;
        for (String v : villages) {
            if (!first) c.append(", ");
            c.append(Service.villageName(v));
            first = false;
        }
        return c;
    }

    static List<Component> relations(MinecraftServer server) {
        Politics p = Service.politics(server);
        long now = Service.now(server);
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("nwar.title.alliances").withStyle(ChatFormatting.GREEN));
        for (String pair : p.alliances) out.add(pairLine(pair));
        if (p.alliances.isEmpty()) out.add(Component.translatable("nwar.line.none"));
        out.add(Component.translatable("nwar.title.rivalries").withStyle(ChatFormatting.RED));
        for (String pair : p.rivalries) out.add(pairLine(pair));
        if (p.rivalries.isEmpty()) out.add(Component.translatable("nwar.line.none"));
        out.add(Component.translatable("nwar.title.proposals").withStyle(ChatFormatting.AQUA));
        int open = 0;
        for (Politics.Proposal pr : p.proposals) {
            if (pr.expires() < now) continue;
            open++;
            out.add(Component.translatable("nwar.line.proposal_" + pr.type(),
                    Service.villageName(pr.from()), Service.villageName(pr.to()))
                    .append(Component.translatable("nwar.line.expires", (pr.expires() - now) / 60_000 + 1)
                            .withStyle(ChatFormatting.GRAY)));
        }
        if (open == 0) out.add(Component.translatable("nwar.line.none"));
        return out;
    }

    private static Component pairLine(String pair) {
        String[] v = pair.split("\\|");
        return Component.translatable("nwar.line.pair", Service.villageName(v[0]), Service.villageName(v[1]));
    }

    static List<Component> wars(MinecraftServer server) {
        Politics p = Service.politics(server);
        long now = Service.now(server);
        List<Component> out = new ArrayList<>();
        for (War w : p.wars) {
            if (w.status != War.Status.ACTIVE) continue;
            if (!out.isEmpty()) out.add(Component.empty());
            out.add(Component.translatable("nwar.line.war", w.id, side(w.sideA), side(w.sideB)).withStyle(ChatFormatting.GOLD));
            out.add(Component.translatable("nwar.line.score", w.scoreA, w.scoreB, w.goal));
            long prep = w.activeAt - now;
            if (prep > 0) {
                out.add(Component.translatable("nwar.line.preparing", prep / 1000 + 1));
            } else {
                long left = Math.max(0, w.activeAt + p.cfg.maxWarMs - now);
                out.add(Component.translatable("nwar.line.remaining", left / 60_000 + 1));
            }
            long a = w.participants.values().stream().filter(m -> m.enrolled && w.side(m.village) == 1).count();
            long b = w.participants.values().stream().filter(m -> m.enrolled && w.side(m.village) == -1).count();
            out.add(Component.translatable("nwar.line.members", a, b));
            w.participants.values().stream()
                    .filter(m -> !m.banned && (m.enrolled || m.points > 0))
                    .sorted(Comparator.comparingInt((War.Participant m) -> m.points).reversed())
                    .limit(20)
                    .forEach(m -> {
                        MutableComponent line = Component.translatable("nwar.line.participant", m.name,
                                Service.villageName(m.village), m.points, m.playerKills, m.npcKills, m.deaths);
                        if (!m.enrolled) line.append(Component.translatable("nwar.line.left").withStyle(ChatFormatting.GRAY));
                        out.add(line);
                    });
        }
        if (out.isEmpty()) out.add(Component.translatable("nwar.no_wars"));
        return out;
    }

    private static Component side(Iterable<String> villages) {
        MutableComponent c = Component.empty();
        boolean first = true;
        for (String v : villages) {
            if (!first) c.append(" + ");
            c.append(Service.villageName(v));
            first = false;
        }
        return c;
    }

    /** Linha de uma guerra encerrada (usada no painel e em /guerra historico). */
    static Component endedLine(War w) {
        return Component.translatable("nwar.line.ended", w.id, Service.villageName(w.attacker),
                Service.villageName(w.defender), w.scoreA, w.scoreB,
                Component.translatable("nwar.result." + w.result.name().toLowerCase(Locale.ROOT)));
    }

    static List<Component> history(MinecraftServer server) {
        Politics p = Service.politics(server);
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("nwar.title.ended").withStyle(ChatFormatting.GOLD));
        int ended = 0;
        for (int i = p.wars.size() - 1; i >= 0 && ended < 10; i--) {
            War w = p.wars.get(i);
            if (w.status != War.Status.ENDED) continue;
            out.add(endedLine(w));
            ended++;
        }
        if (ended == 0) out.add(Component.translatable("nwar.no_history"));
        out.add(Component.translatable("nwar.title.events").withStyle(ChatFormatting.GOLD));
        for (int i = p.log.size() - 1, n = 0; i >= 0 && n < 100; i--, n++) {
            String[] l = p.log.get(i);
            // o segundo campo pode ser o nome de um jogador (nomeação/remoção de Kage)
            Component b = Village.exists(l[3]) ? Service.villageName(l[3]) : Component.literal(l[3]);
            out.add(Component.translatable("nwar.line.day", Long.parseLong(l[0]) / DAY_MS)
                    .append(" ")
                    .append(Component.translatable("nwar.log." + l[1], Service.villageName(l[2]), b)));
        }
        return out;
    }

    private Panel() {}
}
