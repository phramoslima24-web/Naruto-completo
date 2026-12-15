package br.nwar.mc;

import br.nwar.core.Msg;
import br.nwar.core.Politics;
import br.nwar.core.War;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashSet;
import java.util.Set;

/**
 * Ninjas temporários, criados ao redor do Kage (sem coordenadas fixas).
 * A contagem de mobilizados vive no {@link Politics} (salva com o mundo), então o limite vale mesmo para
 * ninjas em chunks descarregados e depois de reiniciar o servidor.
 */
final class Mobilization {
    static final String TAG = "nwar_war", VILLAGE_TAG = "nwar_village";
    /** Entidades mobilizadas atualmente carregadas (apenas para poder descartá-las quando a guerra acaba). */
    private static final Set<Entity> ACTIVE = new HashSet<>();

    static void track(Entity entity) { ACTIVE.add(entity); }
    static void clear() { ACTIVE.clear(); }

    /**
     * Roda a cada segundo: esquece quem morreu, descarta os ninjas de guerras encerradas (ou de vilas que
     * deixaram a guerra) e reconcilia o registro salvo com as entidades carregadas.
     */
    static void cleanup(MinecraftServer server) {
        if (ACTIVE.isEmpty()) return;
        Politics p = Service.politics(server);
        ACTIVE.removeIf(e -> {
            if (e.isRemoved()) {
                // morreu/foi descartado: deixa de contar. Descarregar o chunk não apaga o registro.
                if (e.getRemovalReason() != null && e.getRemovalReason().shouldDestroy()) p.untrackMobilized(e.getUUID());
                return true;
            }
            if (isExpired(p, e)) {
                p.untrackMobilized(e.getUUID());
                e.discard();
                return true;
            }
            if (!p.mobilized.containsKey(e.getUUID())) { // entidade salva antes do registro existir
                p.trackMobilized(e.getUUID(), e.getPersistentData().getInt(TAG), e.getPersistentData().getString(VILLAGE_TAG));
            }
            return false;
        });
    }

    static boolean isExpired(Politics p, Entity e) {
        War war = p.war(e.getPersistentData().getInt(TAG));
        return war == null || war.status != War.Status.ACTIVE
                || !war.involves(e.getPersistentData().getString(VILLAGE_TAG));
    }

    static Msg mobilize(ServerPlayer leader, String village) {
        MinecraftServer server = leader.server;
        Politics p = Service.politics(server);
        War war = p.activeWar(village);
        if (war == null) return new Msg("nwar.error.no_war");
        long now = Service.now(server);
        long left = p.cooldowns.getOrDefault("mob:" + village, 0L) - now;
        if (left > 0) return new Msg("nwar.error.cooldown", left / 60_000 + 1);
        int amount = Math.min(4, ModConfigs.MOBILIZE_MAX.get() - p.mobilizedCount(village));
        if (amount <= 0) return new Msg("nwar.error.mobilize_full");

        ServerLevel level = leader.serverLevel();
        int spawned = 0;
        for (int i = 0; i < amount; i++) {
            ResourceLocation id = new ResourceLocation("narutoto", village + (i == 0 ? "_jonin" : "_chunin"));
            if (!ForgeRegistries.ENTITY_TYPES.containsKey(id)) continue;
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(id);
            Entity entity = type.create(level);
            if (!(entity instanceof Mob mob)) continue;
            double angle = Math.PI * 2 * i / amount;
            mob.moveTo(leader.getX() + Math.cos(angle) * 2.5, leader.getY(), leader.getZ() + Math.sin(angle) * 2.5,
                    leader.getYRot(), 0);
            if (!level.noCollision(mob)) mob.moveTo(leader.getX(), leader.getY(), leader.getZ(), leader.getYRot(), 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED,
                    null, null);
            mob.getPersistentData().putInt(TAG, war.id);
            mob.getPersistentData().putString(VILLAGE_TAG, village);
            mob.setPersistenceRequired();
            if (level.addFreshEntity(mob)) {
                p.trackMobilized(mob.getUUID(), war.id, village);
                spawned++;
            }
        }
        if (spawned == 0) return new Msg("nwar.error.mobilize_failed");
        p.cooldowns.put("mob:" + village, now + ModConfigs.MOBILIZE_COOLDOWN.get() * 1000L);
        p.dirty = true;
        server.getPlayerList().broadcastSystemMessage(
                Service.text(new Msg("nwar.news.mobilized", Msg.v(village), spawned)), false);
        return null;
    }
}
