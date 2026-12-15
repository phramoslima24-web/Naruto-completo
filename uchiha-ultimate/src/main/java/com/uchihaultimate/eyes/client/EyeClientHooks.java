package com.uchihaultimate.eyes.client;

import com.uchihaultimate.eyes.EyeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.InteractionHand;

/** Pontos de entrada do cliente (chamados por itens e pacotes via DistExecutor). */
public final class EyeClientHooks {
    private EyeClientHooks() {}

    private static final int NONE = 0;
    private static final int ACTIVE = 1;
    private static final int FADE = 2;
    private static final float FADE_TICKS = 30.0F;
    private static final float MAX_ALPHA = 0.78F; // nunca chega a tela totalmente preta

    private static int state = NONE;
    /** Retirada (vermelho escuro) ou instalacao (cor do olho que entra). */
    private static boolean installing;
    private static int installColor = 0xC01818;
    private static int side;
    private static int duration = 60;
    private static int clientTicks;
    private static float startTick;
    private static float fadeStart;
    private static float fadeFrom;

    public static void openTransplantScreen(InteractionHand hand) {
        Minecraft.getInstance().setScreen(new EyeTransplantScreen(hand));
    }

    /** Cor (RGB) de cada tipo de olho para os efeitos de instalacao/evolucao. */
    static int colorOf(EyeType type) {
        switch (type) {
            case BYAKUGAN:
                return 0xB9B4F0;
            case SHARINGAN:
                return 0xD01818;
            case MANGEKYO:
                return 0x9E0A0A;
            case ETERNAL:
                return 0x8A1AA8;
            case RINNEGAN:
                return 0xA68CD8;
            default:
                return 0x8A6A4A;
        }
    }

    private static EyeType typeOrdinal(int ordinal) {
        EyeType[] all = EyeType.values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : EyeType.NORMAL;
    }

    public static void procedure(int mode, int eyeSide, int ticks, int arg) {
        if (mode == 3) { // INSTALL_START
            state = ACTIVE;
            installing = true;
            installColor = colorOf(typeOrdinal(arg));
            side = eyeSide;
            duration = Math.max(1, ticks);
            startTick = clientTicks;
        } else if (mode == 4) { // INSTALL_DONE: o clarao da cor do olho substitui o escurecimento
            state = NONE;
            installing = false;
            flash(colorOf(typeOrdinal(arg)), 0.55F, 18);
        } else if (mode == 0) {
            installing = false;
            state = ACTIVE;
            side = eyeSide;
            duration = Math.max(1, ticks);
            startTick = clientTicks;
        } else if (mode == 1) {
            if (state == ACTIVE) beginFade(1.0F);
        } else {
            state = NONE;
            installing = false;
        }
    }

    // ------------------------------------------------------------------ feedback de evolucao (clarao + texto grande)

    private static float flashPeak;
    private static int flashColor = 0xFFFFFF;
    private static float flashStart;
    private static int flashTicks;
    private static String bannerKey = "";
    private static float bannerStart;
    private static final int BANNER_TICKS = 90;

    private static void flash(int color, float peak, int ticks) {
        flashColor = color;
        flashPeak = peak;
        flashStart = clientTicks;
        flashTicks = ticks;
    }

    /** Pacote EyeFeedbackPacket: instalacao concluida ou evolucao (Mangekyou, Eterno, Rinnegan, Rinne Sharingan). */
    public static void feedback(int kind, int arg) {
        switch (kind) {
            case 1: // MANGEKYOU
                flash(0x9E0A0A, 0.7F, 40);
                banner("feedback.uchiha_ultimate.mangekyou");
                break;
            case 2: // ETERNAL
                flash(0x8A1AA8, 0.8F, 55);
                banner("feedback.uchiha_ultimate.eternal");
                break;
            case 3: // RINNEGAN
                flash(0xA68CD8, 0.8F, 55);
                banner("feedback.uchiha_ultimate.rinnegan");
                break;
            case 4: // RINNE_SHARINGAN
                flash(0xFF2020, 0.85F, 60);
                banner("feedback.uchiha_ultimate.rinne_sharingan");
                break;
            case 5: // SIGHT
                flash(0xE8E0E0, 0.6F, 30);
                banner("feedback.uchiha_ultimate.sight");
                break;
            default: // INSTALLED: o clarao ja veio do INSTALL_DONE
                break;
        }
    }

    private static void banner(String key) {
        bannerKey = key;
        bannerStart = clientTicks;
    }

    private static void beginFade(float from) {
        state = FADE;
        fadeStart = clientTicks;
        fadeFrom = from;
    }

    public static void clientTick() {
        clientTicks++;
        if (Minecraft.getInstance().player == null) state = NONE;
    }

    public static void reset() {
        state = NONE;
        installing = false;
        flashTicks = 0;
        bannerKey = "";
    }

    public static void renderOverlay(GuiGraphics g, float partial, int w, int h) {
        renderFlash(g, partial, w, h);
        if (state == NONE) return;
        float now = clientTicks + partial;
        float strength;
        if (state == ACTIVE) {
            float t = Math.min(1.0F, Math.max(0.0F, (now - startTick) / duration));
            strength = t * t * (3.0F - 2.0F * t);
            if (now - startTick > duration + 40) state = NONE; // seguranca caso o servidor nao responda
        } else {
            float t = (now - fadeStart) / FADE_TICKS;
            if (t >= 1.0F) {
                state = NONE;
                return;
            }
            strength = fadeFrom * (1.0F - t);
        }
        boolean leftEye = side == 0;
        int half = w / 2;
        int x0 = leftEye ? 0 : half;
        // Escurecimento de METADE da tela, com borda suave junto ao centro
        for (int i = 0; i < half; i += 4) {
            float dist = leftEye ? (float) i / half : 1.0F - (float) i / half; // 0 = borda da tela, 1 = centro
            float falloff = dist < 0.6F ? 1.0F : Math.max(0.0F, 1.0F - (dist - 0.6F) / 0.4F);
            int a = (int) (255.0F * MAX_ALPHA * strength * falloff);
            if (a <= 0) continue;
            int xs = x0 + i;
            g.fill(xs, 0, Math.min(xs + 4, leftEye ? half : w), h, (a << 24) | (installing ? darken(installColor) : 0x0C0000));
        }
        // Pulso vermelho na borda externa
        float pulse = 0.5F + 0.5F * (float) Math.sin(now * 0.6F);
        int edgeAlpha = (int) (160.0F * strength * (0.5F + 0.5F * pulse));
        int ex = leftEye ? 0 : w - 6;
        g.fill(ex, 0, ex + 6, h, (edgeAlpha << 24) | (installing ? installColor : 0x8A0A0A));
        // Corte: linha vermelha que cresce a partir da borda ate o olho
        int lineLen = (int) (half * 0.85F * strength);
        int ly = (int) (h * 0.45F);
        int lx0 = leftEye ? 0 : w - lineLen;
        g.fill(lx0, ly, lx0 + lineLen, ly + 2, ((int) (230.0F * strength) << 24) | (installing ? installColor : 0xC01818));
        // Gotas de sangue escorrendo na metade escura
        for (int i = 0; i < 7; i++) {
            int gx = x0 + 12 + (i * 53) % Math.max(1, half - 24);
            int gy = (int) ((now * (2.0F + i % 3) + i * 41) % h);
            g.fill(gx, gy, gx + 2, gy + 7, ((int) (200.0F * strength) << 24) | (installing ? installColor : 0x9A0C0C));
        }
    }

    /** Versao escura de uma cor (fundo do escurecimento de metade da tela). */
    private static int darken(int rgb) {
        int r = ((rgb >> 16) & 0xFF) / 6;
        int gr = ((rgb >> 8) & 0xFF) / 6;
        int b = (rgb & 0xFF) / 6;
        return (r << 16) | (gr << 8) | b;
    }

    private static void renderFlash(GuiGraphics g, float partial, int w, int h) {
        float now = clientTicks + partial;
        if (flashTicks > 0 && flashPeak > 0.0F) {
            float t = (now - flashStart) / flashTicks;
            if (t >= 0.0F && t < 1.0F) {
                float a = flashPeak * (1.0F - t) * (1.0F - t);
                int alpha = (int) (255.0F * Math.min(1.0F, a));
                if (alpha > 0) g.fill(0, 0, w, h, (alpha << 24) | (flashColor & 0xFFFFFF));
            }
        }
        if (!bannerKey.isEmpty()) {
            float t = now - bannerStart;
            if (t < 0.0F || t > BANNER_TICKS) {
                bannerKey = "";
            } else {
                float fadeIn = Math.min(1.0F, t / 8.0F);
                float fadeOut = Math.min(1.0F, (BANNER_TICKS - t) / 20.0F);
                int alpha = (int) (255.0F * Math.min(fadeIn, fadeOut));
                if (alpha > 8) {
                    var font = Minecraft.getInstance().font;
                    net.minecraft.network.chat.Component text = net.minecraft.network.chat.Component.translatable(bannerKey);
                    g.pose().pushPose();
                    g.pose().translate(w / 2.0F, h * 0.28F, 0.0F);
                    g.pose().scale(2.2F, 2.2F, 1.0F);
                    g.drawCenteredString(font, text, 0, 0, (alpha << 24) | 0xFFE6E6);
                    g.pose().popPose();
                }
            }
        }
    }
}
