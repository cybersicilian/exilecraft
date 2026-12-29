package com.cybersicilian.exile_core.body.client;

import com.cybersicilian.exile_core.alchemy.AlchemyTables;
import com.cybersicilian.exile_core.alchemy.BrewItem;
import com.cybersicilian.exile_core.body.TreatmentItem;
import com.cybersicilian.exile_core.cue.client.DialFace;
import com.cybersicilian.exile_core.holder.HolderItem;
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
        pose.translate(g.guiWidth() / 2 + 0.5f, g.guiHeight() / 2 - 23.5f, 0);
        face(g.bufferSource().getBuffer(RenderType.gui()), pose.last().pose(), progress);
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
        DialFace.draw(v, m, 11.5f, DuskArt.opaque(Dusk.UNCOMMON), progress, true, DialFace.Mark.HEART);
    }
}
