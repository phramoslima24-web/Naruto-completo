package br.nwar.client;

import br.nwar.NinjaWarsMod;
import br.nwar.mc.Net;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public final class ClientKeys {
    static final KeyMapping OPEN = new KeyMapping("key.nwar.panel", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J, "key.categories.nwar");

    @Mod.EventBusSubscriber(modid = NinjaWarsMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) { event.register(OPEN); }
    }

    @Mod.EventBusSubscriber(modid = NinjaWarsMod.ID, value = Dist.CLIENT)
    public static final class Input {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().player == null) return;
            while (OPEN.consumeClick()) Net.requestPanel();
        }
    }
}
