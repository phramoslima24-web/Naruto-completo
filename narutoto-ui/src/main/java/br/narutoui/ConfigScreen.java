
package br.narutoui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;

final class ConfigScreen extends Screen {
    private final Screen parent;
    private Layout layout;
    private int page;

    ConfigScreen(Screen parent) {
        super(Hud.t("config"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        var flags = new ArrayList<>(Cfg.FLAGS.entrySet());
        int total = flags.size() + 3;
        layout = Layout.of(width, height, total);
        page = Math.min(page, layout.pages() - 1);
        int first = page * layout.perPage();

        for (int i = first; i < Math.min(total, first + layout.perPage()); i++) {
            if (i < flags.size()) {
                toggle(i, flags.get(i).getKey(), flags.get(i).getValue());
            } else if (i == flags.size()) {
                slider(i, "escala", Cfg.SCALE, 0.6, 1.5);
            } else if (i == flags.size() + 1) {
                slider(i, "intensidade", Cfg.INTENSITY, 0, 2.0);
            } else {
                slider(i, "volume", Cfg.VOLUME, 0, 1.0);
            }
        }

        int y = height - 22;

        Button prev = addRenderableWidget(
                Button.builder(Component.literal("<"), b -> turn(-1))
                        .bounds(width / 2 - 80, y, 20, 20)
                        .build()
        );

        Button next = addRenderableWidget(
                Button.builder(Component.literal(">"), b -> turn(1))
                        .bounds(width / 2 + 60, y, 20, 20)
                        .build()
        );

        prev.active = page > 0;
        next.active = page < layout.pages() - 1;

        addRenderableWidget(
                Button.builder(Component.translatable("gui.done"), b -> onClose())
                        .bounds(width / 2 - 56, y, 112, 20)
                        .build()
        );
    }

    private void turn(int delta) {
        int target = Math.max(0, Math.min(layout.pages() - 1, page + delta));

        if (target != page) {
            page = target;
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        turn(delta > 0 ? -1 : 1);
        return true;
    }

    private void toggle(int i, String key, ForgeConfigSpec.BooleanValue configValue) {
        addRenderableWidget(
                Button.builder(label(key, configValue.get()), b -> {
                    configValue.set(!configValue.get());
                    b.setMessage(label(key, configValue.get()));
                }).bounds(layout.x(width, i), layout.y(i), layout.width(), 18)
                        .build()
        );
    }

    private static Component label(String key, boolean on) {
        return Hud.t("opcao." + key)
                .copy()
                .append(": ")
                .append(Component.translatable(on ? "options.on" : "options.off"));
    }

    private void slider(int i, String key, ForgeConfigSpec.DoubleValue configValue,
                        double min, double max) {

        addRenderableWidget(
                new AbstractSliderButton(
                        layout.x(width, i),
                        layout.y(i),
                        layout.width(),
                        18,
                        Component.empty(),
                        (configValue.get() - min) / (max - min)
                ) {
                    {
                        updateMessage();
                    }

                    @Override
                    protected void updateMessage() {
                        setMessage(
                                Hud.t("opcao." + key)
                                        .copy()
                                        .append(": " + Math.round(
                                                (min + this.value * (max - min)) * 100
                                        ) + "%")
                        );
                    }

                    @Override
                    protected void applyValue() {
                        configValue.set(min + this.value * (max - min));
                    }
                }
        );
    }

    @Override
    public void onClose() {
        Cfg.SPEC.save();
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.drawCenteredString(
                font,
                title.copy().append(" " + (page + 1) + "/" + layout.pages()),
                width / 2,
                8,
                0xFFD27F
        );
        super.render(g, mx, my, partial);
    }
}
