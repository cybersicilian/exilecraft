package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.LivestockGenetics;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Livestock on the genome in a real level (#316): the hooks, not the rules (those are GenomeTest in libs/exile-rules).
 * A cow rolls genes when it appears; two true-bred cows give a calf that carries one allele of each; a bountiful cow
 * drops more by its yield stat.
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class LivestockGameTest {
    private LivestockGameTest() {}

    static GeneSet set(GameTestHelper h) {
        Optional<GeneSet> s = LivestockGenetics.set(h.getLevel().registryAccess());
        if (s.isEmpty()) throw new AssertionError("no exile_genomics:livestock kind in the data");
        return s.get();
    }

    static Genome line(String yield, String fertility) {
        return new Genome("minecraft:cow", Map.of("yield", AllelePair.twice(yield), "fertility", AllelePair.twice(fertility),
                "temper", AllelePair.twice("calm"), "hardiness", AllelePair.twice("tender"), "coat", AllelePair.twice("plain")));
    }

    @GameTest(template = "empty")
    public static void aCowRollsGenesWhenItAppears(GameTestHelper h) {
        set(h);
        Cow cow = h.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        h.succeedWhen(() -> {
            Genome g = LivestockGenetics.stored(cow).orElseThrow(() -> new AssertionError("the cow has no genes"));
            h.assertTrue(g.species().equals("minecraft:cow"), "species is " + g.species());
            h.assertTrue(g.genes().keySet().containsAll(java.util.List.of("yield", "fertility", "temper", "hardiness", "coat")),
                    "genes are " + g.genes().keySet());
        });
    }

    @GameTest(template = "empty")
    public static void aCalfTakesOneAlleleFromEachParent(GameTestHelper h) {
        GeneSet set = set(h);
        Cow mother = h.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        Cow father = h.spawn(EntityType.COW, new BlockPos(2, 2, 1));
        LivestockGenetics.put(mother, line("bountiful", "fecund"));
        LivestockGenetics.put(father, line("meagre", "average"));
        Cow calf = EntityType.COW.create(h.getLevel());
        if (calf == null) throw new AssertionError("no calf");
        Genome g = LivestockGenetics.bred(h.getLevel(), mother, father, calf, 0).orElseThrow(() -> new AssertionError("no cross"));
        h.assertTrue(set.pair(g, set.gene("yield").orElseThrow()).equals(AllelePair.of("bountiful", "meagre")),
                "yield is " + g.genes().get("yield"));
        h.assertTrue(set.has(g, LivestockGenetics.TWINS), "a calf carrying fecund shows it (dominant)");
        h.assertTrue(LivestockGenetics.stored(calf).isPresent(), "the calf's genes are recorded on it");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void bountifulYieldsMoreAndMeagreLess(GameTestHelper h) {
        GeneSet set = set(h);
        h.assertTrue(set.stat(line("bountiful", "average"), LivestockGenetics.YIELD) > 1.4, "bountiful yields half again");
        h.assertTrue(set.stat(line("meagre", "average"), LivestockGenetics.YIELD) < 0.8, "meagre yields three quarters");
        h.assertTrue(Math.abs(set.stat(line("fair", "average"), LivestockGenetics.YIELD) - 1) < 1e-6, "fair yields as vanilla");
        h.succeed();
    }
}
