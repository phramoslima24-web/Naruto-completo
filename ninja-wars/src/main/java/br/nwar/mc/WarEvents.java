package br.nwar.mc;

import br.nwar.NinjaWarsMod;
import br.nwar.core.Politics;
import br.nwar.core.Village;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = NinjaWarsMod.ID)
public final class WarEvents {
    static String villageOfNpc(Entity entity) {
        var key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key == null) return null;
        String id = key.toString();
        for (Village v : Village.all()) if (v.ninjaEntities().contains(id)) return v.id();
        return null;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) return;
        String village = villageOfNpc(mob);
        if (village == null) return;
        if (mob.getPersistentData().contains(Mobilization.TAG)) Mobilization.track(mob);
        // um mesmo mob pode entrar no mundo mais de uma vez: nunca acumular objetivos repetidos
        boolean present = mob.targetSelector.getAvailableGoals().stream()
                .anyMatch(wrapped -> wrapped.getGoal() instanceof WarTargetGoal);
        // a remoção de mobilizados expirados acontece no tick, para não acessar o save durante o carregamento
        if (!present) mob.targetSelector.addGoal(3, new WarTargetGoal(mob, village));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        if (tick % 20 != 0) return;
        Politics p = Service.politics(server);
        p.tick(Service.now(server));
        if (tick % 200 == 0 && Service.villagesKnown(server)) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                p.checkMember(player.getUUID(), Service.villageOf(player), Service.now(server));
            }
        }
        Mobilization.cleanup(server);
        Service.flush(server);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Politics p = Service.politics(player.server);
        String village = Service.villageOf(player);
        if (Service.villagesKnown(player.server)) p.checkMember(player.getUUID(), village, Service.now(player.server));
        if (village != null && p.activeWar(village) != null) {
            player.sendSystemMessage(Component.translatable("nwar.login_war", Service.villageName(village)));
        }
        Service.flush(player.server);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Service.forget(player.getUUID());
            Net.forget(player.getUUID());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        MinecraftServer server = victim.getServer();
        if (server == null) return;

        // ninja mobilizado que morreu (por qualquer causa) deixa de contar para o limite da vila
        if (victim.getPersistentData().contains(Mobilization.TAG)) {
            Service.politics(server).untrackMobilized(victim.getUUID());
        }

        ServerPlayer killer = null;
        if (event.getSource().getEntity() instanceof ServerPlayer direct) killer = direct;
        else if (victim.getKillCredit() instanceof ServerPlayer credit) killer = credit;
        if (killer == null) return;

        Politics p = Service.politics(server);
        String village = Service.villageOf(killer);
        long now = Service.now(server);
        int points = 0;
        if (victim instanceof ServerPlayer dead) {
            points = p.playerKill(killer.getUUID(), village, dead.getUUID(), Service.villageOf(dead), now);
        } else if (!(victim instanceof TamableAnimal tame && tame.isTame())) {
            String npcVillage = villageOfNpc(victim);
            if (npcVillage != null) {
                String id = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(victim.getType()));
                points = p.npcKill(killer.getUUID(), village, npcVillage, id, now);
            }
        }
        if (points > 0) killer.displayClientMessage(Component.translatable("nwar.points", points), true);
        Service.flush(server);
    }

    /** Grava tudo antes de o mundo ser salvo no desligamento. */
    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        Service.flush(event.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        Mobilization.clear();
        Service.forgetAll();
        Net.forgetAll();
    }
}
