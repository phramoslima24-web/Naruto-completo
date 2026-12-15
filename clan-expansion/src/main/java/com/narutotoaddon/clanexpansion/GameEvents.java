package com.narutotoaddon.clanexpansion;

import com.narutotoaddon.clanexpansion.clan.ClanService;
import com.narutotoaddon.clanexpansion.command.ClanCommands;
import com.narutotoaddon.clanexpansion.mission.MissionManager;
import com.narutotoaddon.clanexpansion.network.ClanSync;
import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Ganchos do jogo no servidor: comandos, sincronizacao, tick por jogador e abates. */
@Mod.EventBusSubscriber(modid = ClanExpansionMod.MODID)
public final class GameEvents {
    private GameEvents() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        ClanCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) ClanSync.send(sp);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        com.narutotoaddon.clanexpansion.tech.ClanTechniques.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) ClanSync.send(sp);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) ClanSync.send(sp);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) return;
        int t = sp.tickCount;
        if (t % 20 == 0) ClanService.tickPlayer(sp);
        if (t % 40 == 10) ClanService.scanHostility(sp);
        if (t % 600 == 300) ClanSync.send(sp);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        Entity killer = event.getSource().getEntity();
        if (killer instanceof ServerPlayer sp && victim != sp) {
            MissionManager.onKill(sp, victim);
        } else if (killer instanceof ClanNpcEntity npc && npc.getServer() != null) {
            MissionManager.onAllyNpcKill(npc.getServer(), npc, victim);
        }
    }

    /** Ninjas de Konoha passam a mirar em membros de clas declarados hostis a vila. */
    @SubscribeEvent
    public static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof Mob mob && !(mob instanceof ClanNpcEntity) && ClanService.isKonohaNinja(mob)) {
            mob.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(mob, Player.class, 10, true, false,
                    (LivingEntity le) -> ClanService.isKonohaHostile(le)));
        }
    }
}
