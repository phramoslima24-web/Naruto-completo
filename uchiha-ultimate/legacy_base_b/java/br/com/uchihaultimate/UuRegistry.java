package br.com.uchihaultimate;

import br.com.uchihaultimate.entity.ObitoNpcEntity;
import net.mcreator.narutoto.init.NarutotoModGameRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registros proprios do Uchiha Ultimate (so o NPC do Obito e o ovo de invocacao; o resto reaproveita o Narutoto). */
public final class UuRegistry {
    private UuRegistry() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, UchihaUltimate.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, UchihaUltimate.MODID);

    public static final RegistryObject<EntityType<ObitoNpcEntity>> OBITO_NPC = ENTITIES.register("obito_npc",
            () -> EntityType.Builder.<ObitoNpcEntity>of(ObitoNpcEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .setTrackingRange(64)
                    .setUpdateInterval(3)
                    .setShouldReceiveVelocityUpdates(true)
                    .build("obito_npc"));

    public static final RegistryObject<Item> OBITO_SPAWN_EGG = ITEMS.register("obito_npc_spawn_egg",
            () -> new ForgeSpawnEggItem(OBITO_NPC, 0x1B1B1B, 0xB22222, new Item.Properties()));

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(UuRegistry::onAttributes);
        bus.addListener(UuRegistry::onTab);
        bus.addListener(UuRegistry::onSpawnPlacements);
    }

    private static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(OBITO_NPC.get(), ObitoNpcEntity.createAttributes().build());
    }

    /** Mesma regra de aparicao do Pain: respeita a regra "ninjas aparecem", e raro, e so um por regiao grande. */
    private static void onSpawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(OBITO_NPC.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, world, reason, pos, random) -> canSpawn(world, pos), SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static boolean canSpawn(LevelAccessor world, BlockPos pos) {
        if (!world.getLevelData().getGameRules().getBoolean(NarutotoModGameRules.DO_NINJA_SPAWN)) return false;
        if (!world.canSeeSky(pos)) return false;
        if (!world.getEntitiesOfClass(ObitoNpcEntity.class, new AABB(pos).inflate(500.0D)).isEmpty()) return false;
        if (!world.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(32.0D)).isEmpty()) return false;
        return world.getRandom().nextInt(10) == 0;
    }

    private static void onTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(OBITO_SPAWN_EGG);
    }
}
