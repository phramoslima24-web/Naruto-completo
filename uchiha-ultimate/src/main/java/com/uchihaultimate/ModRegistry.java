package com.uchihaultimate;

import com.uchihaultimate.core.Owners;
import com.uchihaultimate.entity.CorpseEntity;
import com.uchihaultimate.eyes.EyeItem;
import com.uchihaultimate.eyes.EyeType;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registros do sistema de olhos (itens de olho, cadaver, aba criativa). Os registros do Mangekyou ficam em seu pacote. */
public final class ModRegistry {
    private ModRegistry() {}

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, UchihaUltimate.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, UchihaUltimate.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, UchihaUltimate.MODID);

    public static final RegistryObject<Item> HUMAN_EYE = ITEMS.register("human_eye", () -> new EyeItem(EyeType.NORMAL));
    public static final RegistryObject<Item> BYAKUGAN_EYE = ITEMS.register("byakugan_eye", () -> new EyeItem(EyeType.BYAKUGAN));
    public static final RegistryObject<Item> SHARINGAN_EYE = ITEMS.register("sharingan_eye", () -> new EyeItem(EyeType.SHARINGAN));
    /** Mangekyou sem dono conhecido (fallback; os cinco Mangekyous tem item proprio abaixo). */
    public static final RegistryObject<Item> MANGEKYO_EYE = ITEMS.register("mangekyo_eye", () -> new EyeItem(EyeType.MANGEKYO));
    public static final RegistryObject<Item> ETERNAL_EYE = ITEMS.register("eternal_eye", () -> new EyeItem(EyeType.ETERNAL));
    public static final RegistryObject<Item> RINNEGAN_EYE = ITEMS.register("rinnegan_eye", () -> new EyeItem(EyeType.RINNEGAN));

    /** Um item de Mangekyou por dono: mangekyou_madara / itachi / shisui / sasuke / obito. */
    public static final Map<String, RegistryObject<Item>> MANGEKYOU_EYES = new LinkedHashMap<>();

    static {
        for (String owner : Owners.LOTTERY) {
            MANGEKYOU_EYES.put(owner, ITEMS.register("mangekyou_" + owner, () -> new EyeItem(EyeType.MANGEKYO, owner)));
        }
    }

    public static final RegistryObject<EntityType<CorpseEntity>> CORPSE = ENTITIES.register("corpse",
            () -> EntityType.Builder.<CorpseEntity>of(CorpseEntity::new, MobCategory.MISC)
                    .sized(1.6F, 0.5F)
                    .clientTrackingRange(8)
                    .updateInterval(20)
                    .build(new ResourceLocation(UchihaUltimate.MODID, "corpse").toString()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.uchiha_ultimate"))
                    .icon(() -> new ItemStack(MANGEKYOU_EYES.get(Owners.ITACHI).get()))
                    .displayItems((params, out) -> {
                        out.accept(HUMAN_EYE.get());
                        out.accept(SHARINGAN_EYE.get());
                        for (RegistryObject<Item> eye : MANGEKYOU_EYES.values()) out.accept(eye.get());
                        for (String owner : Owners.LOTTERY) {
                            ItemStack eternal = new ItemStack(ETERNAL_EYE.get());
                            eternal.getOrCreateTag().putString(EyeItem.OWNER_TAG, owner);
                            out.accept(eternal);
                        }
                        out.accept(BYAKUGAN_EYE.get());
                        out.accept(RINNEGAN_EYE.get());
                    })
                    .build());
}
