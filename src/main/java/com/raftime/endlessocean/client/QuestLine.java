package com.raftime.endlessocean.client;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.echo.Quests;
import com.raftime.endlessocean.mixin.MerchantAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.trading.*;
import net.neoforged.neoforge.client.event.*;

import java.util.*;

/** Marks the quest in a trade list: a frame and a star, and words under the pointer. */
final class QuestLine {
    private QuestLine() {}
    private static ResourceLocation at(String n) { return ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "textures/gui/quest/" + n + ".png"); }
    private static final ResourceLocation FRAME = at("quest_frame"), HOVER = at("quest_frame_hover"), DONE = at("quest_frame_done"), STAR = at("quest_star_small");
    /** The row it stands in now, 0 to 6, or -1 when it is scrolled out of sight or there is none. */
    private static int row(MerchantScreen s) { MerchantOffers o = s.getMenu().getOffers(); int n = o.size() - 1; if (n < 0 || !Quests.is(o.get(n))) return -1; int r = n - (n + 1 > 7 ? ((MerchantAccess) s).endlessocean$scroll() : 0); return r >= 0 && r < 7 ? r : -1; }
    private static MerchantOffer offer(MerchantScreen s) { MerchantOffers o = s.getMenu().getOffers(); return o.get(o.size() - 1); }
    private static boolean over(MerchantScreen s, int r, double x, double y) { x -= s.getGuiLeft() + 5; y -= s.getGuiTop() + 18 + r * 20; return x >= 0 && x < 88 && y >= 0 && y < 20; }
    /** Under the wares, over the button. */
    static void frame(ContainerScreenEvent.Render.Foreground e) {
        if (!(e.getContainerScreen() instanceof MerchantScreen s) || row(s) < 0) return; int r = row(s), y = 18 + r * 20; boolean done = offer(s).isOutOfStock();
        com.mojang.blaze3d.systems.RenderSystem.enableBlend(); e.getGuiGraphics().blit(done ? DONE : over(s, r, e.getMouseX(), e.getMouseY()) ? HOVER : FRAME, 5, y, 0, 0, 88, 20, 88, 20); if (!done) e.getGuiGraphics().blit(STAR, 40, y + 5, 0, 0, 9, 9, 9, 9); com.mojang.blaze3d.systems.RenderSystem.disableBlend();
    }
    static void words(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof MerchantScreen s) || row(s) < 0 || !over(s, row(s), e.getMouseX(), e.getMouseY())) return; double x = e.getMouseX() - s.getGuiLeft() - 5; if (x < 22 || x > 64) return; // the wares have words of their own
        MerchantOffer o = offer(s); String who = Quests.person(o.getResult()); List<Component> t = new ArrayList<>(); t.add(Component.translatable("endlessocean.quest").withStyle(ChatFormatting.GOLD)); t.add(Component.translatable("endlessocean.quest." + who)); t.add(Component.translatable("endlessocean.quest.gives", Component.translatable("endlessocean.echo." + who + ".name")).withStyle(ChatFormatting.GRAY));
        if (o.isOutOfStock()) t.add(Component.translatable(o.getDemand() == Quests.OWNED ? "endlessocean.quest.owned" : "endlessocean.quest.done").withStyle(ChatFormatting.DARK_RED)); e.getGuiGraphics().renderComponentTooltip(s.getMinecraft().font, t, e.getMouseX(), e.getMouseY());
    }
}
