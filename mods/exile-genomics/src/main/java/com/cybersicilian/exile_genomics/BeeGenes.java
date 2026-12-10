package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile_core.compat.ByName;
import java.lang.invoke.MethodHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The Breeder's Loupe reads Complicated Bees' genes (#804), so the mod's analyzer and autolyzer are cut: no analysis
 * step, no honey cost. A bee's primary chromosome is what shows, its secondary what it carries. Read as crops are
 * ({@link GenomeText}): what shows always, the carried allele at Farming 30, whether it breeds true at 60. Gene names
 * and values are the mod's own lang. Complicated Bees is reached by name, so Genomics has no compile dependency.
 */
public final class BeeGenes {
    private static final String CB = "com.accbdd.complicated_bees.";
    private static final ResourceLocation SPECIES = ResourceLocation.fromNamespaceAndPath("complicated_bees", "species");
    private static final MethodHandle GENOME = ByName.method(CB + "bees.GeneticHelper", "getGenome", true, CB + "bees.Genome", ItemStack.class);
    private static final MethodHandle PRIMARY = ByName.method(CB + "bees.Genome", "primary", false, CB + "bees.Chromosome");
    private static final MethodHandle SECONDARY = ByName.method(CB + "bees.Genome", "secondary", false, CB + "bees.Chromosome");
    private static final MethodHandle GENES = ByName.method(CB + "bees.Chromosome", "getGenes", false, Map.class);
    private static final MethodHandle VALUE = ByName.method(CB + "bees.gene.IGene", "get", false, Object.class);
    private static final MethodHandle NAME = ByName.method(CB + "bees.gene.IGene", "getTranslationKey", false, MutableComponent.class);
    private static final MethodHandle TRACKER = ByName.method(CB + "bees.tracking.BreedingTracker", "getTracker", true,
            CB + "bees.tracking.BreedingTracker", net.minecraft.world.entity.player.Player.class);
    private static final MethodHandle DISCOVER = ByName.method(CB + "bees.tracking.BreedingTracker", "discoverIndividual", false,
            void.class, ItemStack.class);
    private static final Class<?> BEE_ITEM = beeItem();

    private BeeGenes() {}

    /** Whether {@code stack} is a Complicated Bees bee (princess, drone or queen). */
    public static boolean isBee(ItemStack stack) {
        return BEE_ITEM != null && BEE_ITEM.isInstance(stack.getItem());
    }

    /**
     * The bee box holds one species (docs/holders.md): its kind key {@code bee_species} is the species a bee shows
     * (its primary chromosome), so a species' princesses, drones and queens share a box, each line kept whole.
     */
    public static void registerKindKey() {
        com.cybersicilian.exile_core.holder.KindKeys.register("bee_species", BeeGenes::species);
    }

    /**
     * Discovers {@code bee}'s species for {@code player} in Complicated Bees' breeding tracker, as a loose bee carried
     * is ({@code BeeItem.inventoryTick}); a bee kept in a bee box is never ticked itself, so the box tells us (#2715,
     * {@link com.cybersicilian.exile_core.holder.HolderItem#CARRIED}). Does nothing for anything else.
     */
    public static void discover(ItemStack bee, net.minecraft.world.entity.player.Player player) {
        if (!isBee(bee) || TRACKER == null || DISCOVER == null) return;
        try {
            Object tracker = TRACKER.invoke(player);
            if (tracker != null) DISCOVER.invoke(tracker, bee);
        } catch (Throwable t) {
            ExileGenomics.LOGGER.debug("Could not discover a boxed bee: {}", t.toString());
        }
    }

    /** The species the bee shows, as text; empty when it is no bee or has none. */
    public static String species(ItemStack bee) {
        if (!isBee(bee) || GENOME == null || PRIMARY == null || GENES == null || VALUE == null) return "";
        try {
            Object genome = GENOME.invoke(bee);
            Object gene = genome == null ? null : genes(PRIMARY.invoke(genome)).get(SPECIES);
            Object value = gene == null ? null : VALUE.invoke(gene);
            return value == null ? "" : value.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** The bee's reading at {@code farming}: species first, then each gene; empty when it is no bee or has no genome. */
    public static Optional<List<Component>> lines(ItemStack bee, int farming) {
        if (!isBee(bee) || GENOME == null || PRIMARY == null || SECONDARY == null || GENES == null || VALUE == null || NAME == null)
            return Optional.empty();
        try {
            Object genome = GENOME.invoke(bee);
            if (genome == null) return Optional.empty();
            Map<ResourceLocation, Object> shows = genes(PRIMARY.invoke(genome)), carries = genes(SECONDARY.invoke(genome));
            if (shows.isEmpty()) return Optional.empty();
            List<Component> out = new ArrayList<>();
            boolean trueBred = true;
            List<ResourceLocation> order = new ArrayList<>(shows.keySet());
            if (order.remove(SPECIES)) order.addFirst(SPECIES);
            for (ResourceLocation id : order) {
                Object shown = shows.get(id), carried = carries.get(id);
                boolean same = carried == null || Objects.equals(VALUE.invoke(shown), VALUE.invoke(carried));
                trueBred &= same;
                MutableComponent value = Component.empty().append((MutableComponent) NAME.invoke(shown)).withStyle(ChatFormatting.WHITE);
                MutableComponent line = label(id, value);
                if (farming >= GenomeText.CARRIED_LEVEL && !same)
                    line.append(Component.translatable("exile_genomics.carries", (MutableComponent) NAME.invoke(carried)).withStyle(ChatFormatting.DARK_GRAY));
                out.add(line.withStyle(ChatFormatting.GRAY));
            }
            if (farming >= GenomeText.TRUE_BRED_LEVEL) {
                out.add(trueBred ? Component.translatable("exile_genomics.true_bred_bee").withStyle(ChatFormatting.GREEN)
                        : Component.translatable("exile_genomics.not_true_bred_bee").withStyle(ChatFormatting.DARK_GRAY));
            }
            return Optional.of(out);
        } catch (Throwable t) {
            ExileGenomics.LOGGER.debug("Could not read a bee's genes: {}", t.toString());
            return Optional.empty();
        }
    }

    /** {@code Label: value}, in the mod's own words ({@code gene.<ns>.<gene>_label}); lifespan's label holds its value. */
    private static MutableComponent label(ResourceLocation id, MutableComponent value) {
        String key = "gene." + id.getNamespace() + "." + id.getPath() + "_label";
        if (id.getPath().equals("lifespan")) return Component.translatable(key, value);
        return Component.translatable(key).append(": ").append(value);
    }

    @SuppressWarnings("unchecked")
    private static Map<ResourceLocation, Object> genes(Object chromosome) throws Throwable {
        Object m = chromosome == null ? null : GENES.invoke(chromosome);
        return m == null ? Map.of() : new TreeMap<>((Map<ResourceLocation, Object>) m);
    }

    private static Class<?> beeItem() {
        try {
            return Class.forName(CB + "item.BeeItem", false, BeeGenes.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }
}
