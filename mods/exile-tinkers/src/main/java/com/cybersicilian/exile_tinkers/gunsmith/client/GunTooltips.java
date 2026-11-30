package com.cybersicilian.exile_tinkers.gunsmith.client;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.GunForms;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.utils.Util;

/**
 * A gun's build on its tooltip: its rarity and maker, what each part is made of, how well and to what form (and what
 * that form does), the fit, and a relic's flavour line. A loose gun part shows its form too.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
public final class GunTooltips {
    private GunTooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        List<Component> lines = event.getToolTip();
        GunBuild build = event.getItemStack().get(Gunsmith.GUN_BUILD.get());
        if (build == null) {
            ResourceLocation form = event.getItemStack().get(Gunsmith.GUN_FORM.get());
            if (form != null) {
                form(lines, form);
            }
            return;
        }
        GunForm.Rarity rarity = build.rarity();
        Component maker = build.house().<Component>map(h -> Component.translatable(h.key()))
                .orElse(Component.translatable("exile_tinkers.gun.house.none"));
        lines.add(Component.translatable("exile_tinkers.gun.tooltip.rarity",
                Component.translatable("exile_tinkers.gun.rarity." + rarity.id()).withColor(rarity.color), maker)
                .withStyle(ChatFormatting.GRAY));
        line(lines, "barrel", build.barrel());
        line(lines, "lock", build.lock());
        line(lines, "stock", build.stock());
        lines.add(Component.translatable("exile_tinkers.gun.tooltip.fit", grade(build.fit()))
                .withStyle(ChatFormatting.GRAY));
        build.relic().ifPresent(r -> lines.add(Component.translatable(r.key() + ".flavour")
                .withStyle(ChatFormatting.RED, ChatFormatting.ITALIC)));
    }

    /** A form's word and what it does, as the forms' keys name them ({@code GunForms}). */
    private static void form(List<Component> lines, ResourceLocation form) {
        String key = GunForms.key(form);
        lines.add(Component.translatable("exile_tinkers.gun.tooltip.form", Component.translatable(key),
                Component.translatable(key + ".desc")).withStyle(ChatFormatting.DARK_AQUA));
    }

    private static void line(List<Component> lines, String part, GunBuild.Piece piece) {
        MaterialVariantId id = MaterialVariantId.tryParse(piece.material());
        Component material = id == null ? Component.literal(piece.material())
                : Component.translatable(Util.makeTranslationKey("material", id.getId()));
        lines.add(Component.translatable("exile_tinkers.gun.tooltip.part",
                Component.translatable("exile_tinkers.gun.part." + part), grade(piece.grade()), material)
                .withStyle(ChatFormatting.GRAY));
        piece.form().ifPresent(f -> form(lines, f));
    }

    private static Component grade(ForgeQuality q) {
        return Component.translatable("exile_tinkers.forging.quality." + q.id());
    }
}
