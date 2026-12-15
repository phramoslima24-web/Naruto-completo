package com.narutotoaddon.clanexpansion.mission;

import com.narutotoaddon.clanexpansion.bridge.NarutoBridge;
import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanCapability;
import com.narutotoaddon.clanexpansion.clan.ClanEvents;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import com.narutotoaddon.clanexpansion.clan.ClanPlayerData;
import com.narutotoaddon.clanexpansion.clan.ClanService;
import com.narutotoaddon.clanexpansion.clan.ClanWorldData;
import com.narutotoaddon.clanexpansion.network.ClanSync;
import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Logica de missoes: aceitar, recusar, progresso, conclusao, fracasso e missoes especiais. */
public final class MissionManager {
    /** Chave usada para contabilizar abates de NPCs aliados na revolta. */
    public static final UUID ALLY_NPC_KEY = new UUID(0L, 0L);

    private MissionManager() {}

    // ------------------------------------------------------------------ validacao comum

    /** Verifica cla e beneficios; envia a mensagem de erro e devolve null se invalido. */
    private static Clan requireMember(ServerPlayer p) {
        Clan clan = ClanCapability.get(p).clan();
        if (clan == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return null;
        }
        if (!ClanService.hasBenefits(p, clan)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.traitor_denied").withStyle(ChatFormatting.RED));
            return null;
        }
        return clan;
    }

    public static List<MissionDef> available(ServerPlayer p) {
        List<MissionDef> out = new ArrayList<>();
        Clan clan = ClanCapability.get(p).clan();
        if (clan == null || !ClanService.hasBenefits(p, clan)) return out;
        ClanGrade grade = ClanService.gradeOf(p, clan);
        for (MissionDef d : Missions.forClan(clan)) {
            if (grade.atLeast(d.minGrade())) out.add(d);
        }
        return out;
    }

    // ------------------------------------------------------------------ missoes normais

    public static boolean accept(ServerPlayer p, String id) {
        Clan clan = requireMember(p);
        if (clan == null) return false;
        ClanPlayerData d = ClanCapability.get(p);
        MissionDef def = Missions.byId(id);
        if (def == null || def.clan() != clan) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.mission_unknown").withStyle(ChatFormatting.RED));
            return false;
        }
        ClanGrade grade = ClanService.gradeOf(p, clan);
        if (!grade.atLeast(def.minGrade())) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.grade_required", def.minGrade().display())
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!d.activeMission.isEmpty()) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.already_active").withStyle(ChatFormatting.RED));
            return false;
        }
        long now = p.serverLevel().getGameTime();
        Long ready = d.cooldowns.get(id);
        if (ready != null && ready > now) {
            long minutes = Math.max(1L, (ready - now) / 1200L);
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.cooldown", minutes).withStyle(ChatFormatting.RED));
            return false;
        }
        d.activeMission = id;
        d.progress = 0;
        ClanEvents.post(new ClanEvents.MissionEvent(p, clan, id, ClanEvents.MissionKind.ACCEPTED));
        ClanSync.send(p);
        return true;
    }

    public static void decline(ServerPlayer p, String id) {
        Clan clan = requireMember(p);
        if (clan == null) return;
        MissionDef def = Missions.byId(id);
        if (def == null || def.clan() != clan) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.mission_unknown").withStyle(ChatFormatting.RED));
            return;
        }
        ClanEvents.post(new ClanEvents.MissionEvent(p, clan, id, ClanEvents.MissionKind.DECLINED));
    }

    /** Abandona a missao ativa (conta como fracasso). A missao especial de extermino pode ser abandonada ate ser concluida. */
    public static void abandon(ServerPlayer p) {
        ClanPlayerData d = ClanCapability.get(p);
        if (d.activeMission.isEmpty()) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_active").withStyle(ChatFormatting.RED));
            return;
        }
        fail(p, "abandono");
    }

    public static void fail(ServerPlayer p, String reason) {
        ClanPlayerData d = ClanCapability.get(p);
        String id = d.activeMission;
        if (id.isEmpty()) return;
        Clan clan = d.clan();
        d.activeMission = "";
        d.progress = 0;
        if (clan != null) {
            ClanEvents.post(new ClanEvents.MissionEvent(p, clan, id, ClanEvents.MissionKind.FAILED));
            if (!Missions.EXTERMINIO.equals(id)) ClanService.addReputation(p, -5, "missao_fracassada");
        }
        ClanSync.send(p);
    }

    private static void complete(ServerPlayer p, MissionDef def) {
        ClanPlayerData d = ClanCapability.get(p);
        Clan clan = d.clan();
        d.activeMission = "";
        d.progress = 0;
        d.missionsCompleted++;
        d.completed.merge(def.id(), 1, Integer::sum);
        d.cooldowns.put(def.id(), p.serverLevel().getGameTime() + Missions.COOLDOWN_TICKS);
        NarutoBridge.addMoney(p, def.money());
        if (clan != null) {
            ClanService.addReputation(p, def.rep(), "missao");
            ClanEvents.post(new ClanEvents.MissionEvent(p, clan, def.id(), ClanEvents.MissionKind.COMPLETED));
        }
        ClanSync.send(p);
    }

    /** Progresso por abate (monstros, tipos especificos, extermino e revolta). */
    public static void onKill(ServerPlayer p, LivingEntity victim) {
        ClanPlayerData d = ClanCapability.get(p);
        Clan clan = d.clan();
        if (clan == null) return;
        Clan victimClan = Clan.ofEntity(victim);
        boolean benefits = ClanService.hasBenefits(p, clan);

        if (Missions.EXTERMINIO.equals(d.activeMission)) {
            if (victimClan == clan) {
                d.progress++;
                if (d.progress >= Missions.EXTERMINIO_GOAL) {
                    completeExtermination(p, clan);
                } else {
                    p.displayClientMessage(Component.translatable("msg.narutoto_clanexpansion.exterminio_progress",
                            d.progress, Missions.EXTERMINIO_GOAL).withStyle(ChatFormatting.DARK_RED), true);
                    ClanSync.send(p);
                }
            }
        } else if (victimClan == clan && benefits) {
            ClanService.addReputation(p, -10, "matou_membro");
        }

        MissionDef def = Missions.byId(d.activeMission);
        if (def != null && benefits && def.clan() == clan) {
            boolean counts = switch (def.type()) {
                case HUNT_MONSTER -> victim instanceof Monster;
                case HUNT_TYPE -> {
                    ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(victim.getType());
                    yield key != null && key.toString().equals(def.target());
                }
                default -> false;
            };
            if (counts) {
                d.progress++;
                if (d.progress >= def.count()) {
                    complete(p, def);
                } else {
                    p.displayClientMessage(Component.translatable("msg.narutoto_clanexpansion.progress",
                            def.name(), d.progress, def.count()).withStyle(ChatFormatting.GOLD), true);
                    ClanSync.send(p);
                }
            }
        }

        if (ClanService.isKonohaNinja(victim)) {
            ClanWorldData.State s = ClanWorldData.get(p.server).state(clan);
            if (s.revoltActive && s.participants.contains(p.getUUID())) {
                addRevoltProgress(p.server, clan, p.getUUID());
            }
        }
    }

    /** Abates feitos por NPCs aliados convocados pelo lider contam apenas para o progresso coletivo. */
    public static void onAllyNpcKill(MinecraftServer server, ClanNpcEntity npc, LivingEntity victim) {
        if (!npc.isAllyActive() || !ClanService.isKonohaNinja(victim)) return;
        ClanWorldData.State s = ClanWorldData.get(server).state(npc.getClan());
        if (s.revoltActive) addRevoltProgress(server, npc.getClan(), ALLY_NPC_KEY);
    }

    /** Entrega de itens ao NPC de missoes. Retorna true se havia uma missao de entrega e ela foi tratada. */
    public static boolean tryDeliver(ServerPlayer p) {
        ClanPlayerData d = ClanCapability.get(p);
        MissionDef def = Missions.byId(d.activeMission);
        if (def == null || def.type() != MissionType.DELIVER) return false;
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(def.target()));
        if (item == null) return false;
        int have = 0;
        for (ItemStack st : p.getInventory().items) {
            if (st.is(item)) have += st.getCount();
        }
        if (have < def.count()) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.deliver_missing",
                    def.count() - have, item.getDescription()).withStyle(ChatFormatting.YELLOW));
            return true;
        }
        int left = def.count();
        for (ItemStack st : p.getInventory().items) {
            if (left <= 0) break;
            if (st.is(item)) {
                int take = Math.min(left, st.getCount());
                st.shrink(take);
                left -= take;
            }
        }
        d.progress = def.count();
        complete(p, def);
        return true;
    }

    // ------------------------------------------------------------------ missao especial: extermino do proprio cla

    public static boolean startExtermination(ServerPlayer p) {
        Clan clan = ClanCapability.get(p).clan();
        ClanPlayerData d = ClanCapability.get(p);
        if (clan == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return false;
        }
        if (d.exterminationDone || d.traitor) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.exterminio_done").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!ClanService.isJounin(p)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.exterminio_rank").withStyle(ChatFormatting.RED));
            return false;
        }
        if (Missions.EXTERMINIO.equals(d.activeMission)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.exterminio_progress",
                    d.progress, Missions.EXTERMINIO_GOAL).withStyle(ChatFormatting.DARK_RED));
            return true;
        }
        if (!d.activeMission.isEmpty()) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.already_active").withStyle(ChatFormatting.RED));
            return false;
        }
        d.activeMission = Missions.EXTERMINIO;
        d.progress = 0;
        ClanEvents.post(new ClanEvents.MissionEvent(p, clan, Missions.EXTERMINIO, ClanEvents.MissionKind.ACCEPTED));
        p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.exterminio_start", clan.displayName(),
                Missions.EXTERMINIO_GOAL).withStyle(ChatFormatting.DARK_RED));
        ClanSync.send(p);
        return true;
    }

    private static void completeExtermination(ServerPlayer p, Clan clan) {
        ClanPlayerData d = ClanCapability.get(p);
        d.activeMission = "";
        d.progress = 0;
        ClanEvents.post(new ClanEvents.MissionEvent(p, clan, Missions.EXTERMINIO, ClanEvents.MissionKind.COMPLETED));
        ClanService.onTraitor(p, clan);
    }

    // ------------------------------------------------------------------ missao especial do lider: revolta contra a vila

    public static boolean startRevolt(ServerPlayer p) {
        Clan clan = ClanCapability.get(p).clan();
        if (clan == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!ClanService.hasBenefits(p, clan)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.traitor_denied").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!ClanService.isLeader(p, clan)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_not_leader").withStyle(ChatFormatting.RED));
            return false;
        }
        ClanWorldData data = ClanWorldData.get(p.server);
        ClanWorldData.State s = data.state(clan);
        if (s.revoltDone) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_done").withStyle(ChatFormatting.RED));
            return false;
        }
        if (s.revoltActive) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_already",
                    s.revoltProgress, Missions.REVOLTA_GOAL).withStyle(ChatFormatting.RED));
            return false;
        }
        s.revoltActive = true;
        s.revoltLeader = p.getUUID();
        s.revoltProgress = 0;
        s.participants.clear();
        s.contributions.clear();
        s.participants.add(p.getUUID());
        data.setDirty();
        s.addHistory(ClanService.day(p.server), "revolt_started", p.getGameProfile().getName());
        ClanEvents.post(new ClanEvents.MissionEvent(p, clan, Missions.REVOLTA, ClanEvents.MissionKind.ACCEPTED));
        p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_start", Missions.REVOLTA_GOAL)
                .withStyle(ChatFormatting.DARK_RED));
        ClanSync.sendToClan(p.server, clan);
        return true;
    }

    /** O lider convoca membros (jogadores recebem um convite clicavel; NPCs proximos tornam-se aliados). */
    public static boolean summon(ServerPlayer leader) {
        Clan clan = ClanCapability.get(leader).clan();
        if (clan == null || !ClanService.isLeader(leader, clan)) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_not_leader").withStyle(ChatFormatting.RED));
            return false;
        }
        ClanWorldData.State s = ClanWorldData.get(leader.server).state(clan);
        if (!s.revoltActive) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_inactive").withStyle(ChatFormatting.RED));
            return false;
        }
        int invited = 0;
        for (ServerPlayer sp : leader.server.getPlayerList().getPlayers()) {
            if (sp == leader || ClanCapability.get(sp).clan() != clan || !ClanService.hasBenefits(sp, clan)) continue;
            if (s.participants.contains(sp.getUUID())) continue;
            sp.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_invite", leader.getDisplayName())
                    .withStyle(ChatFormatting.DARK_RED)
                    .append(Component.literal(" "))
                    .append(ClanService.button("ui.narutoto_clanexpansion.join", "/clan participar", ChatFormatting.GREEN)));
            invited++;
        }
        int allies = 0;
        long until = leader.serverLevel().getGameTime() + 12000L;
        List<ClanNpcEntity> npcs = leader.level().getEntitiesOfClass(ClanNpcEntity.class, leader.getBoundingBox().inflate(48.0));
        for (ClanNpcEntity npc : npcs) {
            if (allies >= 6) break;
            if (npc.getClan() == clan && npc.isAlive() && npc.getGrade().atLeast(ClanGrade.GENIN)) {
                npc.setAlly(leader.getUUID(), until);
                allies++;
            }
        }
        leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_summoned", invited, allies)
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    public static boolean join(ServerPlayer p) {
        Clan clan = requireMember(p);
        if (clan == null) return false;
        ClanWorldData data = ClanWorldData.get(p.server);
        ClanWorldData.State s = data.state(clan);
        if (!s.revoltActive) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_inactive").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!s.participants.add(p.getUUID())) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_joined_already").withStyle(ChatFormatting.YELLOW));
            return false;
        }
        data.setDirty();
        p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_joined").withStyle(ChatFormatting.GREEN));
        ClanSync.send(p);
        return true;
    }

    public static boolean cancelRevolt(ServerPlayer leader) {
        Clan clan = ClanCapability.get(leader).clan();
        if (clan == null || !ClanService.isLeader(leader, clan)) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_not_leader").withStyle(ChatFormatting.RED));
            return false;
        }
        ClanWorldData.State s = ClanWorldData.get(leader.server).state(clan);
        if (!s.revoltActive) {
            leader.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_inactive").withStyle(ChatFormatting.RED));
            return false;
        }
        failRevolt(leader.server, clan, "cancelada");
        return true;
    }

    private static void addRevoltProgress(MinecraftServer server, Clan clan, UUID contributor) {
        ClanWorldData data = ClanWorldData.get(server);
        ClanWorldData.State s = data.state(clan);
        if (!s.revoltActive) return;
        s.revoltProgress++;
        s.contributions.merge(contributor, 1, Integer::sum);
        data.setDirty();
        if (s.revoltProgress >= Missions.REVOLTA_GOAL) {
            completeRevolt(server, clan);
            return;
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (s.participants.contains(sp.getUUID())) {
                sp.displayClientMessage(Component.translatable("msg.narutoto_clanexpansion.revolt_progress",
                        s.revoltProgress, Missions.REVOLTA_GOAL, s.contributions.getOrDefault(sp.getUUID(), 0))
                        .withStyle(ChatFormatting.DARK_RED), true);
                ClanSync.send(sp);
            }
        }
    }

    private static void completeRevolt(MinecraftServer server, Clan clan) {
        ClanWorldData data = ClanWorldData.get(server);
        ClanWorldData.State s = data.state(clan);
        s.revoltActive = false;
        s.revoltDone = true;
        UUID leaderId = s.revoltLeader;
        List<ServerPlayer> online = new ArrayList<>();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (s.participants.contains(sp.getUUID())) online.add(sp);
        }
        String leaderName = s.leaderName.isEmpty() ? "?" : s.leaderName;
        s.addHistory(ClanService.day(server), "revolt_completed", leaderName, String.valueOf(s.revoltProgress));
        data.setDirty();
        ClanService.adjustStanding(server, clan, -500);
        ClanService.setHostile(server, clan, true);
        for (ServerPlayer sp : online) {
            NarutoBridge.addKonohaFriendship(sp, -60.0);
            boolean isLeader = sp.getUUID().equals(leaderId);
            ClanService.addReputation(sp, isLeader ? 150 : 60, "revolta");
            ClanEvents.post(new ClanEvents.MissionEvent(sp, clan, Missions.REVOLTA, ClanEvents.MissionKind.COMPLETED));
            ClanSync.send(sp);
        }
        ClanSync.sendToClan(server, clan);
    }

    public static void failRevolt(MinecraftServer server, Clan clan, String reason) {
        ClanWorldData data = ClanWorldData.get(server);
        ClanWorldData.State s = data.state(clan);
        if (!s.revoltActive) return;
        UUID leaderId = s.revoltLeader;
        s.revoltActive = false;
        s.revoltProgress = 0;
        s.participants.clear();
        s.contributions.clear();
        s.addHistory(ClanService.day(server), "revolt_failed", "!reason.narutoto_clanexpansion." + reason);
        data.setDirty();
        ServerPlayer leader = leaderId == null ? null : server.getPlayerList().getPlayer(leaderId);
        if (leader != null) {
            ClanEvents.post(new ClanEvents.MissionEvent(leader, clan, Missions.REVOLTA, ClanEvents.MissionKind.FAILED));
            ClanService.addReputation(leader, -20, "revolta_fracassada");
        }
        ClanSync.sendToClan(server, clan);
    }
}
