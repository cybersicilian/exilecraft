package com.cybersicilian.exile_genomics.client;

import com.cybersicilian.exile_genomics.BeeGenes;
import com.cybersicilian.exile_genomics.BreedersLoupe;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.GenomeKind;
import com.cybersicilian.exile_genomics.GenomeText;
import com.cybersicilian.exile_core.holder.HolderItem;
import net.minecraft.network.chat.Component;
import com.cybersicilian.exile_genomics.LivestockGenetics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * With a Breeder's Loupe anywhere in the inventory, a seed's or a bee's tooltip shows what it shows (#54, #804). The client has no
 * skill levels, so the tooltip reads at Farming 0; the loupe used on the seed reads the rest ({@link BreedersLoupe}).
 */
@EventBusSubscriber(modid = ExileGenomics.MODID, value = Dist.CLIENT)
public final class LoupeTooltip {
    private LoupeTooltip() {}

    /** Complicated Bees' own prompts to analyze: the loupe reads without them. */
    private static boolean analyzerLine(Component c) {
        return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && (t.getKey().equals("gui.complicated_bees.not_analyzed") || t.getKey().equals("gui.complicated_bees.more_info"));
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        Player player = e.getEntity();
        if (player == null) return;
        var piece = e.getItemStack().get(ExileGenomics.BIOTIC.get());
        if (piece != null) {
            var rib = piece.rib().name().toLowerCase(java.util.Locale.ROOT);
            var fleece = piece.fleece().name().toLowerCase(java.util.Locale.ROOT);
            e.getToolTip().add(Component.translatable("exile_genomics.biotic.line",
                    piece.wheat().line().orElse("Wheat"), Component.translatable("exile_genomics.allele.rib." + rib),
                    piece.sheep().line().orElse("Sheep"), Component.translatable("exile_genomics.allele.fleece." + fleece)));
            boolean coat = e.getItemStack().is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tconstruct", "plate_chestplate")));
            String action = coat ? (fleece.equals("clasp") ? "brace" : "lining")
                    : rib.equals("stiff") ? "shaft" : fleece.equals("clasp") ? "hook" : "reed";
            e.getToolTip().add(Component.translatable("exile_genomics.biotic." + action));
            return;
        }
        if (!BreedersLoupe.carried(player)) return;
        if (BeeGenes.isBee(e.getItemStack())) {   // a bee shows its genes instead of the mod's "not analyzed" (#804)
            if (e.getToolTip().stream().noneMatch(LoupeTooltip::analyzerLine)) return;   // analyzed already: the mod shows them
            BeeGenes.lines(e.getItemStack(), 0).ifPresent(lines -> {
                e.getToolTip().removeIf(LoupeTooltip::analyzerLine);
                e.getToolTip().addAll(lines);
            });
            return;
        }
        if (HolderItem.is(e.getItemStack()) && BeeGenes.isBee(HolderItem.itemOf(e.getItemStack()))) {   // a bee box: its selected bee
            BeeGenes.lines(HolderItem.itemOf(e.getItemStack()), 0).ifPresent(e.getToolTip()::addAll);
            return;
        }
        if (e.getItemStack().is(net.minecraft.tags.ItemTags.WOOL)) {
            var sample = e.getItemStack().get(ExileGenomics.GENOME.get());
            if (sample != null) LivestockGenetics.set(player.level().registryAccess()).ifPresent(set ->
                    e.getToolTip().addAll(GenomeText.lines(set, sample, 0)));
            return;
        }
        // a holder reads as its selected line
        CropGenetics.seedGenome(HolderItem.itemOf(e.getItemStack())).ifPresent(genome ->
                GenomeKind.get(player.level().registryAccess(), GenomeKind.CROP).ifPresent(kind -> {
                    for (Component line : GenomeText.lines(kind.set(), genome, 0)) e.getToolTip().add(line);
                }));
    }
}
