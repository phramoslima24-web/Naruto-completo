package com.narutotoaddon.mangekyou;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Parte do cliente: botoes extras no menu de dojutsu e deteccao da tecla de soltar jutsu. */
public final class ClientEvents {
    private ClientEvents() {}

    private static final int BTN_W = 150, BTN_H = 20, GAP = 22;
    private static KeyMapping releaseKey;
    private static boolean keyTried;
    private static boolean holdSent;
    private static boolean wasDown;

    private static final KeyMapping USE_KEY = new KeyMapping("key." + MangekyouAddon.MODID + ".use",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories." + MangekyouAddon.MODID);
    private static final KeyMapping CYCLE_KEY = new KeyMapping("key." + MangekyouAddon.MODID + ".cycle",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories." + MangekyouAddon.MODID);

    public static void register() {
        MinecraftForge.EVENT_BUS.register(ClientEvents.class);
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(ClientEvents::onRegisterKeys);
        modBus.addListener(ClientEvents::onAddLayers);
        modBus.addListener(ClientEvents::onRegisterRenderers);
    }

    public static void onRegisterKeys(RegisterKeyMappingsEvent e) {
        e.register(USE_KEY);
        e.register(CYCLE_KEY);
    }

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.IZANAGI_BODY.get(), IzanagiBodyRenderer::new);
        e.registerEntityRenderer(ModEntities.MADARA_SUSANOO.get(), SusanooRenderer::new);
        e.registerEntityRenderer(ModEntities.ITACHI_SUSANOO.get(), SusanooRenderer::new);
        e.registerEntityRenderer(ModEntities.SHISUI_SUSANOO.get(), SusanooRenderer::new);
        e.registerEntityRenderer(ModEntities.SUSANOO_PROJECTILE.get(), SusanooProjectileRenderer::new);
        e.registerEntityRenderer(ModEntities.YATA_MIRROR.get(), YataMirrorRenderer::new);
        e.registerEntityRenderer(ModEntities.SUSANOO_LANCE.get(), SusanooLanceRenderer::new);
    }

    /**
     * Um olho cego: a metade da tela do lado desse olho fica preta, com uma faixa branca leitosa na borda.
     * Os dois cegos: a tela inteira fica preta (cegueira escondida aplicada pelo servidor) e as criaturas
     * em volta brilham em branco (efeito Glowing aplicado pelo servidor).
     */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Pre e) {
        int mask = ClientState.myBlind();
        if (mask == 0 || mask == 3) return;
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        GuiGraphics g = e.getGuiGraphics();
        int mid = w / 2, band = 28;
        if ((mask & 1) != 0) {
            g.fill(0, 0, mid - band, h, 0xFF000000);
            for (int i = 0; i < band; i++) {
                int a = 255 - (int) (150 * (i / (float) band)); // borda: branco leitoso -> preto
                g.fill(mid - band + i, 0, mid - band + i + 1, h, (a << 24) | 0xFFFFFF);
            }
        }
        if ((mask & 2) != 0) {
            g.fill(mid + band, 0, w, h, 0xFF000000);
            for (int i = 0; i < band; i++) {
                int a = 105 + (int) (150 * (i / (float) band));
                g.fill(mid + i, 0, mid + i + 1, h, (a << 24) | 0xFFFFFF);
            }
        }
    }

    /** Coloca a camada dos olhos do implante nos dois modelos de jogador (normal e slim). */
    public static void onAddLayers(EntityRenderersEvent.AddLayers e) {
        for (String skin : new String[] {"default", "slim"}) {
            Object r = e.getSkin(skin);
            if (r instanceof PlayerRenderer pr) {
                pr.addLayer(new EyeLayer(pr));
            }
        }
    }

    private static boolean isDojutsuScreen(Screen s) {
        return s != null && s.getClass().getName().endsWith("DojutsuBoardScreen");
    }

    private static int originX(Screen s) {
        return s instanceof AbstractContainerScreen<?> cs ? cs.getGuiLeft() + cs.getXSize() + 6 : s.width / 2 + 100;
    }

    private static int originY(Screen s) {
        return s instanceof AbstractContainerScreen<?> cs ? cs.getGuiTop() + 6 : s.height / 2 - 60;
    }

    // ---- escolha do slot da barra do Narutoto (1..10; 11..15 com a fileira extra ligada)
    private static final int CELL = 14, STEP = 15, PER_ROW = 10;
    /** Slot escolhido no menu (0 = o slot selecionado na barra do Narutoto). */
    private static int pickedSlot = 0;

    private static boolean extraRow() {
        var pl = Minecraft.getInstance().player;
        return pl != null && Bridge.getBool(pl, "extra_choose", false);
    }

    private static int maxSlot() {
        return extraRow() ? 15 : 10;
    }

    /** Slot que o botao "Aprender" vai usar agora. */
    private static int effectiveSlot() {
        if (pickedSlot >= 1 && pickedSlot <= maxSlot()) return pickedSlot;
        var pl = Minecraft.getInstance().player;
        int sel = pl == null ? 1 : (int) Math.round(Bridge.getDouble(pl, "jutsu_choosed", 1));
        return sel >= 1 && sel <= maxSlot() ? sel : 1;
    }

    private static int slotsTop(Screen s) {
        return originY(s) + 14;
    }

    private static int slotRows() {
        return extraRow() ? 2 : 1;
    }

    /** Topo da lista de botoes "Aprender": depois do titulo, dos slots e da linha de informacao. */
    private static int learnTop(Screen s) {
        return slotsTop(s) + slotRows() * STEP + 24;
    }

    // ---- lista de jutsus de TODOS os olhos, com rolagem (roda do mouse) quando nao cabe na tela
    private static int learnScroll = 0;

    private static int learnRows(Screen s) {
        return Math.max(3, (s.height - learnTop(s) - 12) / GAP);
    }

    private static int maxScroll(Screen s) {
        return Math.max(0, ClientState.myAbilities().size() - learnRows(s));
    }

    private static String slotContent(int n) {
        var pl = Minecraft.getInstance().player;
        String v = pl == null ? "" : Bridge.getString(pl, "jutsu_key" + n, "");
        v = v == null ? "" : v.trim();
        return v.isEmpty() || v.equals("\"\"") ? "-" : v;
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post e) {
        Screen s = e.getScreen();
        if (!isDojutsuScreen(s)) return;
        Implant imp = ClientState.mine();
        if (imp == null) return;
        GuiGraphics g = e.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int x = originX(s), y = originY(s);
        g.drawString(font, Component.translatable("gui.narutoto_mangekyou.title", Component.translatable(imp.nameKey())),
                x, y, 0xFFFFFF, true);
        // botoes de slot
        int top = slotsTop(s), max = maxSlot(), eff = effectiveSlot();
        for (int n = 1; n <= max; n++) {
            int cx = x + ((n - 1) % PER_ROW) * STEP, cy = top + ((n - 1) / PER_ROW) * STEP;
            boolean hover = e.getMouseX() >= cx && e.getMouseX() < cx + CELL && e.getMouseY() >= cy && e.getMouseY() < cy + CELL;
            boolean on = n == eff;
            boolean filled = !slotContent(n).equals("-");
            g.fill(cx, cy, cx + CELL, cy + CELL, on ? 0xFFB01818 : hover ? 0xFF7A1010 : filled ? 0xFF4A1A1A : 0xFF2A0808);
            g.renderOutline(cx, cy, CELL, CELL, on ? 0xFFFFD0D0 : 0xFFFF3030);
            g.drawCenteredString(font, Integer.toString(n), cx + CELL / 2, cy + 3, 0xFFFFFF);
        }
        int infoY = top + slotRows() * STEP + 3;
        g.drawString(font, Component.translatable("gui.narutoto_mangekyou.slot", eff).append(": " + slotContent(eff)),
                x, infoY, 0xFFE0E0, true);
        g.drawString(font, Component.translatable("gui.narutoto_mangekyou.slot_pick"), x, infoY + 11, 0xA0A0A0, false);
        // botoes de aprender: jutsus de TODOS os olhos implantados (nao so do ativo)
        java.util.List<Ability> all = ClientState.myAbilities();
        int rows = learnRows(s);
        learnScroll = Math.max(0, Math.min(learnScroll, maxScroll(s)));
        y = learnTop(s);
        for (int i = learnScroll; i < all.size() && i < learnScroll + rows; i++) {
            Ability a = all.get(i);
            boolean hover = e.getMouseX() >= x && e.getMouseX() <= x + BTN_W && e.getMouseY() >= y && e.getMouseY() <= y + BTN_H;
            g.fill(x, y, x + BTN_W, y + BTN_H, hover ? 0xFF7A1010 : 0xFF3A0808);
            g.renderOutline(x, y, BTN_W, BTN_H, 0xFFFF3030);
            g.drawCenteredString(font, Component.translatable("gui.narutoto_mangekyou.learn", Component.translatable(a.jutsuKey())),
                    x + BTN_W / 2, y + 6, 0xFFFFFF);
            y += GAP;
        }
        if (all.size() > rows) {
            g.drawString(font, Component.translatable("gui.narutoto_mangekyou.scroll", learnScroll + 1,
                    Math.min(all.size(), learnScroll + rows), all.size()), x, y + 2, 0xA0A0A0, false);
        }
    }

    /** Roda do mouse sobre o menu de dojutsu: rola a lista de jutsus. */
    @SubscribeEvent
    public static void onScroll(ScreenEvent.MouseScrolled.Pre e) {
        Screen s = e.getScreen();
        if (!isDojutsuScreen(s) || ClientState.mine() == null) return;
        int max = maxScroll(s);
        if (max <= 0) return;
        learnScroll = Math.max(0, Math.min(max, learnScroll + (e.getScrollDelta() > 0 ? -1 : 1)));
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        Screen s = e.getScreen();
        if (!isDojutsuScreen(s) || e.getButton() != 0) return;
        Implant imp = ClientState.mine();
        if (imp == null) return;
        int x = originX(s);
        // clique num botao de slot
        int top = slotsTop(s), max = maxSlot();
        for (int n = 1; n <= max; n++) {
            int cx = x + ((n - 1) % PER_ROW) * STEP, cy = top + ((n - 1) / PER_ROW) * STEP;
            if (e.getMouseX() >= cx && e.getMouseX() < cx + CELL && e.getMouseY() >= cy && e.getMouseY() < cy + CELL) {
                pickedSlot = n;
                e.setCanceled(true);
                return;
            }
        }
        // clique em "Aprender": manda o slot escolhido
        java.util.List<Ability> all = ClientState.myAbilities();
        int rows = learnRows(s);
        int y = learnTop(s);
        for (int i = learnScroll; i < all.size() && i < learnScroll + rows; i++) {
            Ability a = all.get(i);
            if (e.getMouseX() >= x && e.getMouseX() <= x + BTN_W && e.getMouseY() >= y && e.getMouseY() <= y + BTN_H) {
                Net.CH.sendToServer(new LearnJutsuPacket(a.id, effectiveSlot()));
                e.setCanceled(true);
                return;
            }
            y += GAP;
        }
    }

    /** Com a broca/lanca ativa, o clique de ataque vira estocada (servidor processa dano e cooldown). */
    @SubscribeEvent
    public static void onAttackKey(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        if (ClientState.mine() != Implant.SHISUI) return;
        boolean lance = !mc.level.getEntitiesOfClass(CharacterSusanoo.class, mc.player.getBoundingBox().inflate(96.0D),
                s -> !s.isClone() && s.isLanceActive() && mc.player.getUUID().equals(s.getOwnerUUID())).isEmpty();
        if (!lance) return;
        Net.CH.sendToServer(new SusanooActionPacket(SusanooActionPacket.ATTACK));
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    private static KeyMapping findKey() {
        if (!keyTried) {
            keyTried = true;
            try {
                releaseKey = (KeyMapping) Class.forName("net.mcreator.narutoto.init.NarutotoModKeyMappings")
                        .getField("RELEASE_JUSTU").get(null);
            } catch (Throwable t) {
                System.err.println("[narutoto_mangekyou] Tecla RELEASE_JUSTU nao encontrada: " + t);
            }
        }
        return releaseKey;
    }

    /** Ao soltar a tecla de jutsu do Narutoto com um jutsu do addon selecionado, avisa o servidor. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ClientState.self = mc.player.getUUID();
        while (USE_KEY.consumeClick()) Net.CH.sendToServer(new UseJutsuPacket(UseJutsuPacket.OWN_USE));
        while (CYCLE_KEY.consumeClick()) Net.CH.sendToServer(new UseJutsuPacket(UseJutsuPacket.OWN_CYCLE));
        KeyMapping km = findKey();
        // Segurar a tecla (Amaterasu segue a mira): sinal a cada 10 ticks enquanto pressionada e aviso ao soltar
        boolean holding = USE_KEY.isDown() || (km != null && km.isDown());
        if (holding && mc.screen == null) {
            if (mc.player.tickCount % 10 == 0) Net.CH.sendToServer(new UseJutsuPacket(UseJutsuPacket.HOLD));
            holdSent = true;
        } else if (holdSent) {
            holdSent = false;
            Net.CH.sendToServer(new UseJutsuPacket(UseJutsuPacket.RELEASE));
        }
        if (km == null) return;
        boolean down = km.isDown();
        if (!wasDown && down && mc.screen == null
                && Ability.byJutsuKey(Bridge.getString(mc.player, "jutsu_choosed_name", "")) == Ability.NOVO_AMATERASU) {
            Net.CH.sendToServer(new UseJutsuPacket(UseJutsuPacket.PRESS));
        }
        if (wasDown && !down && mc.screen == null) {
            String name = Bridge.getString(mc.player, "jutsu_choosed_name", "");
            if (Ability.byJutsuKey(name) != null) {
                Net.CH.sendToServer(new UseJutsuPacket(UseJutsuPacket.MOD_KEY));
            }
        }
        wasDown = down;
    }
}
