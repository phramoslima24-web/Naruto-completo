package br.com.uchihaultimate.client;

import br.com.uchihaultimate.UchihaUltimate;
import br.com.uchihaultimate.UuRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod.EventBusSubscriber(modid = UchihaUltimate.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class UuClient {
    private static final Logger LOGGER = LogManager.getLogger();

    private UuClient() {}

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // Nao use RegistryObject#get sem validar: em alguns carregamentos (especialmente
        // quando o JAR foi compilado com fontes/artefatos antigos) o DeferredRegister
        // pode nao ter publicado a entidade. Isso nao pode derrubar todo o cliente.
        var entityType = ForgeRegistries.ENTITY_TYPES.getValue(
                new ResourceLocation(UchihaUltimate.MODID, "obito_npc"));
        if (entityType == null) {
            LOGGER.error("A entidade {}:obito_npc nao foi registrada. O renderizador do Obito foi ignorado; " +
                    "verifique se UuRegistry.register(modEventBus) foi executado e se o JAR foi recompilado.",
                    UchihaUltimate.MODID);
            return;
        }
        if (UuRegistry.OBITO_NPC.isPresent() && entityType != UuRegistry.OBITO_NPC.get()) {
            LOGGER.warn("O tipo de entidade registrado para {}:obito_npc difere do RegistryObject do addon.",
                    UchihaUltimate.MODID);
        }
        @SuppressWarnings("unchecked")
        var obitoType = (net.minecraft.world.entity.EntityType<br.com.uchihaultimate.entity.ObitoNpcEntity>) entityType;
        event.registerEntityRenderer(obitoType, ObitoNpcRenderer::new);
    }
}
