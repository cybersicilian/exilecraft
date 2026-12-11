package com.cybersicilian.exile_tinkers.trophy;

import com.cybersicilian.exile.rules.combat.FightArchetype;
import com.cybersicilian.exile.rules.combat.TrophyLadder;
import com.cybersicilian.exile.rules.combat.TrophyLadder.Trophy;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * The bosses' trophy parts as data (docs/progression/combat-classes.md § Trophy parts by boss, #2984), one file per
 * boss in {@code data/<ns>/exile_tinkers/trophies/<boss>.json}:
 *
 * <pre>{@code {"boss": "exile_frontier:tolling_ring", "part": "tconstruct:hammer_head",
 *  "material": "exile_tinkers:tolling_bell", "trait": "exile_tinkers:tolling", "archetype": "melee", "rung": 1}}</pre>
 *
 * A trophy is a Tinkers part of the boss's own trophy material: a material no table, cast or part builder makes
 * ({@code craftable: false}, no fluid), so the part only comes from the boss, and its trait is the trophy's verb (what
 * the Starforge transfer lifts, #2987). The boss's loot table drops it to the fighters it is for
 * ({@code exile_frontier:trained_fighters}); this ladder is what the Tinker-Smith's swap reads ({@link TrophySwap}).
 * A part that can't be made of its material (an absent mod) never matches a held stack, so it is never swapped.
 */
public final class TrophyParts extends SimpleJsonResourceReloadListener {
    public static final TrophyParts INSTANCE = new TrophyParts();

    /** A trophy part: a Tinkers part item in one material, and the trophy modifier its Starforge transfer lifts. */
    public record Part(ResourceLocation item, String material, @Nullable ModifierId trait) {
        /** One of this part, or empty when it can't be made. */
        public ItemStack stack() { return TinkersParts.part(item, material); }

        /** Whether {@code held} is this part: the same item in the same material. */
        public boolean is(ItemStack held) {
            ItemStack made = stack();
            return !made.isEmpty() && !held.isEmpty() && ItemStack.isSameItemSameComponents(held, made);
        }
    }

    private volatile List<Trophy<Part>> ladder = List.of();

    private TrophyParts() {
        super(new Gson(), "exile_tinkers/trophies");
    }

    /** Called once at construction: loads the ladder with the server's data, and gives the Tinker-Smith his swap. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        if (ModList.get().isLoaded("exile_commons")) TrophySwap.install();
    }

    /** Every trophy, by rung, then boss. */
    public List<Trophy<Part>> ladder() { return ladder; }

    /** The trophy {@code held} is, if it is one. */
    public Optional<Trophy<Part>> of(ItemStack held) {
        return held.isEmpty() ? Optional.empty() : TrophyLadder.find(ladder, p -> p.is(held));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Trophy<Part>> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            try {
                parse(e.getKey(), e.getValue().getAsJsonObject()).ifPresent(out::add);
            } catch (RuntimeException ex) {
                ExileTinkers.LOGGER.warn("Trophy {} skipped: {}", e.getKey(), ex.getMessage());
            }
        }
        out.sort(Comparator.<Trophy<Part>>comparingInt(Trophy::rung).thenComparing(Trophy::boss));
        ladder = List.copyOf(out);
        ExileTinkers.LOGGER.info("Trophy parts: {} of {} loaded", out.size(), files.size());
    }

    private static Optional<Trophy<Part>> parse(ResourceLocation id, JsonObject json) {
        ResourceLocation traitId = json.has("trait") ? ResourceLocation.tryParse(json.get("trait").getAsString()) : null;
        ModifierId trait = traitId == null ? null : new ModifierId(traitId);
        Part part = new Part(ResourceLocation.parse(json.get("part").getAsString()), json.get("material").getAsString(), trait);
        Optional<FightArchetype> archetype = FightArchetype.byId(json.get("archetype").getAsString());
        if (archetype.isEmpty()) {   // the part itself is checked when used: Tinkers' materials may load after this
            ExileTinkers.LOGGER.warn("Trophy {} skipped: no archetype {}", id, json.get("archetype"));
            return Optional.empty();
        }
        return Optional.of(new Trophy<>(json.get("boss").getAsString(), part, archetype.get(), json.get("rung").getAsInt()));
    }
}
