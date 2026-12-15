package br.com.uchihaultimate.mixin;

import net.mcreator.narutoto.entity.ItachiNPCEntity;
import net.mcreator.narutoto.entity.SasukeNPCEntity;
import net.mcreator.narutoto.entity.UchihaNPC1Entity;
import net.mcreator.narutoto.entity.UchihaNPC2Entity;
import net.mcreator.narutoto.entity.UchihaNPC3Entity;
import net.mcreator.narutoto.procedures.NPCDropProcedure;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Remove os drops independentes de olhos do Narutoto original (Olho do Itachi, Sharingan do Sasuke e Sharingan dos
 * Uchiha comuns). Esses olhos agora so saem pelo sistema de Extracao de Olhos. No NPCDropProcedure essas tres entidades
 * so tem esse drop, entao pular o metodo para elas nao remove nenhum outro drop do mod (Minato, Zetsu Branco, Hyuga e
 * Neji continuam intactos).
 */
@Mixin(value = NPCDropProcedure.class, remap = false)
public abstract class NpcDropMixin {
    @Inject(method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void uchihaUltimate$noEyeDrops(Event event, LevelAccessor world, double x, double y, double z,
                                                   Entity entity, CallbackInfo ci) {
        if (entity instanceof ItachiNPCEntity || entity instanceof SasukeNPCEntity
                || entity instanceof UchihaNPC1Entity || entity instanceof UchihaNPC2Entity
                || entity instanceof UchihaNPC3Entity) {
            ci.cancel();
        }
    }
}
