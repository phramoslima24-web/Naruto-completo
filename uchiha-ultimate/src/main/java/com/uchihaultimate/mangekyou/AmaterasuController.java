package com.uchihaultimate.mangekyou;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Estado persistente do Novo Amaterasu.
 * A ativacao drena chakra continuamente; a tecla R controla a emissao direcional.
 */
public final class AmaterasuController {
    private static final String ACTIVE = "uu_amaterasu_active";
    private static final String FIRING = "uu_amaterasu_firing";
    private static final int CHAKRA_PER_SECOND = 5;
    private static final int RANGE = 24;

    private AmaterasuController() {}

    public static boolean isActive(ServerPlayer player) {
        return player.getPersistentData().getBoolean(ACTIVE);
    }

    public static boolean toggle(ServerPlayer player) {
        if (isActive(player)) {
            player.getPersistentData().putBoolean(ACTIVE, false);
            player.getPersistentData().putBoolean(FIRING, false);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("Amaterasu desativado."), true);
            return true;
        }
        if (!player.getAbilities().instabuild) {
            double chakra = Bridge.getDouble(player, "chakra", -1);
            if (chakra < 0) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Nao foi possivel acessar o chakra do Narutoto."), true);
                return false;
            }
            if (chakra < CHAKRA_PER_SECOND) {
                AbilityHandler.msg(player, "no_chakra");
                return false;
            }
        }
        player.getPersistentData().putBoolean(ACTIVE, true);
        player.getPersistentData().putBoolean(FIRING, false);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("Amaterasu ativado. Consumo contínuo de chakra."), true);
        return true;
    }

    public static void setFiring(ServerPlayer player, boolean firing) {
        player.getPersistentData().putBoolean(FIRING, firing && isActive(player));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient() ||
                !(event.player instanceof ServerPlayer player)) return;
        if (!isActive(player)) return;

        // Consome chakra a cada segundo, mesmo sem pressionar R.
        if (player.tickCount % 20 == 0 && !player.getAbilities().instabuild) {
            double chakra = Bridge.getDouble(player, "chakra", -1);
            if (chakra < CHAKRA_PER_SECOND || !Bridge.setDouble(player, "chakra",
                    Math.max(0, chakra - CHAKRA_PER_SECOND))) {
                player.getPersistentData().putBoolean(ACTIVE, false);
                player.getPersistentData().putBoolean(FIRING, false);
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Amaterasu desativado: chakra insuficiente ou indisponivel."), true);
                return;
            }
            Bridge.sync(player);
        }

        if (player.getPersistentData().getBoolean(FIRING) && player.tickCount % 2 == 0) {
            emitAlongLook(player);
        }
    }

    private static void emitAlongLook(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 direction = player.getLookAngle().normalize();
        HitResult hit = player.pick(RANGE, 1.0F, false);
        double distance = hit.getType() == HitResult.Type.MISS
                ? RANGE : Math.min(RANGE, start.distanceTo(hit.getLocation()));
        for (double d = 1.0; d <= distance; d += 1.0) {
            Vec3 point = start.add(direction.scale(d));
            BlockPos pos = BlockPos.containing(point);
            // Fogo permanente no primeiro ponto com apoio solido abaixo.
            BlackFire.placeAround(level, pos, 0);
            if (player.tickCount % 4 == 0) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        point.x, point.y, point.z, 3, 0.12, 0.12, 0.12, 0.01);
            }
        }

        if (hit instanceof net.minecraft.world.phys.EntityHitResult entityHit &&
                entityHit.getEntity() instanceof LivingEntity target && target != player) {
            target.setSecondsOnFire(4);
            BlackFire.placeAround(level, target.blockPosition(), 1);
        } else if (hit instanceof BlockHitResult blockHit) {
            BlackFire.placeAround(level, blockHit.getBlockPos().relative(blockHit.getDirection()), 1);
        }
    }
}
