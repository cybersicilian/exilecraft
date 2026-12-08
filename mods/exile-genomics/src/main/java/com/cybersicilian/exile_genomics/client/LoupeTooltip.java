package com.cybersicilian.exile_genomics.client;

import com.cybersicilian.exile_genomics.BeeGenes;
import com.cybersicilian.exile_genomics.BreedersLoupe;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.GenomeKind;
import com.cybersicilian.exile_genomics.GenomeText;
import com.cybersicilian.exile_genomics.packet.SeedPacketItem;
import net.minecraft.network.chat.Component;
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

    /** A packet line's gene summary, with a loupe carried; a seed with no genes yet is a landrace, unbred. */
    public static Component packetLine(ItemStack seed) {
        Player player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null || !BreedersLoupe.carried(player)) return null;
        return GenomeKind.get(player.level().registryAccess(), GenomeKind.CROP).map(kind ->
                CropGenetics.seedGenome(seed).map(g -> GenomeText.summary(kind.set(), g))
                        .orElseGet(() -> Component.translatable("exile_genomics.unbred"))).orElse(null);
    }

    /** Complicated Bees' own prompts to analyze: the loupe reads without them. */
    private static boolean analyzerLine(Component c) {
        return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && (t.getKey().equals("gui.complicated_bees.not_analyzed") || t.getKey().equals("gui.complicated_bees.more_info"));
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        Player player = e.getEntity();
        if (player == null || !BreedersLoupe.carried(player)) return;
        if (BeeGenes.isBee(e.getItemStack())) {   // a bee shows its genes instead of the mod's "not analyzed" (#804)
            if (e.getToolTip().stream().noneMatch(LoupeTooltip::analyzerLine)) return;   // analyzed already: the mod shows them
            BeeGenes.lines(e.getItemStack(), 0).ifPresent(lines -> {
                e.getToolTip().removeIf(LoupeTooltip::analyzerLine);
                e.getToolTip().addAll(lines);
            });
            return;
        }
        // a packet reads as its selected line
        CropGenetics.seedGenome(SeedPacketItem.seedOf(e.getItemStack())).ifPresent(genome ->
                GenomeKind.get(player.level().registryAccess(), GenomeKind.CROP).ifPresent(kind -> {
                    for (Component line : GenomeText.lines(kind.set(), genome, 0)) e.getToolTip().add(line);
                }));
    }
}
