package com.cybersicilian.exile_core.body.client;

import com.cybersicilian.exile_core.alchemy.AlchemyTables;
import com.cybersicilian.exile_core.alchemy.BrewItem;
import com.cybersicilian.exile_core.body.TreatmentItem;
import com.cybersicilian.exile_core.cue.client.CueRenderer;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import org.joml.Matrix4f;

/** Timed self-care only. The active hand owns the clock, so a release or switch leaves no lingering dial. */
final class HealingDial {
    private HealingDial() {}

    static void render(GuiGraphics g, LocalPlayer player, float partial) {
        if (!player.isUsingItem() || !player.isAlive() || player.isSpectator()) return;
        ItemStack stack = player.getUseItem();
        if (HolderItem.is(stack)) stack = HolderItem.lines(stack).selectedItem();
        if (!healing(stack)) return;
        int duration = stack.getUseDuration(player);
        if (duration <= 0) return;
        float progress = Math.clamp((duration - player.getUseItemRemainingTicks() + partial) / duration, 0f, 1f);

        // Above the sight, clear of the attack meter and the crouching distance readout.
        var pose = g.pose();
        pose.pushPose();
        pose.translate(g.guiWidth() / 2, g.guiHeight() / 2 - 24, 0);
        face(g.bufferSource().getBuffer(RenderType.gui()), pose.last().pose(), progress);
        DuskArt.bitmap(g, -2, -2, HudGlyph.HEART.rows(), HudGlyph.SIZE, HudGlyph.SIZE, DuskArt.opaque(Dusk.TEXT));
        pose.popPose();
    }

    private static boolean healing(ItemStack stack) {
        if (stack.getItem() instanceof TreatmentItem) return true;
        if (stack.getItem() instanceof BrewItem) {
            var brew = BrewItem.brew(stack);
            if (brew == null || brew.sludge()) return false;
            for (var effect : brew.effects()) {
                var spec = AlchemyTables.effect(effect.id());
                if (spec != null && (spec.heal() > 0 || "minecraft:regeneration".equals(spec.mobEffect())
                        || "minecraft:instant_health".equals(spec.mobEffect()))) return true;
            }
            return false;
        }
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion == null || stack.getUseAnimation() != UseAnim.DRINK) return false;
        for (var effect : potion.getAllEffects()) {
            if (effect.is(MobEffects.HEAL) || effect.is(MobEffects.REGENERATION)) return true;
        }
        return false;
    }

    static void face(VertexConsumer v, Matrix4f m, float progress) {
        CueRenderer.ring(v, m, 0, 11, DuskArt.opaque(Dusk.EDGE), 0, 1, 48);
        CueRenderer.ring(v, m, 9, 10, DuskArt.opaque(Dusk.GILT), 0, 1, 48);
        CueRenderer.ring(v, m, 5, 8, DuskArt.opaque(Dusk.SLOT_EDGE), 0, 1, 48);
        // GUI y grows down, so noon is half a turn and clockwise runs toward zero.
        float tip = 0.5f - progress;
        if (progress > 0) CueRenderer.ring(v, m, 5, 8, DuskArt.opaque(Dusk.UNCOMMON), tip, 0.5f, 48);
        CueRenderer.ring(v, m, 4, 9, DuskArt.opaque(Dusk.GILT_HI), tip - 0.02f, tip + 0.02f, 3);
    }
}
