package com.narutotoaddon.clanexpansion.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanCapability;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import com.narutotoaddon.clanexpansion.clan.ClanPlayerData;
import com.narutotoaddon.clanexpansion.clan.ClanService;
import com.narutotoaddon.clanexpansion.clan.ClanWorldData;
import com.narutotoaddon.clanexpansion.mission.MissionDef;
import com.narutotoaddon.clanexpansion.mission.MissionManager;
import com.narutotoaddon.clanexpansion.mission.Missions;
import com.narutotoaddon.clanexpansion.network.ClanSync;
import com.narutotoaddon.clanexpansion.tech.ClanTechnique;
import com.narutotoaddon.clanexpansion.tech.ClanTechniques;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/**
 * Comandos: /clan ... e /missão lider:Revolta contra a vila (alias /missao).
 * Toda acao valida permissao, cla e estado do jogador antes de executar.
 */
public final class ClanCommands {
    private static final String REVOLT_TEXT = "lider:Revolta contra a vila";

    private ClanCommands() {}

    private static final SuggestionProvider<CommandSourceStack> MISSION_IDS = (ctx, builder) -> {
        List<String> ids = new ArrayList<>();
        for (MissionDef d : Missions.all()) ids.add(d.id());
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> TECH_IDS = (ctx, builder) -> {
        List<String> ids = new ArrayList<>();
        for (ClanTechnique t : ClanTechnique.values()) ids.add(t.id);
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(buildClan("clan"));
        d.register(buildClan("clanexpansion")); // alias estavel caso outro addon tambem registre /clan
        d.register(buildMissao("missão"));
        d.register(buildMissao("missao"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildClan(String rootName) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(rootName);
        root.then(Commands.literal("info").executes(c -> info(player(c))));
        root.then(Commands.literal("missoes").executes(c -> list(player(c))));
        root.then(Commands.literal("missões").executes(c -> list(player(c))));
        root.then(Commands.literal("missão").executes(c -> extermination(player(c))));
        root.then(Commands.literal("missao").executes(c -> extermination(player(c))));
        root.then(Commands.literal("aceitar").then(Commands.argument("id", StringArgumentType.word())
                .suggests(MISSION_IDS).executes(c -> accept(player(c), StringArgumentType.getString(c, "id")))));
        root.then(Commands.literal("recusar").then(Commands.argument("id", StringArgumentType.word())
                .suggests(MISSION_IDS).executes(c -> decline(player(c), StringArgumentType.getString(c, "id")))));
        root.then(Commands.literal("abandonar").executes(c -> {
            MissionManager.abandon(player(c));
            return 1;
        }));
        root.then(Commands.literal("historico").executes(c -> history(player(c))));
        root.then(Commands.literal("histórico").executes(c -> history(player(c))));
        root.then(Commands.literal("reputacao").executes(c -> reputation(player(c))));
        root.then(Commands.literal("reputação").executes(c -> reputation(player(c))));
        root.then(Commands.literal("tecnicas").executes(c -> techniques(player(c))));
        root.then(Commands.literal("técnicas").executes(c -> techniques(player(c))));
        root.then(Commands.literal("tecnica").then(Commands.argument("id", StringArgumentType.word())
                .suggests(TECH_IDS).executes(c -> technique(player(c), StringArgumentType.getString(c, "id")))));
        root.then(Commands.literal("técnica").then(Commands.argument("id", StringArgumentType.word())
                .suggests(TECH_IDS).executes(c -> technique(player(c), StringArgumentType.getString(c, "id")))));
        root.then(Commands.literal("assumir").executes(c -> claimLeadership(player(c))));
        root.then(Commands.literal("nomear").then(Commands.argument("jogador", EntityArgument.player())
                .executes(c -> appoint(player(c), EntityArgument.getPlayer(c, "jogador")))));
        root.then(Commands.literal("destituir").requires(s -> s.hasPermission(2)).then(Commands.argument("clan", StringArgumentType.word())
                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(new String[]{"uchiha", "uzumaki", "hyuga", "nara"}, b))
                .executes(c -> dismiss(c.getSource(), StringArgumentType.getString(c, "clan")))));
        root.then(Commands.literal("promover").then(Commands.argument("jogador", EntityArgument.player())
                .executes(c -> setElder(player(c), EntityArgument.getPlayer(c, "jogador"), true))));
        root.then(Commands.literal("rebaixar").then(Commands.argument("jogador", EntityArgument.player())
                .executes(c -> setElder(player(c), EntityArgument.getPlayer(c, "jogador"), false))));
        root.then(Commands.literal("convocar").executes(c -> MissionManager.summon(player(c)) ? 1 : 0));
        root.then(Commands.literal("participar").executes(c -> MissionManager.join(player(c)) ? 1 : 0));
        root.then(Commands.literal("revolta").executes(c -> revoltStatus(player(c)))
                .then(Commands.literal("cancelar").executes(c -> MissionManager.cancelRevolt(player(c)) ? 1 : 0)));
        return root;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildMissao(String name) {
        return Commands.literal(name)
                .executes(c -> {
                    c.getSource().sendFailure(Component.translatable("cmd.narutoto_clanexpansion.missao_usage", REVOLT_TEXT));
                    return 0;
                })
                .then(Commands.argument("nome", StringArgumentType.greedyString())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(new String[]{REVOLT_TEXT}, b))
                        .executes(c -> {
                            ServerPlayer p = player(c);
                            String arg = StringArgumentType.getString(c, "nome");
                            if (!normalize(arg).equals(normalize(REVOLT_TEXT))) {
                                c.getSource().sendFailure(Component.translatable("cmd.narutoto_clanexpansion.missao_usage", REVOLT_TEXT));
                                return 0;
                            }
                            return MissionManager.startRevolt(p) ? 1 : 0;
                        }));
    }

    private static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase().trim().replaceAll("\\s+", " ");
    }

    private static ServerPlayer player(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return c.getSource().getPlayerOrException();
    }

    // ------------------------------------------------------------------ handlers

    private static int info(ServerPlayer p) {
        ClanPlayerData d = ClanCapability.get(p);
        Clan clan = d.clan();
        if (clan == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return 0;
        }
        ClanWorldData.State s = ClanWorldData.get(p.server).state(clan);
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.header", clan.displayName()).withStyle(ChatFormatting.GOLD));
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.grade", ClanService.gradeOf(p, clan).display()));
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.rep", d.reputation, ClanService.repTitle(d.reputation)));
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.leader",
                s.leaderName.isEmpty() ? Component.translatable("npc.narutoto_clanexpansion.leader_npc") : Component.literal(s.leaderName)));
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.konoha", s.konohaStanding,
                Component.translatable(s.hostile ? "cmd.narutoto_clanexpansion.hostile" : "cmd.narutoto_clanexpansion.peaceful")));
        if (d.traitor) {
            p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.traitor").withStyle(ChatFormatting.DARK_RED));
        }
        if (!d.activeMission.isEmpty()) {
            Component name = Component.translatable("mission.narutoto_clanexpansion." + d.activeMission + ".name");
            p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.mission", name, d.progress, Missions.goalOf(d.activeMission)));
        }
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.completed", d.missionsCompleted));
        return 1;
    }

    private static int list(ServerPlayer p) {
        List<MissionDef> list = MissionManager.available(p);
        if (list.isEmpty()) {
            p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.missions_none").withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        for (MissionDef def : list) {
            p.sendSystemMessage(Component.translatable("ui.narutoto_clanexpansion.mission_line",
                    def.name().copy().withStyle(ChatFormatting.GOLD), def.description(), def.money(), def.rep(), def.minGrade().display()));
            p.sendSystemMessage(Component.literal("  ")
                    .append(ClanService.button("ui.narutoto_clanexpansion.accept", "/clan aceitar " + def.id(), ChatFormatting.GREEN))
                    .append(Component.literal("  "))
                    .append(ClanService.button("ui.narutoto_clanexpansion.decline", "/clan recusar " + def.id(), ChatFormatting.RED)));
        }
        return list.size();
    }

    private static int extermination(ServerPlayer p) {
        return MissionManager.startExtermination(p) ? 1 : 0;
    }

    private static int accept(ServerPlayer p, String id) {
        return MissionManager.accept(p, id) ? 1 : 0;
    }

    private static int decline(ServerPlayer p, String id) {
        MissionManager.decline(p, id);
        return 1;
    }

    private static int history(ServerPlayer p) {
        ClanPlayerData d = ClanCapability.get(p);
        if (d.history.isEmpty() && d.permanent.isEmpty()) {
            p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.history_empty").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.history_header").withStyle(ChatFormatting.GOLD));
        for (String e : d.permanent) {
            p.sendSystemMessage(ClanService.renderHistory(e).withStyle(ChatFormatting.DARK_RED));
        }
        int from = Math.max(0, d.history.size() - 15);
        for (int i = from; i < d.history.size(); i++) {
            p.sendSystemMessage(ClanService.renderHistory(d.history.get(i)).withStyle(ChatFormatting.GRAY));
        }
        return 1;
    }

    private static int reputation(ServerPlayer p) {
        ClanPlayerData d = ClanCapability.get(p);
        if (d.clan() == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return 0;
        }
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.info.rep", d.reputation, ClanService.repTitle(d.reputation)));
        return 1;
    }

    private static int techniques(ServerPlayer p) {
        Clan clan = ClanCapability.get(p).clan();
        if (clan == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return 0;
        }
        List<ClanTechnique> ok = ClanTechniques.availableFor(p, clan);
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.tech_header", clan.displayName()).withStyle(ChatFormatting.GOLD));
        for (ClanTechnique t : ClanTechnique.values()) {
            if (t.clan != clan) continue;
            boolean unlocked = ok.contains(t);
            p.sendSystemMessage(Component.translatable(unlocked ? "cmd.narutoto_clanexpansion.tech_line" : "cmd.narutoto_clanexpansion.tech_locked",
                    t.id, t.display(), t.description(), t.minGrade.display(), t.minRep).withStyle(unlocked ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
        }
        return 1;
    }

    private static int technique(ServerPlayer p, String id) {
        ClanTechnique t = ClanTechnique.byId(id);
        if (t == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.tech_unknown").withStyle(ChatFormatting.RED));
            return 0;
        }
        return ClanTechniques.use(p, t) ? 1 : 0;
    }

    private static int claimLeadership(ServerPlayer p) {
        ClanPlayerData d = ClanCapability.get(p);
        Clan clan = d.clan();
        if (clan == null || !ClanService.hasBenefits(p, clan)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return 0;
        }
        ClanWorldData.State s = ClanWorldData.get(p.server).state(clan);
        if (s.leader != null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.leader_taken").withStyle(ChatFormatting.RED));
            return 0;
        }
        if (ClanService.gradeOf(p, clan) != ClanGrade.ANCIAO || d.reputation < ClanService.LEADER_REP) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.leader_requirements", ClanService.LEADER_REP)
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        ClanService.setLeader(p.server, clan, p, "assumiu");
        ClanService.tickPlayer(p);
        return 1;
    }

    private static int appoint(ServerPlayer leader, ServerPlayer target) {
        Clan clan = ClanCapability.get(leader).clan();
        if (clan == null || !ClanService.isLeader(leader, clan)) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_not_leader").withStyle(ChatFormatting.RED));
            return 0;
        }
        if (target == leader || ClanCapability.get(target).clan() != clan || !ClanService.hasBenefits(target, clan)) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.appoint_invalid").withStyle(ChatFormatting.RED));
            return 0;
        }
        if (!ClanService.isJounin(target)) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.exterminio_rank").withStyle(ChatFormatting.RED));
            return 0;
        }
        ClanService.setLeader(leader.server, clan, target, "nomeado");
        ClanService.tickPlayer(leader);
        ClanService.tickPlayer(target);
        return 1;
    }

    private static int dismiss(CommandSourceStack src, String clanId) {
        Clan clan = Clan.byId(clanId);
        if (clan == null) {
            src.sendFailure(Component.translatable("msg.narutoto_clanexpansion.clan_unknown"));
            return 0;
        }
        ClanService.setLeader(src.getServer(), clan, null, "admin");
        src.sendSuccess(() -> Component.translatable("msg.narutoto_clanexpansion.dismissed", clan.displayName()), true);
        return 1;
    }

    private static int setElder(ServerPlayer leader, ServerPlayer target, boolean elder) {
        Clan clan = ClanCapability.get(leader).clan();
        if (clan == null || !ClanService.isLeader(leader, clan)) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_not_leader").withStyle(ChatFormatting.RED));
            return 0;
        }
        ClanPlayerData td = ClanCapability.get(target);
        if (td.clan() != clan || !ClanService.hasBenefits(target, clan) || target == leader) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.appoint_invalid").withStyle(ChatFormatting.RED));
            return 0;
        }
        if (elder && !ClanService.isJounin(target)) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.exterminio_rank").withStyle(ChatFormatting.RED));
            return 0;
        }
        td.elder = elder;
        ClanService.tickPlayer(target);
        ClanSync.send(target);
        return 1;
    }

    private static int revoltStatus(ServerPlayer p) {
        Clan clan = ClanCapability.get(p).clan();
        if (clan == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return 0;
        }
        ClanWorldData.State s = ClanWorldData.get(p.server).state(clan);
        if (!s.revoltActive) {
            p.sendSystemMessage(Component.translatable(s.revoltDone ? "msg.narutoto_clanexpansion.revolt_done" : "msg.narutoto_clanexpansion.revolt_inactive")
                    .withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        p.sendSystemMessage(Component.translatable("cmd.narutoto_clanexpansion.revolt_status", s.revoltProgress, Missions.REVOLTA_GOAL,
                s.participants.size(), s.contributions.getOrDefault(p.getUUID(), 0)).withStyle(ChatFormatting.DARK_RED));
        return 1;
    }
}
