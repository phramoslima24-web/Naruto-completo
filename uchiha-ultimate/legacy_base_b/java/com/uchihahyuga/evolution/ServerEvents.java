package com.uchihahyuga.evolution;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = UheMod.MODID)
public final class ServerEvents {
    private ServerEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tickStart(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.START && !e.player.level().isClientSide && e.player instanceof ServerPlayer sp) {
            EyeEvolution.tickStart(sp);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tickEnd(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && !e.player.level().isClientSide && e.player instanceof ServerPlayer sp) {
            EyeEvolution.tickEnd(sp);
        }
    }

    /** Prioridade maxima: para Uchiha cancelamos o evento, entao o handler original (que bloquearia Uchiha) nao o recebe. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        ItemStack st = e.getItemStack();
        if (!EyeEvolution.isEyeball(st)) return;
        if (e.getLevel().isClientSide || !(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!EyeEvolution.isUchiha(sp)) return; // nao Uchiha: comportamento original do NarutoTo, intocado
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        EyeEvolution.transplant(sp, st);
    }

    /** Depois do handler original (NORMAL): garante exatamente 1 olho para o Uchiha e remove o drop de 20% do original. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level().isClientSide || !(dead.level() instanceof ServerLevel level)) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(dead.getType());
        if (key == null || !"narutoto".equals(key.getNamespace())) return;
        String path = key.getPath();
        if (!path.equals("hyuga_npc") && !path.equals("neji_npc")) return;
        Entity src = e.getSource().getEntity();
        if (!(src instanceof ServerPlayer killer) || !EyeEvolution.isUchiha(killer)) return;
        if (dead.getPersistentData().getBoolean("uhe_dropped")) return;
        dead.getPersistentData().putBoolean("uhe_dropped", true);

        AABB box = dead.getBoundingBox().inflate(2.0);
        for (ItemEntity ie : level.getEntitiesOfClass(ItemEntity.class, box,
                i -> EyeEvolution.isEyeball(i.getItem()) && i.tickCount <= 1)) {
            ie.discard();
        }
        EyeEvolution.giveEyeball(killer);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) EyeEvolution.onLogin(sp);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) EyeEvolution.onLogout(sp);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        if (e.getEntity() instanceof ServerPlayer sp) EyeEvolution.onClone(sp, e.getOriginal(), e.isWasDeath());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) EyeEvolution.resync(sp);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) EyeEvolution.resync(sp);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer) {
            Net.sendPhaseTo(viewer, target.getUUID(), EyeEvolution.phase(target));
        }
    }
}
