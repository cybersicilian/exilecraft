package com.cybersicilian.exile_tinkers.gunsmith.client;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.utils.Util;

/** A gun's build on its tooltip: what each part is made of and how well, and the fit. */
@EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
public final class GunTooltips {
    private GunTooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        GunBuild build = event.getItemStack().get(Gunsmith.GUN_BUILD.get());
        if (build == null) {
            return;
        }
        List<Component> lines = event.getToolTip();
        line(lines, "barrel", build.barrel());
        line(lines, "lock", build.lock());
        line(lines, "stock", build.stock());
        lines.add(Component.translatable("exile_tinkers.gun.tooltip.fit", grade(build.fit()))
                .withStyle(ChatFormatting.GRAY));
    }

    private static void line(List<Component> lines, String part, GunBuild.Piece piece) {
        MaterialVariantId id = MaterialVariantId.tryParse(piece.material());
        Component material = id == null ? Component.literal(piece.material())
                : Component.translatable(Util.makeTranslationKey("material", id.getId()));
        lines.add(Component.translatable("exile_tinkers.gun.tooltip.part",
                Component.translatable("exile_tinkers.gun.part." + part), grade(piece.grade()), material)
                .withStyle(ChatFormatting.GRAY));
    }

    private static Component grade(ForgeQuality q) {
        return Component.translatable("exile_tinkers.forging.quality." + q.id());
    }
}
