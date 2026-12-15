package com.uchihaultimate.mangekyou;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Estado persistente do Novo Amaterasu.
 * A ativacao drena chakra continuamente; enquanto R fica pressionada,
 * as chamas negras se espalham ao redor do ponto mirado, sem formar um rastro.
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
            player.displayClientMessage(Component.literal("Amaterasu desativado."), true);
            return true;
        }
        if (!player.getAbilities().instabuild) {
            double chakra = Bridge.getDouble(player, "chakra", -1);
            if (chakra < 0) {
                player.displayClientMessage(Component.literal(
                        "Nao foi possivel acessar o chakra do Narutoto."), true);
                return false;
            }
            if (chakra < CHAKRA_PER_SECOND) {
                AbilityHandler.msg(player, "no_chakra");
                return false;
            }
        }
        player.getPersistentData().putBoolean(ACTIVE, true);
        player.displayClientMessage(Component.literal("Amaterasu ativado. Consumo contínuo de chakra."), true);
        return true;
    }

    /** O servidor mantém o estado da tecla R pressionada até receber o pacote de soltura. */
    public static void setFiring(ServerPlayer player, boolean firing) {
        player.getPersistentData().putBoolean(FIRING, firing);
    }

    /** A cada poucos ticks enquanto R estiver segurada, espalha fogo numa pequena área no ponto mirado. */
    private static void fireAtLook(ServerPlayer player) {
        if (!isActive(player)) return;

        ServerLevel level = player.serverLevel();
        HitResult hit = player.pick(RANGE, 1.0F, false);
        if (hit.getType() == HitResult.Type.MISS) {
            player.displayClientMessage(Component.literal("Mire em um alvo ou bloco para usar Amaterasu."), true);
            return;
        }

        BlockPos firePos;
        if (hit instanceof EntityHitResult entityHit &&
                entityHit.getEntity() instanceof LivingEntity target && target != player) {
            target.setSecondsOnFire(4);
            firePos = target.blockPosition().above();
        } else if (hit instanceof BlockHitResult blockHit) {
            firePos = blockHit.getBlockPos().relative(blockHit.getDirection());
        } else {
            return;
        }

        // O fogo se espalha ao redor do ponto mirado, não forma uma linha entre o jogador e o alvo.
        int placed = BlackFire.placeAround(level, firePos, 1);
        Vec3 point = Vec3.atCenterOf(firePos);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                point.x, point.y, point.z, 14, 0.55, 0.35, 0.55, 0.015);
        if (placed == 0) {
            player.displayClientMessage(Component.literal("Nao foi possivel colocar fogo nesse ponto."), true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient() ||
                !(event.player instanceof ServerPlayer player)) return;
        if (!isActive(player)) {
            player.getPersistentData().putBoolean(FIRING, false);
            return;
        }

        // Enquanto R estiver segurada, espalha fogo continuamente somente no ponto atualmente mirado.
        if (player.getPersistentData().getBoolean(FIRING) && player.tickCount % 4 == 0) {
            fireAtLook(player);
        }

        // Consome chakra a cada segundo, mesmo sem pressionar R.
        if (player.tickCount % 20 == 0 && !player.getAbilities().instabuild) {
            double chakra = Bridge.getDouble(player, "chakra", -1);
            if (chakra < CHAKRA_PER_SECOND || !Bridge.setDouble(player, "chakra",
                    Math.max(0, chakra - CHAKRA_PER_SECOND))) {
                player.getPersistentData().putBoolean(ACTIVE, false);
                player.getPersistentData().putBoolean(FIRING, false);
                player.displayClientMessage(Component.literal(
                        "Amaterasu desativado: chakra insuficiente ou indisponivel."), true);
                return;
            }
            Bridge.sync(player);
        }
    }
}
