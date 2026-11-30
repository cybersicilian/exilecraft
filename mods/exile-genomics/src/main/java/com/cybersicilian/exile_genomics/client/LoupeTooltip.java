package com.cybersicilian.exile_genomics.client;

import com.cybersicilian.exile_genomics.BreedersLoupe;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.GenomeKind;
import com.cybersicilian.exile_genomics.GenomeText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * With a Breeder's Loupe anywhere in the inventory, a seed's tooltip shows what it shows (#54). The client has no
 * skill levels, so the tooltip reads at Farming 0; the loupe used on the seed reads the rest ({@link BreedersLoupe}).
 */
@EventBusSubscriber(modid = ExileGenomics.MODID, value = Dist.CLIENT)
public final class LoupeTooltip {
    private LoupeTooltip() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        Player player = e.getEntity();
        if (player == null || !BreedersLoupe.carried(player)) return;
        CropGenetics.seedGenome(e.getItemStack()).ifPresent(genome ->
                GenomeKind.get(player.level().registryAccess(), GenomeKind.CROP).ifPresent(kind -> {
                    for (Component line : GenomeText.lines(kind.set(), genome, 0)) e.getToolTip().add(line);
                }));
    }
}
