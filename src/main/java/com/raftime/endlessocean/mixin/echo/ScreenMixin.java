package com.raftime.endlessocean.mixin.echo;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.echo.*;
import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import com.yuriscat.echowarrior.compat.client.SummonerScreen1211;
import com.yuriscat.echowarrior.compat.menu.SummonerMenu1211;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.*;

/** The mod's window draws skills from pictures of its six heroes. For ours the same row shows our three, with our words. */
@Mixin(value = SummonerScreen1211.class, remap = false)
public abstract class ScreenMixin extends AbstractContainerScreen<SummonerMenu1211> {
    private ScreenMixin(SummonerMenu1211 m, Inventory i, Component c) { super(m, i, c); }
    @Shadow @Final private static ResourceLocation SKILL_OCCUPIED;
    @Shadow @Final private static ResourceLocation SKILL_EMPTY;
    @Shadow private int contentLeft() { throw new AssertionError(); }
    @Shadow private EchoHeroType1211 heroType() { throw new AssertionError(); }

    @Inject(method = "renderSkills", at = @At("HEAD"), cancellable = true)
    private void endlessocean$skills(GuiGraphics g, boolean relic, CallbackInfo c) {
        Cast.Hero h = relic ? Heroes.of(heroType()) : null; if (h == null) return; c.cancel();
        for (int i = 0; i < 5; i++) {
            int x = contentLeft() + 61 + i * 22, y = topPos + 71; g.blit(i < Cast.SKILLS ? SKILL_OCCUPIED : SKILL_EMPTY, x, y, 0, 0, 20, 20, 20, 20); if (i >= Cast.SKILLS) continue; x += 2; y += 2;
            g.blit(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "textures/gui/echo_skills/" + h.id() + "_" + i + ".png"), x, y, 0, 0, 16, 16, 16, 16);
            // what is still missing of the active skill's rest lies over it as a shade that sinks
            int rest = i == 0 ? 16 - Math.min(16, menu.shieldChargeProgress() * 16 / 1000) : 0; if (rest > 0) g.fill(x, y, x + 16, y + rest, 0xA0101820);
            if ((menu.enabledSkills() & 1 << i) == 0) { g.fill(x, y, x + 16, y + 16, 0xA0101010); for (int k = 2; k < 14; k++) g.fill(x + k, y + k, x + k + 2, y + k + 1, 0xFFC04040); }
        }
    }

    @Inject(method = "renderSkillTooltip", at = @At("HEAD"), cancellable = true)
    private void endlessocean$words(GuiGraphics g, int skill, int x, int y, CallbackInfo c) {
        Cast.Hero h = Heroes.of(heroType()); if (h == null) return; c.cancel(); if (skill < 0 || skill >= Cast.SKILLS) return; String k = "endlessocean.skill." + h.id() + "." + skill;
        List<FormattedCharSequence> out = new ArrayList<>(font.split(Component.translatable(k + ".name").withStyle(ChatFormatting.GOLD), 200)); out.addAll(font.split(Component.translatable(k + ".text"), 200));
        out.addAll(font.split(Component.translatable((menu.enabledSkills() & 1 << skill) != 0 ? "endlessocean.echo.skill_on" : "endlessocean.echo.skill_off").withStyle(ChatFormatting.GRAY), 200)); out.addAll(font.split(Component.translatable(hasShiftDown() ? "endlessocean.skill.rules" : "endlessocean.echo.skill_more").withStyle(ChatFormatting.DARK_GRAY), 200)); g.renderTooltip(font, out, x, y);
    }
}
