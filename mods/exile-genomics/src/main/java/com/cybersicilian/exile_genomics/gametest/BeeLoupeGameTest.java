package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile_core.compat.bees.WildBees;
import com.cybersicilian.exile_genomics.BeeGenes;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.GenomeText;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The loupe reads a Complicated Bees bee (#804), against the real mod (run with {@code -PwithBees}): a scooped wild
 * princess (#811) shows its species first and every gene; at Farming 60 it reads as true-bred, since a wild bee's two
 * chromosomes are its species' own. Registered by {@link ExileGenomics} only when Complicated Bees is loaded.
 */
@PrefixGameTestTemplate(false)
public final class BeeLoupeGameTest {
    private BeeLoupeGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileGenomics.MODID, timeoutTicks = 100)
    public static void theLoupeReadsABee(GameTestHelper h) {
        List<ItemStack> caught = WildBees.scoop(h.spawn(EntityType.BEE, new BlockPos(1, 2, 1)));
        if (caught.isEmpty()) { h.fail("No princess from a scooped bee"); return; }
        ItemStack princess = caught.get(0);
        List<Component> shown = BeeGenes.lines(princess, 0).orElse(List.of());
        List<Component> full = BeeGenes.lines(princess, GenomeText.TRUE_BRED_LEVEL).orElse(List.of());
        if (shown.size() < 5) { h.fail("A bee should show its species and genes, read " + shown); return; }
        if (!(shown.get(0).getContents() instanceof TranslatableContents t) || !t.getKey().equals("gene.complicated_bees.species_label")) {
            h.fail("The species should read first, read " + shown.get(0));
            return;
        }
        Component last = full.get(full.size() - 1);
        if (full.size() != shown.size() + 1 || !(last.getContents() instanceof TranslatableContents tb)
                || !tb.getKey().equals("exile_genomics.true_bred_bee")) {
            h.fail("At Farming 60 a wild bee should read true-bred, read " + last);
            return;
        }
        h.succeed();
    }
}
