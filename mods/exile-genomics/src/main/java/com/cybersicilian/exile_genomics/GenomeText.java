package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.Gene;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * How a genome reads (#54, design rule 1, "you can see the genes"). What shows is always readable; what a breeder
 * knows more comes with Farming: the carried allele and hybrid vigor at 30, whether the organism breeds true at 60.
 */
public final class GenomeText {
    public static final int CARRIED_LEVEL = 30, TRUE_BRED_LEVEL = 60;

    private GenomeText() {}

    public static Component gene(Gene gene) {
        return Component.translatable("exile_genomics.gene." + gene.id());
    }

    public static Component allele(Gene gene, String allele) {
        return Component.translatable("exile_genomics.allele." + gene.id() + "." + allele);
    }

    /**
     * What shows, in a few words: the alleles that show and aren't the wild type ({@code Bountiful, Brisk}), the
     * line's name before them when it has one, or "Wild type". A seed packet's tooltip names its lines with this.
     */
    public static Component summary(GeneSet set, Genome genome) {
        MutableComponent out = Component.empty();
        genome.line().ifPresent(l -> out.append(Component.literal(l).withStyle(ChatFormatting.GOLD)).append(": "));
        boolean any = false;
        for (Gene g : set.genes()) {
            String shows = set.showing(genome, g).id();
            if (shows.equals(g.wild().id())) continue;
            if (any) out.append(", ");
            out.append(allele(g, shows));
            any = true;
        }
        if (!any) out.append(Component.translatable("exile_genomics.wild_type"));
        return out;
    }

    /** One line per gene, {@code Yield: bountiful (carries meagre)}, then the true-bred mark and hybrid vigor. */
    public static List<Component> lines(GeneSet set, Genome genome, int farmingLevel) {
        List<Component> out = new ArrayList<>();
        genome.line().ifPresent(l -> out.add(Component.translatable("exile_genomics.line", l).withStyle(ChatFormatting.GOLD)));
        for (Gene g : set.genes()) {
            MutableComponent line = Component.empty().append(gene(g)).append(": ")
                    .append(Component.empty().append(allele(g, set.showing(genome, g).id())).withStyle(ChatFormatting.WHITE));
            if (farmingLevel >= CARRIED_LEVEL) {
                String carried = g.carried(set.pair(genome, g)).id();
                if (!set.pair(genome, g).homozygous())
                    line.append(Component.translatable("exile_genomics.carries", allele(g, carried)).withStyle(ChatFormatting.DARK_GRAY));
            }
            out.add(line.withStyle(ChatFormatting.GRAY));
        }
        if (farmingLevel >= TRUE_BRED_LEVEL) {
            out.add(set.trueBred(genome)
                    ? Component.translatable("exile_genomics.true_bred").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("exile_genomics.not_true_bred").withStyle(ChatFormatting.DARK_GRAY));
        }
        int vigor = (int) Math.round(set.heterozygosity(genome) * 100);
        if (farmingLevel >= CARRIED_LEVEL && vigor > 0 && !set.vigor().isEmpty())
            out.add(Component.translatable("exile_genomics.vigor", vigor).withStyle(ChatFormatting.AQUA));
        return out;
    }
}
