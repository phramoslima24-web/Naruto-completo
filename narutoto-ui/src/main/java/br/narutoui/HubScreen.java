package br.narutoui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

final class HubScreen extends Screen {
    private static final String[] TABS = {"status", "olhos", "cla"};
    private static int tab;
    private int scroll;

    HubScreen() {
        super(Hud.t("painel"));
    }

    @Override
    protected void init() {
        int left = width / 2 - 120;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button(Hud.t("aba." + TABS[i]), left + i * 81, 40, 78, () -> {
                tab = index;
                scroll = 0;
            });
        }
        int y = height - 52;
        Button war = button(Hud.t("guerras"), left, y, 240, () -> {
            onClose();
            Reflect.call("br.nwar.mc.Net", null, "requestPanel", new Class<?>[0]);
        });
        war.active = Reflect.type("br.nwar.mc.Net") != null;
        button(Hud.t("config"), left, y + 24, 118, () -> minecraft.setScreen(new ConfigScreen(this)));
        button(Hud.t("posicao"), left + 122, y + 24, 118, () -> minecraft.setScreen(new HudEditScreen(this)));
    }

    private Button button(Component text, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(text, b -> {
            Effects.ui("clique");
            action.run();
        }).bounds(x, y, w, 20).build());
    }

    private List<Component> lines() {
        List<Component> out = new ArrayList<>();
        State s = Client.state;
        if (s == null) return out;
        if (tab == 0) {
            out.add(Hud.t("chakra", (int) s.chakra, (int) s.chakraMax));
            out.add(Hud.t("vida", (int) minecraft.player.getHealth(), (int) minecraft.player.getMaxHealth()));
            out.add(Hud.t("susanoo", (int) s.susanoo));
            out.add(Hud.t("portoes", (int) s.gates));
        } else if (tab == 1) {
            out.add(Hud.t("olho.esquerdo", s.leftEye.isEmpty() ? "-" : s.leftEye));
            out.add(Hud.t("olho.direito", s.rightEye.isEmpty() ? "-" : s.rightEye));
            out.add(Hud.t("olho.ativo", s.activeEye.isEmpty() ? "-" : s.activeEye));
            if (s.blind != 0) out.add(Hud.t("cegueira." + s.blind));
            if (s.rinnegan() && s.techniqueName() != null) out.add(s.techniqueName());
            if (s.rinnegan() && s.bundledName() != null) out.add(s.bundledName());
        } else if (s.clan.isEmpty()) {
            out.add(Hud.t("sem_cla"));
        } else {
            out.add(s.clanName());
            out.add(Hud.t("graduacao", s.gradeName(), s.rep));
            out.add(s.repTitle());
            if (!s.mission.isEmpty()) {
                out.add(Component.translatable("mission.narutoto_clanexpansion." + s.mission + ".name"));
                out.add(Hud.t("missao", s.progress, s.goal));
            }
            if (s.traitor) out.add(Hud.t("traidor"));
            if (s.revolt) out.add(Hud.t("revolta", s.revProgress, s.revGoal));
        }
        return out;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int left = width / 2 - 128;
        g.fill(left, 16, left + 256, height - 4, 0xD0101018);
        g.fill(left, 16, left + 256, 19, 0xFFE8702A);
        g.drawCenteredString(font, title, width / 2, 25, 0xFFD27F);
        List<FormattedCharSequence> text = new ArrayList<>();
        for (Component line : lines()) text.addAll(font.split(line, 232));
        int visible = Math.max(1, (height - 58 - 66) / 11);
        scroll = Math.max(0, Math.min(scroll, text.size() - visible));
        for (int i = scroll; i < Math.min(text.size(), scroll + visible); i++)
            g.drawString(font, text.get(i), left + 14, 66 + (i - scroll) * 11, 0xFFFFFF, false);
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
