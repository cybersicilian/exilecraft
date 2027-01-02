package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.Gene;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.HusbandryPerks;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Husbandry's Stockbreeder perks on Exile Genomics livestock (#1818; ids in Core's {@link HusbandryPerks}):
 * <ul>
 *   <li><b>Pedigree</b> ({@code husbandry.pedigree}): every animal bred by a holder carries a persistent
 *       three-generation pedigree card (parents, grandparents, great-grandparents) read by the Breeder's Loupe.</li>
 *   <li><b>Crossbreed</b> ({@code husbandry.crossbreed}): crossing two parents of different lines (or differing
 *       phenotypes) founds a named new crossbred line and promotes one beneficial allele from the parents.</li>
 *   <li><b>Hardy Line</b> ({@code husbandry.hardy_line}): breeding a line in a cold/freezing or dry climate imprints
 *       that climate's hardiness onto the offspring so its line thrives there without a barn penalty.</li>
 *   <li><b>Wild Blood</b> ({@code husbandry.wild_blood}): crossing a named tame line with a wild landrace animal
 *       infuses a wild trait allele (bountiful, fecund, or climate hardiness) into the breed.</li>
 * </ul>
 */
public final class LivestockPerks {
    static final String PEDIGREE_TAG = "exile_pedigree";
    static final String HARDY_CLIMATE_TAG = "exile_hardy_climate";
    private static final String[] BENEFICIAL_GENES = {"yield", "fertility", "temper", "hardiness"};

    private LivestockPerks() {}

    /**
     * Applies Stockbreeder perks to a newly bred calf's genome and persistent tags. Returns the updated genome.
     */
    public static Genome applyBreeding(ServerLevel level, @Nullable Player breeder, GeneSet set,
                                       Entity mother, Genome motherGenome,
                                       Entity father, Genome fatherGenome,
                                       Entity young, Genome child) {
        if (!(breeder instanceof ServerPlayer p) || !NicheActs.real(p)) return child;
        Genome out = child;
        boolean wildBloodApplied = false;

        // Crossbreed: crossing two distinct lines or differing phenotypes founds a named new line.
        if (ExileSkills.has(p, HusbandryPerks.CROSSBREED) && isOutcross(set, motherGenome, fatherGenome)) {
            out = promoteBestAllele(set, motherGenome, fatherGenome, out);
            if (out.line().isEmpty()) {
                out = out.named(crossLineName(motherGenome, fatherGenome));
            }
        }

        // Wild Blood: crossing a tame named line with a wild (unnamed) landrace infuses a wild trait.
        if (ExileSkills.has(p, HusbandryPerks.WILD_BLOOD)
                && (motherGenome.line().isPresent() != fatherGenome.line().isPresent())) {
            out = infuseWildTrait(level, set, out);
            if (out.line().isEmpty()) {
                String base = motherGenome.line().orElseGet(() -> fatherGenome.line().orElse("Wild"));
                out = out.named(base + " Wildblood");
            }
            wildBloodApplied = true;
        }

        // Hardy Line: breeding in a cold/freezing or dry climate imprints hardiness to that climate.
        if (ExileSkills.has(p, HusbandryPerks.HARDY_LINE) && out.locked().filter("hardiness"::equals).isEmpty()) {
            RoomClimate.Outdoor outdoor = RoomClimates.outdoor(level, young.blockPosition());
            RoomClimate.Warmth warmth = RoomClimate.Warmth.of(outdoor.tempC());
            RoomClimate.Wetness wetness = RoomClimate.Wetness.of(outdoor.humidity());
            if (warmth == RoomClimate.Warmth.COLD || warmth == RoomClimate.Warmth.FREEZING) {
                out = imprintHardiness(set, out, LivestockTraits.FROST_HARDY);
                young.getPersistentData().putString(HARDY_CLIMATE_TAG, "cold");
            } else if (wetness == RoomClimate.Wetness.DRY) {
                out = imprintHardiness(set, out, LivestockTraits.DROUGHT_HARDY);
                young.getPersistentData().putString(HARDY_CLIMATE_TAG, "dry");
            }
        }

        // Pedigree: record up to three generations of lineage on the offspring.
        if (ExileSkills.has(p, HusbandryPerks.PEDIGREE)) {
            recordPedigree(mother, motherGenome, father, fatherGenome, young, wildBloodApplied);
        }

        return out;
    }

    /** Whether {@code entity} carries a climate-hardy line imprint matching the outdoor warmth/wetness. */
    public static boolean hardyInClimate(Entity entity, RoomClimate.Warmth warmth, RoomClimate.Wetness wetness) {
        String imprinted = entity.getPersistentData().getString(HARDY_CLIMATE_TAG);
        if ("cold".equals(imprinted) && (warmth == RoomClimate.Warmth.COLD || warmth == RoomClimate.Warmth.FREEZING)) {
            return true;
        }
        return "dry".equals(imprinted) && wetness == RoomClimate.Wetness.DRY;
    }

    /** Reads the three-generation pedigree lines for {@link BreedersLoupe}, or empty if unrecorded. */
    public static List<Component> pedigreeLines(Entity entity) {
        CompoundTag root = entity.getPersistentData();
        if (!root.contains(PEDIGREE_TAG)) return List.of();
        CompoundTag ped = root.getCompound(PEDIGREE_TAG);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("exile_genomics.pedigree.header", ped.getInt("gen")));
        lines.add(Component.translatable("exile_genomics.pedigree.parents",
                ped.getString("dam"), ped.getString("sire")));
        String g2 = joinNonEmpty(ped.getString("dam_dam"), ped.getString("dam_sire"),
                ped.getString("sire_dam"), ped.getString("sire_sire"));
        if (!g2.isEmpty()) {
            lines.add(Component.translatable("exile_genomics.pedigree.grandparents", g2));
        }
        String g3 = ped.getString("great_grandparents");
        if (!g3.isEmpty()) {
            lines.add(Component.translatable("exile_genomics.pedigree.great_grandparents", g3));
        }
        if (ped.getBoolean("wild_blood")) {
            lines.add(Component.translatable("exile_genomics.pedigree.wild_blood"));
        }
        return lines;
    }

    private static void recordPedigree(Entity mother, Genome mGenome, Entity father, Genome fGenome,
                                       Entity young, boolean wildBlood) {
        CompoundTag mPed = mother.getPersistentData().getCompound(PEDIGREE_TAG);
        CompoundTag fPed = father.getPersistentData().getCompound(PEDIGREE_TAG);
        CompoundTag ped = new CompoundTag();
        String damLabel = labelOf(mother, mGenome);
        String sireLabel = labelOf(father, fGenome);
        int gen = Math.min(3, 1 + Math.max(mPed.getInt("gen"), fPed.getInt("gen")));
        ped.putInt("gen", gen);
        ped.putString("dam", damLabel);
        ped.putString("sire", sireLabel);
        if (!mPed.getString("dam").isEmpty()) ped.putString("dam_dam", mPed.getString("dam"));
        if (!mPed.getString("sire").isEmpty()) ped.putString("dam_sire", mPed.getString("sire"));
        if (!fPed.getString("dam").isEmpty()) ped.putString("sire_dam", fPed.getString("dam"));
        if (!fPed.getString("sire").isEmpty()) ped.putString("sire_sire", fPed.getString("sire"));
        String g3 = joinNonEmpty(mPed.getString("dam_dam"), mPed.getString("dam_sire"),
                mPed.getString("sire_dam"), mPed.getString("sire_sire"),
                fPed.getString("dam_dam"), fPed.getString("dam_sire"),
                fPed.getString("sire_dam"), fPed.getString("sire_sire"));
        if (!g3.isEmpty()) ped.putString("great_grandparents", g3);
        if (wildBlood || mPed.getBoolean("wild_blood") || fPed.getBoolean("wild_blood")) {
            ped.putBoolean("wild_blood", true);
        }
        young.getPersistentData().put(PEDIGREE_TAG, ped);
    }

    private static String labelOf(Entity entity, Genome genome) {
        if (entity.hasCustomName()) return entity.getCustomName().getString();
        return genome.line().orElseGet(() -> entity.getType().getDescription().getString());
    }

    private static String joinNonEmpty(String... parts) {
        List<String> out = new ArrayList<>();
        for (String s : parts) {
            if (s != null && !s.isBlank() && !out.contains(s)) out.add(s);
        }
        return String.join(", ", out);
    }

    private static boolean isOutcross(GeneSet set, Genome a, Genome b) {
        if (a.line().isPresent() && b.line().isPresent() && !Objects.equals(a.line(), b.line())) return true;
        for (Gene g : set.genesFor(a.species())) {
            if (!set.showing(a, g).id().equals(set.showing(b, g).id())) return true;
        }
        return false;
    }

    private static String crossLineName(Genome a, Genome b) {
        if (a.line().isPresent() && b.line().isPresent()) return a.line().get() + " x " + b.line().get();
        if (a.line().isPresent()) return a.line().get() + " Cross";
        if (b.line().isPresent()) return b.line().get() + " Cross";
        return "Crossbred";
    }

    private static Genome promoteBestAllele(GeneSet set, Genome m, Genome f, Genome child) {
        for (String geneId : BENEFICIAL_GENES) {
            Gene g = set.gene(geneId).orElse(null);
            if (g == null || child.locked().filter(g.id()::equals).isPresent()) continue;
            var mShow = set.showing(m, g);
            var fShow = set.showing(f, g);
            var best = mShow.dominance() >= fShow.dominance() ? mShow : fShow;
            if (best.dominance() > set.showing(child, g).dominance()) {
                AllelePair pair = set.pair(child, g);
                return child.with(g.id(), AllelePair.of(best.id(), pair.second()));
            }
        }
        return child;
    }

    private static Genome infuseWildTrait(ServerLevel level, GeneSet set, Genome child) {
        String[] candidates = {"bountiful", "fecund", LivestockTraits.FROST_HARDY, LivestockTraits.DROUGHT_HARDY};
        String[] geneIds = {"yield", "fertility", "hardiness", "hardiness"};
        int start = level.random.nextInt(candidates.length);
        for (int i = 0; i < candidates.length; i++) {
            int idx = (start + i) % candidates.length;
            Gene g = set.gene(geneIds[idx]).orElse(null);
            if (g == null || child.locked().filter(g.id()::equals).isPresent()) continue;
            String allele = candidates[idx];
            boolean exists = g.alleles().stream().anyMatch(a -> a.id().equals(allele));
            if (exists && !set.showing(child, g).id().equals(allele)) {
                return child.with(g.id(), AllelePair.of(allele, set.pair(child, g).second()));
            }
        }
        return child;
    }

    private static Genome imprintHardiness(GeneSet set, Genome child, String allele) {
        Gene g = set.gene("hardiness").orElse(null);
        if (g == null || g.alleles().stream().noneMatch(a -> a.id().equals(allele))) return child;
        return child.with(g.id(), AllelePair.of(allele, allele));
    }
}
