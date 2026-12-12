package com.cybersicilian.exile_core.variant;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The variant rules as data (#2182, #3373): each file under {@code data/<ns>/exile/mob_variants/} holds {@code "rules"}, each
 * {@code {"variant", "traits": [ids or {"id", "act"}], "rolls"?, "blocks"?, "biomes"?, "flag"?, "night"?,
 * "after"?: {"flag", "rolls"}, "band_up"?, "glow"?, "split_into"?, "sours_to"?, "drop"?, "apothic"?}}. A rule holds
 * at a spawn when the ground under it is one of its {@code blocks} or the spot is in one of its {@code biomes} (an id or
 * {@code #tag}; neither: anywhere), its world {@code flag} is set and, with {@code night}, it is night. The first rule
 * that holds gives the mob its variant; {@code after} rolls more traits once a later flag is set (the hardened Dissonance
 * after the Seal). Each trait also honours its opening act from data or {@link Variants.Trait#minAct()}.
 *
 * <p>An {@code apothic} rule never holds by place: it is the row Apotheosis's elites and invaders take their verbs
 * from ({@link ApothicVerbs}), so an affixed mob fights differently, not only harder.
 *
 * <p>World flags live in other mods (Frontier's boss flags, Commons' kills): one installs {@link #flags}; without it no
 * flagged rule holds. Reading the ground and the biome at the spawn, a rule follows the Dissonance and the Starwake as
 * they spread with no code of its own.
 */
public final class VariantRules extends SimpleJsonResourceReloadListener {
    public static final VariantRules INSTANCE = new VariantRules();

    private static volatile BiPredicate<MinecraftServer, String> flags = (s, f) -> false;

    /** One rule. Strings are ids or {@code #tags}; empty for none. */
    public record Rule(String variant, List<Variants.Trait> traits, int rolls, String blocks, String biomes, String flag,
                       boolean night, String afterFlag, int afterRolls, int bandUp, boolean glow, String splitInto,
                       String soursTo, String drop, boolean apothic, Map<Variants.Trait, Integer> traitActs) {
        public Rule(String variant, List<Variants.Trait> traits, int rolls, String blocks, String biomes, String flag,
                    boolean night, String afterFlag, int afterRolls, int bandUp, boolean glow, String splitInto,
                    String soursTo, String drop, boolean apothic) {
            this(variant, traits, rolls, blocks, biomes, flag, night, afterFlag, afterRolls, bandUp, glow, splitInto,
                    soursTo, drop, apothic, Map.of());
        }

        boolean holds(ServerLevel level, BlockPos pos) {
            if (apothic) return false;
            if (!flag.isEmpty() && !flags.test(level.getServer(), flag)) return false;
            if (night && !LocalSky.isNightAt(level, pos)) return false;
            if (blocks.isEmpty() && biomes.isEmpty()) return true;
            return (!blocks.isEmpty() && ground(level.getBlockState(pos.below()), blocks))
                    || (!biomes.isEmpty() && biome(level.getBiome(pos), biomes));
        }

        /** Traits of this rule open at {@code act}. */
        public List<Variants.Trait> traitsForAct(int act) {
            return Variants.forAct(traits, traitActs, act);
        }

        /** How many traits it rolls in this world now. */
        int rollsIn(MinecraftServer server) {
            return !afterFlag.isEmpty() && flags.test(server, afterFlag) ? Math.max(rolls, afterRolls) : rolls;
        }
    }

    private volatile List<Rule> rules = List.of();

    private VariantRules() {
        super(new Gson(), "exile/mob_variants");
    }

    /** Installs the world-flag reader (Frontier: its boss flags and Commons' kills). */
    public static void installFlags(BiPredicate<MinecraftServer, String> reader) {
        flags = reader;
    }

    /** The first rule that holds at {@code pos}, if any. */
    public Optional<Rule> at(ServerLevel level, BlockPos pos) {
        for (Rule r : rules) if (r.holds(level, pos)) return Optional.of(r);
        return Optional.empty();
    }

    /** The row Apotheosis's elites and invaders roll their verbs from ({@link ApothicVerbs}), if the data has one. */
    public Optional<Rule> apothic() {
        return rules.stream().filter(Rule::apothic).findFirst();
    }

    /** A rule by its variant, for commands and GameTests. */
    public Optional<Rule> named(String variant) {
        return rules.stream().filter(r -> r.variant().equals(variant)).findFirst();
    }

    private static boolean ground(BlockState state, String key) {
        if (key.startsWith("#")) return state.is(TagKey.create(Registries.BLOCK, ResourceLocation.parse(key.substring(1))));
        Block b = state.getBlock();
        return b.builtInRegistryHolder().is(ResourceLocation.parse(key));
    }

    private static boolean biome(Holder<Biome> here, String key) {
        if (key.startsWith("#")) return here.is(TagKey.create(Registries.BIOME, ResourceLocation.parse(key.substring(1))));
        return here.is(ResourceLocation.parse(key));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Rule> read = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                for (JsonElement el : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "rules")) read.add(parse(el.getAsJsonObject()));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad mob variants file {}: {}", file, ex.getMessage());
            }
        });
        rules = List.copyOf(read);
    }

    static Rule parse(JsonObject o) {
        List<Variants.Trait> traits = new ArrayList<>();
        Map<Variants.Trait, Integer> traitActs = new EnumMap<>(Variants.Trait.class);
        for (JsonElement t : GsonHelper.getAsJsonArray(o, "traits")) {
            if (t.isJsonObject()) {
                JsonObject obj = t.getAsJsonObject();
                String id = GsonHelper.getAsString(obj, "id");
                Variants.Trait trait = Variants.Trait.byId(id).orElseThrow(() -> new IllegalArgumentException("no trait " + id));
                traits.add(trait);
                if (obj.has("act")) traitActs.put(trait, GsonHelper.getAsInt(obj, "act"));
            } else {
                String id = t.getAsString();
                traits.add(Variants.Trait.byId(id).orElseThrow(() -> new IllegalArgumentException("no trait " + id)));
            }
        }
        JsonObject after = GsonHelper.getAsJsonObject(o, "after", new JsonObject());
        return new Rule(GsonHelper.getAsString(o, "variant"), List.copyOf(traits), GsonHelper.getAsInt(o, "rolls", 1),
                GsonHelper.getAsString(o, "blocks", ""), GsonHelper.getAsString(o, "biomes", ""),
                GsonHelper.getAsString(o, "flag", ""), GsonHelper.getAsBoolean(o, "night", false),
                GsonHelper.getAsString(after, "flag", ""), GsonHelper.getAsInt(after, "rolls", 0),
                GsonHelper.getAsInt(o, "band_up", 0), GsonHelper.getAsBoolean(o, "glow", false),
                GsonHelper.getAsString(o, "split_into", ""), GsonHelper.getAsString(o, "sours_to", ""),
                GsonHelper.getAsString(o, "drop", ""), GsonHelper.getAsBoolean(o, "apothic", false),
                Map.copyOf(traitActs));
    }
}
