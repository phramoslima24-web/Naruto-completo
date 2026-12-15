package com.narutotoaddon.clanexpansion.client;

import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import com.narutotoaddon.clanexpansion.clan.ClanService;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraft.client.gui.GuiGraphics;

/** Linha de status do cla no canto superior esquerdo (cla, graduacao, reputacao e missao). */
public final class ClanHud implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.renderDebug || mc.player == null) return;
        Clan clan = Clan.byId(ClientClanData.clan);
        if (clan == null) return;
        int y = 4;
        Component line = Component.translatable("hud.narutoto_clanexpansion.status", clan.displayName(),
                ClanGrade.byLevel(ClientClanData.grade).display(), ClientClanData.rep, ClanService.repTitle(ClientClanData.rep));
        g.drawString(mc.font, line, 4, y, 0xFFFFFF, true);
        y += 10;
        if (ClientClanData.traitor) {
            g.drawString(mc.font, Component.translatable("hud.narutoto_clanexpansion.traitor"), 4, y, 0xAA0000, true);
            y += 10;
        }
        if (!ClientClanData.mission.isEmpty()) {
            Component name = Component.translatable("mission.narutoto_clanexpansion." + ClientClanData.mission + ".name");
            g.drawString(mc.font, Component.translatable("hud.narutoto_clanexpansion.mission", name,
                    ClientClanData.progress, ClientClanData.goal), 4, y, 0xFFD27F, true);
            y += 10;
        }
        if (ClientClanData.revolt) {
            g.drawString(mc.font, Component.translatable("hud.narutoto_clanexpansion.revolt",
                    ClientClanData.revProgress, ClientClanData.revGoal), 4, y, 0xFF5555, true);
        }
    }
}
