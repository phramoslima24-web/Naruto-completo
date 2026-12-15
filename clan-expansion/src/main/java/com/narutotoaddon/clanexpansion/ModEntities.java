package com.narutotoaddon.clanexpansion;

import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registro unico da entidade generica de NPC de cla (um unico tipo para os quatro clas). */
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ClanExpansionMod.MODID);

    public static final RegistryObject<EntityType<ClanNpcEntity>> CLAN_NPC = ENTITIES.register("clan_npc",
            () -> EntityType.Builder.<ClanNpcEntity>of(ClanNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build("clan_npc"));

    private ModEntities() {}
}
