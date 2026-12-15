package com.narutotoaddon.clanexpansion.tech;

import com.narutotoaddon.clanexpansion.bridge.NarutoBridge;
import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanCapability;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import com.narutotoaddon.clanexpansion.clan.ClanPlayerData;
import com.narutotoaddon.clanexpansion.clan.ClanService;
import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Execucao das tecnicas exclusivas. Cooldowns ficam em memoria (reiniciam com o servidor). */
public final class ClanTechniques {
    private static final Map<UUID, Map<String, Long>> COOLDOWNS = new HashMap<>();

    private ClanTechniques() {}

    public static void clear(UUID player) {
        COOLDOWNS.remove(player);
    }

    public static List<ClanTechnique> availableFor(ServerPlayer p, Clan clan) {
        List<ClanTechnique> out = new ArrayList<>();
        if (clan == null || !ClanService.hasBenefits(p, clan)) return out;
        ClanGrade grade = ClanService.gradeOf(p, clan);
        int rep = ClanCapability.get(p).reputation;
        for (ClanTechnique t : ClanTechnique.values()) {
            if (t.clan == clan && grade.atLeast(t.minGrade) && rep >= t.minRep) out.add(t);
        }
        return out;
    }

    public static boolean use(ServerPlayer p, ClanTechnique t) {
        ClanPlayerData d = ClanCapability.get(p);
        Clan clan = d.clan();
        if (clan == null) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.no_clan").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!ClanService.hasBenefits(p, clan)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.traitor_denied").withStyle(ChatFormatting.RED));
            return false;
        }
        if (t.clan != clan) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.tech_other_clan", t.clan.displayName())
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!ClanService.gradeOf(p, clan).atLeast(t.minGrade)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.grade_required", t.minGrade.display())
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (d.reputation < t.minRep) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.tech_rep", t.minRep).withStyle(ChatFormatting.RED));
            return false;
        }
        long now = p.serverLevel().getGameTime();
        Map<String, Long> cds = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        Long ready = cds.get(t.id);
        if (ready != null && ready > now) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.tech_cooldown", (ready - now) / 20L + 1L)
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!NarutoBridge.useChakra(p, t.chakra)) {
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.tech_chakra", t.chakra).withStyle(ChatFormatting.RED));
            return false;
        }
        cds.put(t.id, now + t.cooldownTicks);
        execute(p, t);
        p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.tech_used", t.display()).withStyle(ChatFormatting.AQUA));
        return true;
    }

    // ------------------------------------------------------------------ utilidades

    private static boolean canTarget(ServerPlayer p, LivingEntity e) {
        if (e == p || !e.isAlive()) return false;
        if (e instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOwnedBy(p)) return false;
        if (e instanceof Player) return p.server.isPvpAllowed();
        if (e instanceof ClanNpcEntity n && n.getClan() == ClanCapability.get(p).clan()) return false;
        return true;
    }

    private static List<LivingEntity> around(ServerPlayer p, double radius) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius), e -> canTarget(p, e));
    }

    private static LivingEntity targetInSight(ServerPlayer p, double range) {
        Vec3 start = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        Vec3 end = start.add(look.scale(range));
        AABB box = p.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        LivingEntity best = null;
        double bestDist = range * range;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> canTarget(p, x))) {
            Optional<Vec3> hit = e.getBoundingBox().inflate(0.3).clip(start, end);
            if (hit.isPresent()) {
                double dist = start.distanceToSqr(hit.get());
                if (dist < bestDist) {
                    bestDist = dist;
                    best = e;
                }
            }
        }
        return best;
    }

    private static void particles(ServerPlayer p, ParticleOptions type, Vec3 at, int count, double spread) {
        if (p.level() instanceof ServerLevel sl) {
            sl.sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, 0.02);
        }
    }

    private static void freeze(LivingEntity e, int ticks) {
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 9));
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 2));
        e.setDeltaMovement(0.0, Math.min(0.0, e.getDeltaMovement().y), 0.0);
    }

    private static void noTarget(ServerPlayer p) {
        p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.tech_no_target").withStyle(ChatFormatting.YELLOW));
    }

    // ------------------------------------------------------------------ efeitos

    private static void execute(ServerPlayer p, ClanTechnique t) {
        switch (t) {
            case KATON_GOUKAKYUU -> {
                Vec3 look = p.getLookAngle();
                for (int i = -2; i <= 2; i++) {
                    Vec3 dir = look.add(-look.z * i * 0.08, 0.02 * Math.abs(i), look.x * i * 0.08);
                    SmallFireball fb = new SmallFireball(p.level(), p, dir.x, dir.y, dir.z);
                    fb.setPos(p.getX() + look.x * 1.2, p.getEyeY() - 0.2 + look.y, p.getZ() + look.z * 1.2);
                    p.level().addFreshEntity(fb);
                }
            }
            case TSUKUYOMI_MENOR -> {
                for (LivingEntity e : around(p, 12.0)) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 2));
                    e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1));
                }
                particles(p, ParticleTypes.SOUL_FIRE_FLAME, p.position().add(0, 1, 0), 40, 2.0);
            }
            case SHARINGAN_LEITURA -> {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0));
                for (LivingEntity e : around(p, 24.0)) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
            }
            case FUIN_CONTENCAO -> {
                LivingEntity target = targetInSight(p, 24.0);
                if (target == null) {
                    noTarget(p);
                    return;
                }
                freeze(target, 160);
                particles(p, ParticleTypes.ENCHANT, target.position().add(0, 1, 0), 40, 0.6);
            }
            case CORRENTE_CHAKRA -> {
                for (LivingEntity e : around(p, 10.0)) {
                    Vec3 dir = p.position().subtract(e.position()).normalize().scale(1.2);
                    e.setDeltaMovement(dir.x, 0.3, dir.z);
                    e.hurtMarked = true;
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
                }
                particles(p, ParticleTypes.CRIT, p.position().add(0, 1, 0), 40, 2.5);
            }
            case SELO_BARREIRA -> {
                List<ServerPlayer> allies = p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(8.0));
                for (ServerPlayer a : allies) {
                    a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 2));
                    a.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 2));
                }
                particles(p, ParticleTypes.END_ROD, p.position().add(0, 1, 0), 60, 2.0);
            }
            case BYAKUGAN -> {
                for (LivingEntity e : around(p, 32.0)) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0));
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0));
            }
            case KAITEN -> {
                for (LivingEntity e : around(p, 4.0)) {
                    e.knockback(1.6, p.getX() - e.getX(), p.getZ() - e.getZ());
                    e.hurt(p.damageSources().playerAttack(p), 6.0F);
                }
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4));
                particles(p, ParticleTypes.CLOUD, p.position().add(0, 1, 0), 50, 1.5);
            }
            case HAKKE_64 -> {
                for (LivingEntity e : around(p, 5.0)) {
                    e.hurt(p.damageSources().playerAttack(p), 16.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 2));
                }
                particles(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 1, 0), 60, 2.0);
            }
            case KAGEMANE -> {
                LivingEntity target = targetInSight(p, 20.0);
                if (target == null) {
                    noTarget(p);
                    return;
                }
                freeze(target, 140);
                particles(p, ParticleTypes.SMOKE, target.position().add(0, 0.2, 0), 40, 0.5);
            }
            case KAGE_KUBISHIBARI -> {
                LivingEntity target = targetInSight(p, 20.0);
                if (target == null) {
                    noTarget(p);
                    return;
                }
                freeze(target, 120);
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
                particles(p, ParticleTypes.LARGE_SMOKE, target.position().add(0, 1, 0), 30, 0.5);
            }
            case KAGENUI -> {
                Vec3 start = p.getEyePosition();
                Vec3 look = p.getLookAngle();
                Vec3 end = start.add(look.scale(20.0));
                int hits = 0;
                for (int i = 1; i <= 20; i++) {
                    particles(p, ParticleTypes.SMOKE, start.add(look.scale(i)), 3, 0.05);
                }
                AABB box = p.getBoundingBox().expandTowards(look.scale(20.0)).inflate(1.0);
                for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> canTarget(p, x))) {
                    if (hits >= 3) break;
                    if (e.getBoundingBox().inflate(0.4).clip(start, end).isPresent()) {
                        e.hurt(p.damageSources().playerAttack(p), 10.0F);
                        hits++;
                    }
                }
                if (hits == 0) noTarget(p);
            }
        }
    }
}
