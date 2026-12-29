package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import com.cybersicilian.exile_core.alchemy.DraughtVerbs;
import com.cybersicilian.exile_core.alchemy.FieldVerbs;
import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile.rules.FishingRules.Water;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.AreaExposure;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.fishing.CritterBait;
import com.cybersicilian.exile_core.fishing.FishRecords;
import com.cybersicilian.exile_core.fishing.FlyCasting;
import com.cybersicilian.exile_core.fishing.LegendSeeker;
import com.cybersicilian.exile_core.fishing.NightLines;
import com.cybersicilian.exile_core.fishing.Tackle;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.world.RunningWater;
import net.minecraft.server.level.ServerLevel;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

/**
 * The Fishing skill on the pack's fishing engine, Tide (#322; rules in {@link FishingRules}). Every catch, from any
 * rod, trains Fishing through {@link ExileXp}: fish pay by the water they come from (a species' first catch pays five
 * times), crates and other items a flat amount. Which water a fish is from is the item tag
 * {@code exile_core:fishing/<water>}; untagged fish are river fish.
 *
 * <p>When Tide is loaded, its catch gates (the pack's Tide fork, {@code com.li64.tide.compat.CatchGates}) get two
 * predicates over InterModComms: a fish from a water the angler has not opened never bites, and a hook cast into lava
 * or the void before then works like a plain hook. At cast, the hook also takes the angler's Fishing bonuses as luck
 * ({@code fishing.power}) and lure speed ({@code fishing.bite_speed}, #353), and Fly Casting's aim and target
 * ({@code fishing/FlyCasting}, #1150); Tide hands back its hookless catch roller for Night Lines ({@code fishing/NightLines},
 * #1152). A fish on the line is also a study of its Bestiary page, and its length is kept ({@code fishing/FishRecords},
 * #2709). Only JDK and Minecraft types cross, so
 * neither mod compiles against the other.
 */
public final class Fishing {
    public static final String TIDE = "tide";
    private static final Map<Water, TagKey<Item>> TAGS = new EnumMap<>(Water.class);
    /** Loot crates pulled up on the line (Tide's crates, by tag). */
    public static final TagKey<Item> CRATES = tag("crates");

    static {
        for (Water w : Water.values()) if (w != Water.RIVER) TAGS.put(w, tag(w.id()));
    }

    private Fishing() {}

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fishing/" + path));
    }

    /** Called once from Exile Core's constructor. */
    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(Fishing::onFished);
        FishRelease.init(modBus);
        FishRecords.init(modBus);
        FishingPerks.init();
        Tackle.init(modBus);
        LegendSeeker.init(modBus);
        CritterBait.init();   // netted critters are live bait (#2188)
        if (ModList.get().isLoaded(TIDE)) modBus.addListener(Fishing::sendGates);
    }

    /** The water a fish comes from: the hardest of its tags. */
    public static Water waterOf(Holder<Item> fish) {
        List<Water> tagged = new ArrayList<>(1);
        TAGS.forEach((water, tag) -> { if (fish.is(tag)) tagged.add(water); });
        return FishingRules.hardest(tagged);
    }

    /** Whether this angler's Fishing level (and perks) have opened {@code water}. */
    public static boolean mayFish(ServerPlayer player, Water water) {
        return FishingRules.mayFish(water, ExileSkills.level(player, Skill.FISHING), id -> ExileSkills.has(player, id));
    }

    /** What one item on the hook is: a crate, a fish (tagged with a water, or {@code #minecraft:fishes}), or other. */
    public static FishingRules.Catch kindOf(ItemStack stack) {
        if (stack.is(CRATES)) return FishingRules.Catch.CRATE;
        if (stack.is(ItemTags.FISHES) || waterOf(stack.getItemHolder()) != Water.RIVER) return FishingRules.Catch.FISH;
        return FishingRules.Catch.OTHER;
    }

    static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        recordCatch(player, event.getDrops());
    }

    /** Credit a hand-retrieved catch made without a fishing-hook entity. */
    public static void recordCatch(ServerPlayer player, Iterable<ItemStack> catches) {
        if (player instanceof FakePlayer) return;
        for (ItemStack stack : catches) {
            if (stack.isEmpty()) continue;
            FishingRules.Catch kind = kindOf(stack);
            if (kind == FishingRules.Catch.FISH) {
                ExileHints.fire(player, "exile_core:catch", stack);
                FishRecords.caught(player, stack);   // a study of its Bestiary page, and its length (#2709)
            }
            double xp = FishingRules.xp(kind, waterOf(stack.getItemHolder()));
            if (FishingRules.isSpecies(kind)) {
                ExileXp.awardFirst(player, Skill.FISHING, xp, "catch:" + BuiltInRegistries.ITEM.getKey(stack.getItem()));
            } else {
                ExileXp.award(player, Skill.FISHING, xp);
            }
        }
    }

    private static void sendGates(InterModEnqueueEvent event) {
        BiPredicate<Player, Item> fish = (p, item) -> !(p instanceof ServerPlayer sp) || mayFish(sp, waterOf(item.builtInRegistryHolder()));
        BiPredicate<Player, ResourceLocation> medium = (p, id) -> !(p instanceof ServerPlayer sp) || mayFish(sp, FishingRules.forMedium(id.getPath()));
        ToIntFunction<Player> luck = p -> p instanceof ServerPlayer sp ? FishingRules.luck(ExileSkills.bonus(sp, "fishing.power")
                + (AlchemyEffects.level(sp, DraughtVerbs.ANGLERS) > 0 ? DraughtVerbs.ANGLERS_POWER : 0)) : 0;
        ToIntFunction<Player> lure = p -> p instanceof ServerPlayer sp ? FishingRules.lure(ExileSkills.bonus(sp, "fishing.bite_speed"))
                + (AlchemyEffects.level(sp, DraughtVerbs.CHUM) > 0 ? DraughtVerbs.CHUM_LURE : 0) : 0;
        BiPredicate<Level, BlockPos> river = (level, pos) -> level instanceof ServerLevel server
                && server.canSeeSky(pos.above()) && RunningWater.at(server, pos) == RunningWater.Answer.RUNNING;
        InterModComms.sendTo(TIDE, "river_water", () -> river);
        InterModComms.sendTo(TIDE, "fish_gate", () -> fish);
        InterModComms.sendTo(TIDE, "medium_gate", () -> medium);
        InterModComms.sendTo(TIDE, "luck_bonus", () -> luck);
        InterModComms.sendTo(TIDE, "lure_bonus", () -> lure);
        // Alchemy's wrecker's and sounding draughts (#86, Tide FORK.md change 17): crates bite more, and what bit shows.
        ToDoubleFunction<Player> crates = FieldVerbs::crateWeight;
        Predicate<Player> sees = FieldVerbs::seesHook;
        InterModComms.sendTo(TIDE, "crate_weight", () -> crates);
        InterModComms.sendTo(TIDE, "sees_hook", () -> sees);
        Function<Player, Vec3> aim = FlyCasting::aim;
        ToDoubleBiFunction<Player, Item> target = FlyCasting::weight;
        InterModComms.sendTo(TIDE, "cast_aim", () -> aim);
        InterModComms.sendTo(TIDE, "target_weight", () -> target);
        InterModComms.sendTo(TIDE, "catch_roller", NightLines::sink);
        InterModComms.sendTo(TIDE, "line_roller", NightLines::lineSink);
        // The Deep's band on the depth meter's reading (#1299, FORK.md change 12): the sounding road.
        ToIntFunction<Player> deep = p -> p instanceof ServerPlayer sp ? AreaExposure.depthBand(sp) : 0;
        InterModComms.sendTo(TIDE, "depth_band", () -> deep);
        // The season where the line is (docs/sky.md § Seasons, FORK.md change 13); null off the globe: Tide's own.
        BiFunction<Level, BlockPos, String> season = (level, at) ->
                LocalSeasons.local(level) ? LocalSeasons.at(level, at).season().id() : null;
        InterModComms.sendTo(TIDE, "season", () -> season);
        // Live bait (#2188, FORK.md change 15): a netted critter's bait levels, and the empty net it leaves when spent.
        Function<ItemStack, int[]> bait = stack -> CritterBait.of(stack).map(CritterBait.Bait::forTide).orElse(null);
        Function<ItemStack, ItemStack> left = CritterBait::left;
        InterModComms.sendTo(TIDE, "bait", () -> bait);
        InterModComms.sendTo(TIDE, "bait_left", () -> left);
        // What a bait does of its own (FORK.md change 22): the fish it draws, crates, and whether a fish leaves it on.
        ToDoubleBiFunction<ItemStack, Item> draws = CritterBait::draw;
        ToDoubleFunction<ItemStack> crateDraw = CritterBait::crates;
        ToDoubleBiFunction<Player, ItemStack> kept = (p, stack) -> CritterBait.keep(stack);
        InterModComms.sendTo(TIDE, "bait_weight", () -> draws);
        InterModComms.sendTo(TIDE, "bait_crate_weight", () -> crateDraw);
        InterModComms.sendTo(TIDE, "bait_kept", () -> kept);
        // Worn fishing pieces (fishing/AnglerGear): the tackle belt's own save for the bait, the casting glove's cast.
        ToDoubleBiFunction<Player, ItemStack> belt = (p, stack) -> com.cybersicilian.exile_core.fishing.AnglerGear.keep(p);
        ToDoubleFunction<Player> cast = com.cybersicilian.exile_core.fishing.AnglerGear::castPower;
        InterModComms.sendTo(TIDE, "bait_kept", () -> belt);
        InterModComms.sendTo(TIDE, "cast_power", () -> cast);
        ExileCore.LOGGER.info("Exile Core: Fishing gates sent to Tide");
    }
}
