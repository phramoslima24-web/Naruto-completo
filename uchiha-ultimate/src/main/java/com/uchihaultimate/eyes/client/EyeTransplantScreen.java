package com.uchihaultimate.eyes.client;

import com.uchihaultimate.core.EyeData;
import com.uchihaultimate.core.EyeProgress;
import com.uchihaultimate.core.EyeTransplants;
import com.uchihaultimate.eyes.ClientEyeCache;
import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeItems;
import com.uchihaultimate.eyes.EyeOrigin;
import com.uchihaultimate.eyes.EyeSide;
import com.uchihaultimate.eyes.EyeType;
import com.uchihaultimate.network.InstallEyePacket;
import com.uchihaultimate.network.UUNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Interface de transplante: mostra os dois olhos (tipo, dono, ORIGEM), o olho segurado e, para cada lado, uma PREVIA
 * do que a troca causa (evolucao, cura, perda de nivel). Embaixo, o progresso das evolucoes. A decisao final e sempre
 * do servidor; esta tela so envia o pedido ({@link InstallEyePacket}).
 */
public class EyeTransplantScreen extends Screen {
    private static final int W = 360;
    private static final int H = 262;
    private static final int PANEL_W = 150;

    private final InteractionHand hand;
    private final Eye held;
    private int left;
    private int top;
    /** Retangulos {x, y, w, h} dos passos de evolucao (para o tooltip) e os passos correspondentes. */
    private final List<int[]> stepRects = new ArrayList<>();
    private final List<EyeProgress.Step> stepList = new ArrayList<>();

    public EyeTransplantScreen(InteractionHand hand) {
        super(Component.translatable("screen.uchiha_ultimate.transplant"));
        this.hand = hand;
        Minecraft mc = Minecraft.getInstance();
        this.held = mc.player == null ? null : EyeItems.describe(mc.player.getItemInHand(hand));
    }

    private EyeData eyes() {
        Minecraft mc = Minecraft.getInstance();
        EyeData eyes = mc.player == null ? null : ClientEyeCache.get(mc.player.getUUID());
        return eyes == null ? new EyeData() : eyes;
    }

    private int panelX(EyeSide side) {
        return side == EyeSide.LEFT ? left + 16 : left + W - 16 - PANEL_W;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (held == null) return;
        EyeData eyes = eyes();
        signature = signatureOf(eyes);
        for (EyeSide side : EyeSide.values()) {
            Eye current = eyes.get(side);
            EyeTransplants.Verdict verdict = EyeTransplants.check(eyes, side, held);
            String key = current.type == EyeType.REMOVED ? "screen.uchiha_ultimate.install" : "screen.uchiha_ultimate.replace";
            Button button = Button.builder(Component.translatable(key), b -> {
                UUNetwork.CH.sendToServer(new InstallEyePacket(hand == InteractionHand.OFF_HAND, side == EyeSide.RIGHT));
                onClose();
            }).bounds(panelX(side) + 13, top + 154, 124, 20).build();
            button.active = verdict.ok();
            addRenderableWidget(button);
        }
    }

    private String signature = "";

    private String signatureOf(EyeData e) {
        return e.left + "|" + e.right + "|" + e.eternalUnlocked + "|" + e.rinneUnlocked + "|" + e.blindMask + "|" + e.awakenedOwner;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || EyeItems.describe(mc.player.getItemInHand(hand)) == null) {
            onClose();
            return;
        }
        // a sincronizacao do servidor pode chegar com a tela aberta: refaz os botoes (Instalar/Substituir/desativado)
        String now = signatureOf(eyes());
        if (!now.equals(signature)) {
            signature = now;
            rebuildWidgets();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Escreve um texto centralizado com quebra de linha; devolve o proximo y livre. */
    private int wrapped(GuiGraphics g, Component text, int cx, int y, int maxWidth, int color) {
        for (FormattedCharSequence line : font.split(text, maxWidth)) {
            g.drawCenteredString(font, line, cx, y, color);
            y += 9;
        }
        return y;
    }

    private static Component ownerName(String owner) {
        return Component.translatable("eye_owner.uchiha_ultimate." + owner);
    }

    /** Linhas de previa (cor, texto) do que instalar o olho segurado neste lado vai causar. */
    private List<Component> previewLines(EyeTransplants.Preview pv) {
        List<Component> out = new ArrayList<>();
        switch (pv.verdict()) {
            case SAME_EYE:
                out.add(Component.translatable("preview.uchiha_ultimate.same"));
                return out;
            case INVALID_OWNER:
            case NOT_AN_EYE:
                out.add(Component.translatable("preview.uchiha_ultimate.invalid"));
                return out;
            default:
                break;
        }
        if (pv.unlocksRinne()) out.add(Component.translatable("preview.uchiha_ultimate.unlocks_rinne"));
        if (pv.unlocksEternal()) out.add(Component.translatable("preview.uchiha_ultimate.unlocks_eternal"));
        else if (pv.becomesEternal()) out.add(Component.translatable("preview.uchiha_ultimate.becomes_eternal"));
        if (pv.curesBlindness()) out.add(Component.translatable("preview.uchiha_ultimate.cures"));
        if (pv.levelAfter() < pv.levelBefore()) out.add(Component.translatable("preview.uchiha_ultimate.level_down"));
        else if (pv.levelAfter() > pv.levelBefore()) out.add(Component.translatable("preview.uchiha_ultimate.level_up"));
        if (pv.replaced().type != EyeType.REMOVED && pv.replaced().type != EyeType.NORMAL) {
            out.add(Component.translatable("preview.uchiha_ultimate.returns_eye"));
        }
        return out;
    }

    private static int previewColor(Component c) {
        String k = c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
        if (k.endsWith("level_down") || k.endsWith("invalid") || k.endsWith(".same")) return 0xFFE06060;
        if (k.endsWith("returns_eye")) return 0xFFB89898;
        return 0xFF8FE08F;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF050505);
        g.fill(left, top, left + W, top + H, 0xFF14090B);
        g.fill(left, top, left + W, top + 22, 0xFF3A0A0E);
        g.fill(left + 6, top + 24, left + W - 6, top + 25, 0xFF7A1A22);
        g.drawCenteredString(font, title, left + W / 2, top + 7, 0xFFE6D2D2);

        EyeData eyes = eyes();
        if (held != null) {
            ItemStack stack = minecraft.player.getItemInHand(hand);
            g.drawCenteredString(font, Component.translatable("screen.uchiha_ultimate.holding", stack.getHoverName()), left + W / 2, top + 30, 0xFFC8B4B4);
            g.renderItem(stack, left + W / 2 - 8, top + 42);
            if (held.hasOrigin()) {
                Component origin = Component.translatable(EyeOrigin.isPlayer(held.origin) ? "tooltip.uchiha_ultimate.eye_origin_player"
                        : "tooltip.uchiha_ultimate.eye_origin_npc", EyeOrigin.displayName(held.origin));
                g.drawCenteredString(font, origin, left + W / 2, top + 62, 0xFF9C8484);
            }
        }

        for (EyeSide side : EyeSide.values()) {
            Eye eye = eyes.get(side);
            int px = panelX(side);
            int cx = px + PANEL_W / 2;
            g.fill(px, top + 74, px + PANEL_W, top + 150, 0xFF1C0D10);
            g.drawCenteredString(font, Component.translatable("eye_side.uchiha_ultimate." + side.id), cx, top + 78, 0xFFE6D2D2);
            EyePainter.drawEye(g, cx, top + 102, 26, 16, eye.type);
            g.drawCenteredString(font, Component.translatable("eye.uchiha_ultimate." + eye.type.id), cx, top + 124, 0xFFB89898);
            int y = top + 134;
            if (!eye.owner.isEmpty()) {
                g.drawCenteredString(font, ownerName(eye.owner), cx, y, 0xFF8A7070);
                y += 9;
            }
            if (eye.hasOrigin() && y < top + 148) {
                g.drawCenteredString(font, Component.literal(EyeOrigin.displayName(eye.origin)), cx, y, 0xFF6E5A5A);
            }
            if (held != null) {
                int ty = top + 178;
                for (Component line : previewLines(EyeTransplants.preview(eyes, side, held))) {
                    ty = wrapped(g, line, cx, ty, PANEL_W, previewColor(line));
                    if (ty > top + 200) break;
                }
            }
        }

        renderEvolution(g, eyes, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partialTick);
        renderStepTooltip(g, mouseX, mouseY);
    }

    private void renderEvolution(GuiGraphics g, EyeData eyes, int mouseX, int mouseY) {
        int y0 = top + 206;
        g.fill(left + 6, y0, left + W - 6, y0 + 1, 0xFF7A1A22);
        g.drawCenteredString(font, Component.translatable("screen.uchiha_ultimate.evolution"), left + W / 2, y0 + 4, 0xFFE6D2D2);
        stepRects.clear();
        stepList.clear();
        List<EyeProgress.Step> steps = EyeProgress.steps(eyes);
        for (int i = 0; i < steps.size(); i++) {
            EyeProgress.Step st = steps.get(i);
            int x = left + 16 + (i % 2) * (W / 2 - 8);
            int y = y0 + 17 + (i / 2) * 15;
            String progress = st.done() ? "\u2714" : st.have() + "/" + st.need();
            Component line = Component.translatable(st.nameKey()).append(Component.literal(" " + progress));
            g.drawString(font, line, x, y, st.done() ? 0xFF8FE08F : 0xFFB89898, false);
            stepRects.add(new int[] {x, y - 1, W / 2 - 24, 11});
            stepList.add(st);
        }
    }

    private void renderStepTooltip(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < stepRects.size(); i++) {
            int[] r = stepRects.get(i);
            if (mouseX >= r[0] && mouseX <= r[0] + r[2] && mouseY >= r[1] && mouseY <= r[1] + r[3]) {
                EyeProgress.Step st = stepList.get(i);
                List<Component> tip = new ArrayList<>();
                tip.add(Component.translatable(st.nameKey()));
                tip.add(Component.translatable(st.hintKey(), st.arg().isEmpty() ? "-" : ownerName(st.arg())));
                g.renderComponentTooltip(font, tip, mouseX, mouseY);
                return;
            }
        }
    }
}
