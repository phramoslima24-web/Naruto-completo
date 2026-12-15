package com.uchihaultimate.mangekyou;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * Modulo do Mangekyou (habilidades, Susanoo, Izanagi/Izanami, Fogo Preto...), codigo ORIGINAL do addon Mangekyou
 * ligado ao sistema central de olhos. Nao e um @Mod: quem inicializa e a classe principal {@code UchihaUltimate}.
 */
public final class MangekyouModule {
    private MangekyouModule() {}

    public static final String MODID = "uchiha_ultimate";

    public static void init(IEventBus modBus) {
        ModBlocks.BLOCKS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(
                net.minecraftforge.fml.config.ModConfig.Type.COMMON, MangekyouConfig.SPEC);
        modBus.addListener(ModEntities::onAttributes);
        modBus.addListener(MangekyouModule::hideConflictingItems);

        MinecraftForge.EVENT_BUS.register(AbilityScheduler.class);\n        MinecraftForge.EVENT_BUS.register(AmaterasuController.class);
        MinecraftForge.EVENT_BUS.register(TimeStopHandler.class);
        MinecraftForge.EVENT_BUS.register(RewindHandler.class);
        MinecraftForge.EVENT_BUS.register(Implants.class);
        MinecraftForge.EVENT_BUS.register(RinneAbilities.class);
        MinecraftForge.EVENT_BUS.register(IzanagiHandler.class);
        MinecraftForge.EVENT_BUS.register(IzanamiHandler.class);
        MinecraftForge.EVENT_BUS.register(SusanooManager.class);
        MinecraftForge.EVENT_BUS.register(SusanooTasks.class);
        MinecraftForge.EVENT_BUS.register(YataHandler.class);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientEvents::register);
    }

    /** Itens ORIGINAIS do Narutoto que conflitam com a extracao ficam escondidos da aba criativa (o olho vem do cadaver). */
    private static final java.util.Set<String> HIDE_ORIGINAL = java.util.Set.of("itachi_eyeball");

    private static boolean hideOriginal(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || !id.getNamespace().equals("narutoto")) return false;
        return HIDE_ORIGINAL.contains(id.getPath().toLowerCase());
    }

    private static void hideConflictingItems(BuildCreativeModeTabContentsEvent event) {
        List<ItemStack> toRemove = new ArrayList<>();
        for (java.util.Map.Entry<ItemStack, CreativeModeTab.TabVisibility> en : event.getEntries()) {
            if (hideOriginal(en.getKey())) toRemove.add(en.getKey());
        }
        for (ItemStack s : toRemove) event.getEntries().remove(s);
    }
}
