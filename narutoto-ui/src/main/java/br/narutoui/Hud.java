package br.narutoui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

final class Hud {
    static final int WIDTH = 150;
    /** So ficam verdadeiros quando o painel coube na tela e mostrou o bloco inteiro. */
    static boolean showedClan, showedPaths;
    /** Escala usada no ultimo desenho (a HUD encolhe sozinha se nao couber na tela). */
    static float scale = 1F;

    private record Row(Component text, int color, double bar, String icon) {}

    static Component t(String key, Object... args) {
        return Component.translatable("narutoto_ui." + key, args);
    }

    private static Component clanLine(String key, Object... args) {
        return Component.translatable("hud.narutoto_clanexpansion." + key, args);
    }

    private static List<Row> rows(State s, float health, float maxHealth) {
        List<Row> r = new ArrayList<>();
        if (Cfg.on("vida"))
            r.add(new Row(t("vida", (int) Math.ceil(health), (int) maxHealth), 0xFFE5484D, health / Math.max(1, maxHealth), null));
        if (Cfg.on("chakra") && s.chakraMax > 0)
            r.add(new Row(t("chakra", (int) s.chakra, (int) s.chakraMax), 0xFF3B9EFF, s.chakra / s.chakraMax, null));
        if (Cfg.on("dojutsu")) {
            if (s.sharingan()) r.add(new Row(t("forma." + s.form), 0xFFFF6B6B, -1, s.form >= Snapshot.MANGEKYOU ? "mangekyou" : "sharingan"));
            if (s.byakugan > 0) r.add(new Row(t("byakugan"), 0xFFE8E6F5, -1, "byakugan"));
            if (s.rinnegan()) r.add(new Row(t("rinnegan"), 0xFFB388FF, -1, "rinnegan"));
            if (s.blind != 0) r.add(new Row(t("cegueira." + s.blind), 0xFFAAAAAA, -1, null));
        }
        if (Cfg.on("modos")) {
            if (s.susanoo > 0) r.add(new Row(t("susanoo", (int) s.susanoo), 0xFFC792EA, -1, null));
            if (s.senin > 0) r.add(new Row(t("senin"), 0xFFFFB454, -1, null));
            if (s.gates > 0) r.add(new Row(t("portoes", (int) s.gates), 0xFF7CE38B, -1, null));
            if (s.ninetails > 0) r.add(new Row(t("biju"), 0xFFFF9F43, -1, null));
            if (s.kamui > 0) r.add(new Row(t("kamui"), 0xFF89DDFF, -1, null));
        }
        if (Cfg.on("caminhos") && s.rinnegan()) {
            if (s.techniqueName() != null) {
                int cd = s.technique < s.cooldowns.length ? s.cooldowns[s.technique] : 0;
                Component line = cd > 0 ? s.techniqueName().copy().append(" " + (cd + 19) / 20 + "s") : s.techniqueName();
                r.add(new Row(s.techniqueInfo(), 0xFFB388FF, -1, null));
                r.add(new Row(line, cd > 0 ? 0xFFFF7777 : 0xFF88FF88, -1, null));
                if (s.gaki) r.add(new Row(t("gaki"), 0xFF66CCFF, -1, null));
                if (s.bodies) r.add(new Row(t("corpos"), 0xFFFFAA55, -1, null));
                showedPaths = true;
            }
            if (s.form == Snapshot.RINNEGAN && s.bundledName() != null)
                r.add(new Row(s.bundledName(), 0xFF88FF88, -1, null));
        }
        if (Cfg.on("cla") && !s.clan.isEmpty()) {
            // mesmas chaves de traducao da HUD da Parte 7, para nao perder nenhuma informacao
            r.add(new Row(clanLine("status", s.clanName(), s.gradeName(), s.rep, s.repTitle()), 0xFFFFFFFF, -1, null));
            if (s.traitor) r.add(new Row(clanLine("traitor"), 0xFFFF5555, -1, null));
            if (!s.mission.isEmpty()) {
                Component mission = Component.translatable("mission.narutoto_clanexpansion." + s.mission + ".name");
                r.add(new Row(clanLine("mission", mission, s.progress, s.goal), 0xFFFFD27F,
                        s.goal > 0 ? (double) s.progress / s.goal : -1, null));
            }
            if (s.revolt) r.add(new Row(clanLine("revolt", s.revProgress, s.revGoal), 0xFFFF5555, -1, null));
            showedClan = true;
        }
        return r;
    }

    /** Desenha o painel e devolve a altura usada. Textos longos quebram linha em vez de serem cortados. */
    static int draw(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        showedClan = showedPaths = false;
        if (mc.player == null || Client.state == null) return 0;
        List<Row> rows = rows(Client.state, mc.player.getHealth(), mc.player.getMaxHealth());
        if (rows.isEmpty()) return 0;
        List<List<FormattedCharSequence>> wrapped = new ArrayList<>();
        int h = 8;
        for (Row r : rows) {
            List<FormattedCharSequence> lines = mc.font.split(r.text(), WIDTH - (r.icon() == null ? 10 : 23));
            wrapped.add(lines);
            h += lines.size() * 10 + (r.bar() >= 0 ? 5 : 1);
        }
        // encolhe para caber; abaixo de 60% ficaria ilegivel, entao as HUDs originais sao mantidas
        scale = (float) Math.min(Cfg.SCALE.get(), height / (double) h);
        if (scale < 0.6F) {
            scale = 0.6F;
            showedClan = showedPaths = false;
        }
        int x = (int) (Cfg.X.get() * Math.max(0, width - WIDTH * scale));
        int y = (int) (Cfg.Y.get() * Math.max(0, height - h * scale));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1F);
        x = 0;
        y = 0;
        g.fill(x, y, x + WIDTH, y + h, 0x90101018);
        g.fill(x, y, x + 2, y + h, 0xFFE8702A);
        int cy = y + 4;
        for (int n = 0; n < rows.size(); n++) {
            Row r = rows.get(n);
            int tx = x + 6;
            if (r.icon() != null) {
                ResourceLocation icon = new ResourceLocation(NarutoUi.ID, "textures/gui/" + r.icon() + ".png");
                g.blit(icon, tx, cy - 1, 0, 0, 10, 10, 10, 10);
                tx += 13;
            }
            for (FormattedCharSequence line : wrapped.get(n)) {
                g.drawString(mc.font, line, tx, cy, r.color(), true);
                cy += 10;
            }
            if (r.bar() >= 0) {
                int w = WIDTH - 12;
                g.fill(x + 6, cy, x + 6 + w, cy + 2, 0xFF333344);
                g.fill(x + 6, cy, x + 6 + (int) (w * Math.min(1, r.bar())), cy + 2, r.color());
                cy += 5;
            } else {
                cy += 1;
            }
        }
        g.pose().popPose();
        return Math.round(h * scale);
    }

    private Hud() {}
}
