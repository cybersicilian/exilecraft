package com.cybersicilian.exile_tinkers.gunsmith.client;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.GunPlans;
import com.cybersicilian.exile_tinkers.gunsmith.GunForms;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.cybersicilian.exile_tinkers.modifier.client.ModifierIcons;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import slimeknights.tconstruct.library.utils.Util;

/**
 * A gun's build on its tooltip: its rarity and maker, what each part is made of, how well and to what form (and what
 * that form does), the fit, and a relic's flavour line. A loose gun part shows its form too. Drawn as icons: the grade's
 * with the maker, then the three parts in their materials, each with its grade, and the fit's look; Alt gives the words.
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
            if (GunBuild.parts().contains(event.getItemStack().getItem())) {
                lines.add(Component.translatable("exile_tinkers.fit.tolerance",
                        GunPlans.GunPlan.finishingTolerance(event.getItemStack())).withStyle(ChatFormatting.GRAY));
            }
            ResourceLocation form = event.getItemStack().get(Gunsmith.GUN_FORM.get());
            if (form != null) {
                form(lines, form);
            }
            return;
        }
        lines.add(rarity(build));
        line(lines, "barrel", build.barrel());
        line(lines, "lock", build.lock());
        line(lines, "stock", build.stock());
        lines.add(fit(build));
        build.relic().ifPresent(r -> lines.add(Component.translatable(r.key() + ".flavour")
                .withStyle(ChatFormatting.RED, ChatFormatting.ITALIC)));
    }

    @SubscribeEvent
    public static void icons(RenderTooltipEvent.GatherComponents event) {
        GunBuild build = event.getItemStack().get(Gunsmith.GUN_BUILD.get());
        if (build == null || IconLine.words()) {
            return;
        }
        List<Either<FormattedText, TooltipComponent>> tooltip = event.getTooltipElements();
        List<Piece> made = new ArrayList<>();
        addGrade(made, build.grade());
        made.add(Piece.text(maker(build), 0xFF000000 | build.rarity().color));
        IconLine.swap(tooltip, rarity(build), made);

        List<Piece> parts = new ArrayList<>();
        addPart(parts, Gunsmith.BARREL.get(), build.barrel());
        addPart(parts, Gunsmith.LOCK.get(), build.lock());
        addPart(parts, Gunsmith.STOCK.get(), build.stock());
        ForgedTools.fitModifier(build.fit()).flatMap(ModifierIcons::icon).ifPresent(parts::add);
        parts.add(Piece.hint());
        if (IconLine.swap(tooltip, part("barrel", build.barrel()), parts)) {
            remove(tooltip, part("lock", build.lock()));
            remove(tooltip, part("stock", build.stock()));
            remove(tooltip, fit(build));
        }
    }

    private static void addPart(List<Piece> row, ToolPartItem item, GunBuild.Piece piece) {
        MaterialVariantId id = MaterialVariantId.tryParse(piece.material());
        row.add(Piece.item(id == null ? new ItemStack(item) : item.withMaterialForDisplay(id)));
        addGrade(row, piece.grade());
        row.add(Piece.gap(3));
    }

    /** A grade's icon; a Plain piece has none, as a Plain tool has no grade modifier. */
    private static void addGrade(List<Piece> row, ForgeQuality grade) {
        if (grade != ForgeQuality.PLAIN) {
            ModifierIcons.icon(ForgedTools.qualityModifier(grade)).ifPresent(row::add);
        }
    }

    private static void remove(List<Either<FormattedText, TooltipComponent>> tooltip, Component words) {
        int at = IconLine.find(tooltip, words);
        if (at >= 0) {
            tooltip.remove(at);
        }
    }

    private static Component maker(GunBuild build) {
        return build.house().<Component>map(h -> Component.translatable(h.key()))
                .orElse(Component.translatable("exile_tinkers.gun.house.none"));
    }

    private static Component rarity(GunBuild build) {
        GunForm.Rarity rarity = build.rarity();
        return Component.translatable("exile_tinkers.gun.tooltip.rarity",
                Component.translatable("exile_tinkers.gun.rarity." + rarity.id()).withColor(rarity.color), maker(build))
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component fit(GunBuild build) {
        return Component.translatable("exile_tinkers.gun.tooltip.fit", grade(build.fit())).withStyle(ChatFormatting.GRAY);
    }

    /** A form's word and what it does, as the forms' keys name them ({@code GunForms}). */
    private static void form(List<Component> lines, ResourceLocation form) {
        String key = GunForms.key(form);
        lines.add(Component.translatable("exile_tinkers.gun.tooltip.form", Component.translatable(key),
                Component.translatable(key + ".desc")).withStyle(ChatFormatting.DARK_AQUA));
    }

    private static void line(List<Component> lines, String part, GunBuild.Piece piece) {
        lines.add(part(part, piece));
        piece.form().ifPresent(f -> form(lines, f));
    }

    private static Component part(String part, GunBuild.Piece piece) {
        MaterialVariantId id = MaterialVariantId.tryParse(piece.material());
        Component material = id == null ? Component.literal(piece.material())
                : Component.translatable(Util.makeTranslationKey("material", id.getId()));
        return Component.translatable("exile_tinkers.gun.tooltip.part",
                Component.translatable("exile_tinkers.gun.part." + part), grade(piece.grade()), material)
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component grade(ForgeQuality q) {
        return Component.translatable("exile_tinkers.forging.quality." + q.id());
    }
}
