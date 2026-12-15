package br.narutoui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import org.lwjgl.glfw.GLFW;

final class Client {
    static State state;
    private static final KeyMapping OPEN = new KeyMapping("key.narutoto_ui.painel", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O, "key.categories.narutoto_ui");

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(OPEN));
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("painel", (gui, g, partial, w, h) -> {
            Minecraft mc = Minecraft.getInstance();
            if (Cfg.on("hud") && !mc.options.hideGui && !mc.options.renderDebug && !(mc.screen instanceof HudEditScreen))
                Hud.draw(g, w, h);
            else
                Hud.showedClan = Hud.showedPaths = false;
        }));
        MinecraftForge.EVENT_BUS.addListener(Client::tick);
        MinecraftForge.EVENT_BUS.addListener(Client::hideOld);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            state = null;
            Hud.showedClan = Hud.showedPaths = false;
            Effects.reset();
        });
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new ConfigScreen(parent)));
    }

    private static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        while (OPEN.consumeClick()) mc.setScreen(new HubScreen());
        if (mc.isPaused()) return;
        State now = State.read(mc.player);
        Effects.tick(mc.player, state, now);
        state = now;
    }

    /** Esconde as HUDs de texto das partes 4 e 7 somente quando o painel mostra a mesma informacao. */
    private static void hideOld(RenderGuiOverlayEvent.Pre e) {
        if (!Cfg.on("hud") || !Cfg.on("substituirHuds")) return;
        String id = e.getOverlay().id().toString();
        if (id.equals("narutoto_clanexpansion:clan_hud") && Hud.showedClan
                || id.equals("narutoto_rinnegan:narutoto_rinnegan_hud") && Hud.showedPaths)
            e.setCanceled(true);
    }

    private Client() {}
}
