package br.nwar.client;

import br.nwar.mc.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Painel de guerras e diplomacia: resumo do jogador no alto, quatro abas e atualização automática. */
public class DiplomacyScreen extends Screen {
    private static final String[] TABS = {"villages", "wars", "relations", "history"};
    private static final int REFRESH_TICKS = 100, LINE_HEIGHT = 11, PANEL_WIDTH = 380;
    /** A aba escolhida vale também na próxima vez que o painel for aberto. */
    private static int lastTab;

    private Net.Snapshot snapshot;
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private final List<FormattedCharSequence> header = new ArrayList<>();
    private final List<Button> tabButtons = new ArrayList<>();
    private int tab, scroll, ticks;

    DiplomacyScreen(Net.Snapshot snapshot) {
        super(Component.translatable("nwar.screen.title"));
        this.snapshot = snapshot;
        this.tab = Math.max(0, Math.min(lastTab, TABS.length - 1));
    }

    private int panelWidth() { return Math.min(PANEL_WIDTH, width - 20); }
    private int left() { return (width - panelWidth()) / 2; }
    private int headerBottom() { return 22 + Math.max(1, header.size()) * LINE_HEIGHT; }
    private int tabsTop() { return headerBottom() + 4; }
    private int contentTop() { return tabsTop() + 24; }
    private int contentBottom() { return height - 34; }
    private int visibleLines() { return Math.max(1, (contentBottom() - contentTop() - 6) / LINE_HEIGHT); }

    @Override
    protected void init() {
        rebuildHeader();
        tabButtons.clear();
        int w = Math.min(92, (width - 20) / TABS.length);
        int x = (width - w * TABS.length) / 2;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            Button button = Button.builder(Component.translatable("nwar.screen." + TABS[i]), b -> select(index))
                    .bounds(x + i * w, tabsTop(), w - 2, 20).build();
            tabButtons.add(addRenderableWidget(button));
        }
        addRenderableWidget(Button.builder(Component.translatable("nwar.screen.refresh"), b -> Net.requestPanel())
                .bounds(width / 2 - 95, height - 28, 90, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("nwar.screen.close"), b -> onClose())
                .bounds(width / 2 + 5, height - 28, 90, 20).build());
        select(tab);
    }

    /** Chegou um estado novo do servidor: troca os dados sem fechar a tela nem perder a posição. */
    void update(Net.Snapshot fresh) {
        snapshot = fresh;
        int keep = scroll;
        rebuildHeader();
        rebuildLines();
        scroll = Math.max(0, Math.min(keep, maxScroll()));
    }

    private void rebuildHeader() {
        header.clear();
        for (Component c : snapshot.header()) header.addAll(font.split(c, panelWidth() - 16));
    }

    private void select(int index) {
        tab = index;
        lastTab = index;
        scroll = 0;
        for (int i = 0; i < tabButtons.size(); i++) tabButtons.get(i).active = i != tab;
        rebuildLines();
    }

    private void rebuildLines() {
        lines.clear();
        if (tab >= snapshot.tabs().size()) return;
        for (Component c : snapshot.tabs().get(tab)) {
            if (c.getString().isEmpty()) lines.add(FormattedCharSequence.EMPTY);
            else lines.addAll(font.split(c, panelWidth() - 20));
        }
    }

    private int maxScroll() { return Math.max(0, lines.size() - visibleLines()); }

    private void scrollBy(int amount) { scroll = Math.max(0, Math.min(maxScroll(), scroll + amount)); }

    @Override
    public void tick() {
        super.tick();
        if (++ticks >= REFRESH_TICKS) {
            ticks = 0;
            Net.requestRefresh();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scrollBy(-(int) Math.signum(delta) * 3);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ClientKeys.OPEN.matches(keyCode, scanCode)) { // a mesma tecla que abre também fecha
            onClose();
            return true;
        }
        switch (keyCode) {
            case GLFW.GLFW_KEY_UP -> scrollBy(-1);
            case GLFW.GLFW_KEY_DOWN -> scrollBy(1);
            case GLFW.GLFW_KEY_PAGE_UP -> scrollBy(-visibleLines());
            case GLFW.GLFW_KEY_PAGE_DOWN -> scrollBy(visibleLines());
            default -> { return super.keyPressed(keyCode, scanCode, modifiers); }
        }
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = left(), right = left + panelWidth();
        graphics.drawCenteredString(font, title, width / 2, 8, 0xFFD37F);

        // resumo do jogador
        graphics.fill(left, 20, right, headerBottom(), 0x90000000);
        int y = 23;
        if (header.isEmpty()) y += LINE_HEIGHT;
        for (FormattedCharSequence line : header) {
            graphics.drawString(font, line, left + 8, y, 0xFFFFFF);
            y += LINE_HEIGHT;
        }

        // conteúdo da aba
        int top = contentTop(), bottom = contentBottom();
        graphics.fill(left, top, right, bottom, 0x90000000);
        graphics.fill(left, top, right, top + 1, 0xFF6B5A33);
        graphics.fill(left, bottom - 1, right, bottom, 0xFF6B5A33);
        int visible = visibleLines();
        for (int i = scroll; i < lines.size() && i < scroll + visible; i++) {
            graphics.drawString(font, lines.get(i), left + 8, top + 5 + (i - scroll) * LINE_HEIGHT, 0xFFFFFF);
        }
        if (lines.size() > visible) { // barra de rolagem discreta
            int track = bottom - top - 4;
            int thumb = Math.max(12, track * visible / lines.size());
            int thumbTop = top + 2 + (track - thumb) * scroll / Math.max(1, maxScroll());
            graphics.fill(right - 4, thumbTop, right - 2, thumbTop + thumb, 0xFFB89B4F);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
