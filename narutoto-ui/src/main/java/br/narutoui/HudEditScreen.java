package br.narutoui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Arraste o painel com o mouse; a posicao e salva como fracao da tela. */
final class HudEditScreen extends Screen {
    private final Screen parent;
    private int panelHeight = 60;

    HudEditScreen(Screen parent) {
        super(Hud.t("posicao"));
        this.parent = parent;
    }

    private void move(double mx, double my) {
        double w = Hud.WIDTH * Hud.scale;
        Cfg.X.set(clamp((mx - w / 2.0) / Math.max(1, width - w)));
        Cfg.Y.set(clamp((my - panelHeight / 2.0) / Math.max(1, height - panelHeight)));
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        move(mx, my);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        move(mx, my);
        return true;
    }

    @Override
    public void onClose() {
        Cfg.SPEC.save();
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, Hud.t("arraste"), width / 2, 8, 0xFFFFFF);
        panelHeight = Math.max(20, Hud.draw(g, width, height));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
