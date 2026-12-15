package br.nwar.mc;

import br.nwar.core.Politics;
import br.nwar.core.War;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

/**
 * Objetivo extra de alvo: só funciona durante uma guerra. Quando ela acaba, o alvo é limpo
 * e a IA original do NarutoTo continua como antes. Ninjas contratados (domados) são ignorados.
 */
final class WarTargetGoal extends NearestAttackableTargetGoal<LivingEntity> {
    private final String village;

    WarTargetGoal(Mob mob, String village) {
        super(mob, LivingEntity.class, 20, true, false, target -> isEnemy(mob, village, target));
        this.village = village;
    }

    static boolean isEnemy(Mob mob, String village, LivingEntity target) {
        MinecraftServer server = mob.getServer();
        if (server == null || target == mob) return false;
        if (mob instanceof TamableAnimal self && self.isTame()) return false;
        Politics p = Service.politics(server);
        War war = p.activeWar(village);
        if (war == null || war.preparing(Service.now(server))) return false;
        if (target instanceof ServerPlayer player) {
            War.Participant part = war.participants.get(player.getUUID());
            return part != null && part.enrolled && war.enemies(village, part.village)
                    && part.village.equals(Service.villageOfCached(player));
        }
        if (target instanceof TamableAnimal other && other.isTame()) return false;
        String otherVillage = WarEvents.villageOfNpc(target);
        return otherVillage != null && war.enemies(village, otherVillage);
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = mob.getTarget();
        return target != null && isEnemy(mob, village, target) && super.canContinueToUse();
    }

    @Override
    public void start() {
        super.start();
        if (mob.getTarget() instanceof ServerPlayer && mob.getServer() != null) {
            Service.defenseAlert(mob.getServer(), village);
        }
    }
}
