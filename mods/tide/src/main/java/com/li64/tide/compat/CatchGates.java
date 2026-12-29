package com.li64.tide.compat;

import com.li64.tide.Tide;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

/**
 * Exilecraft fork (FORK.md, change 1): lets another mod veto, per player, which fish can bite and which fishing
 * mediums a hook works in. Tide itself knows nothing about who may catch what; a skill mod (the pack's Exile Core)
 * supplies the rule. With no gate registered every fish and medium is allowed, as upstream.
 *
 * <p>Loader-neutral. On NeoForge, mods send gates to {@code tide} over InterModComms during enqueue:
 * <ul>
 *   <li>{@code "fish_gate"}: a {@code BiPredicate<Player, Item>}, whether this player may hook this fish. A vetoed
 *   fish drops out of the bite pool before the weighted pick, so another fish (or loot) bites instead.</li>
 *   <li>{@code "medium_gate"}: a {@code BiPredicate<Player, ResourceLocation>}, whether this player's hook works in a
 *   medium ({@code tide:lava}, {@code tide:void}). Asked once per cast, never per tick.</li>
 *   <li>{@code "luck_bonus"} and {@code "lure_bonus"} (FORK.md, change 4): a {@code ToIntFunction<Player>}, levels of
 *   luck or lure speed the player's hook gets on top of the rod's, asked once at cast.</li>
 *   <li>{@code "cast_aim"} (FORK.md, change 9): a {@code Function<Player, Vec3>}, the point this player's cast lands
 *   on, or null for Tide's own cast; asked once at cast.</li>
 *   <li>{@code "target_weight"} (FORK.md, change 9): a {@code ToDoubleBiFunction<Player, Item>}, a factor on a fish's
 *   bite weight for this player's hook (1 leaves it as Tide has it).</li>
 *   <li>{@code "catch_roller"} (FORK.md, change 10): a {@code Consumer<Function<LootParams, List<ItemStack>>>}, handed
 *   {@link UnattendedCatch#roll} at once, for a line fished with no hook (a rod left in a holder).</li>
 *   <li>{@code "depth_band"} (FORK.md, change 12): a {@code ToIntFunction<Player>}, the band of a depth hazard where the
 *   player stands (the pack's Deep), 0 for none; the depth meter shows the highest beside its depth.</li>
 *   <li>{@code "season"} (FORK.md, change 13): a {@code BiFunction<Level, BlockPos, String>}, the season at a place
 *   ({@code spring}, {@code summer}, {@code autumn} or {@code winter}), or null for the seasons mod's own.</li>
 *   <li>{@code "bait"} (FORK.md, change 15): a {@code Function<ItemStack, int[]>}, bait Tide's own data doesn't know (a
 *   netted critter): {speed, luck, 1 when it works in lava}, or null when the stack is no bait.</li>
 *   <li>{@code "bait_left"} (FORK.md, change 15): a {@code Function<ItemStack, ItemStack>}, what one spent bait leaves
 *   in the angler's hands (a netted critter's empty net), or empty.</li>
 *   <li>{@code "crate_weight"} (FORK.md, change 17): a {@code ToDoubleFunction<Player>}, a factor on every crate's bite
 *   weight for this angler's hook (Exile Core's wrecker's draught).</li>
 *   <li>{@code "sees_hook"} (FORK.md, change 17): a {@code Predicate<Player>}, whether this angler learns what bit, as
 *   the echo rod shows it (Exile Core's sounding draught).</li>
 *   <li>{@code "bait_weight"} (FORK.md, change 22): a {@code ToDoubleBiFunction<ItemStack, Item>}, a factor on a fish's
 *   bite weight for one bait on the rod (a bait that draws certain fish); 1 leaves it as Tide has it.</li>
 *   <li>{@code "bait_crate_weight"} (FORK.md, change 22): a {@code ToDoubleFunction<ItemStack>}, a factor on every
 *   crate's bite weight for one bait on the rod.</li>
 *   <li>{@code "bait_kept"} (FORK.md, change 22): a {@code ToDoubleBiFunction<Player, ItemStack>}, the chance from 0
 *   to 1 that a fish leaves this bait on this angler's hook (the angler is null for a line nobody holds). Several
 *   senders' chances combine as independent saves.</li>
 *   <li>{@code "cast_power"} (FORK.md, change 22): a {@code ToDoubleFunction<Player>}, a factor on the speed of this
 *   player's cast with another mod's rod (a rod kind that casts far or short); 1 is Tide's own cast.</li>
 * </ul>
 * Only JDK and Minecraft types cross the boundary, so neither mod compiles against the other.
 */
public final class CatchGates {
    public static final String FISH_GATE = "fish_gate";
    public static final String MEDIUM_GATE = "medium_gate";
    public static final String LUCK_BONUS = "luck_bonus";
    public static final String LURE_BONUS = "lure_bonus";
    public static final String CAST_AIM = "cast_aim";
    public static final String TARGET_WEIGHT = "target_weight";
    public static final String CATCH_ROLLER = "catch_roller";
    public static final String LINE_ROLLER = "line_roller";
    public static final String DEPTH_BAND = "depth_band";
    public static final String SEASON = "season";
    public static final String BAIT = "bait";
    public static final String BAIT_LEFT = "bait_left";
    public static final String CRATE_WEIGHT = "crate_weight";
    public static final String SEES_HOOK = "sees_hook";
    public static final String RIVER_WATER = "river_water";
    public static final String BAIT_WEIGHT = "bait_weight";
    public static final String BAIT_CRATE_WEIGHT = "bait_crate_weight";
    public static final String BAIT_KEPT = "bait_kept";
    public static final String CAST_POWER = "cast_power";
    /** Tide's hook in flight: it falls this much a tick and keeps {@link #DRAG} of its speed ({@code TideFishingHook.tick}). */
    private static final double GRAVITY = 0.03, DRAG = 0.92;

    private static final List<BiPredicate<Player, Item>> FISH = new CopyOnWriteArrayList<>();
    private static final List<BiPredicate<Player, ResourceLocation>> MEDIUM = new CopyOnWriteArrayList<>();
    private static final List<ToIntFunction<Player>> LUCK = new CopyOnWriteArrayList<>();
    private static final List<ToIntFunction<Player>> LURE = new CopyOnWriteArrayList<>();
    private static final List<ToIntFunction<Player>> DEPTH = new CopyOnWriteArrayList<>();
    private static final List<BiFunction<Level, BlockPos, String>> SEASONS = new CopyOnWriteArrayList<>();
    private static final List<Function<Player, Vec3>> AIM = new CopyOnWriteArrayList<>();
    private static final List<ToDoubleBiFunction<Player, Item>> TARGET = new CopyOnWriteArrayList<>();
    private static final List<Function<ItemStack, int[]>> BAITS = new CopyOnWriteArrayList<>();
    private static final List<Function<ItemStack, ItemStack>> BAIT_LEFTS = new CopyOnWriteArrayList<>();
    private static final List<ToDoubleFunction<Player>> CRATES = new CopyOnWriteArrayList<>();
    private static final List<BiPredicate<Level, BlockPos>> RIVERS = new CopyOnWriteArrayList<>();
    private static final List<Predicate<Player>> SEES = new CopyOnWriteArrayList<>();
    private static final List<ToDoubleBiFunction<ItemStack, Item>> BAIT_WEIGHTS = new CopyOnWriteArrayList<>();
    private static final List<ToDoubleFunction<ItemStack>> BAIT_CRATES = new CopyOnWriteArrayList<>();
    private static final List<ToDoubleBiFunction<Player, ItemStack>> BAIT_KEEPS = new CopyOnWriteArrayList<>();
    private static final List<ToDoubleFunction<Player>> CAST_POWERS = new CopyOnWriteArrayList<>();
    /** The angler of a catch picked with no hook ({@link UnattendedCatch}), so their gates still apply. */
    private static final ThreadLocal<Player> ANGLER = new ThreadLocal<>();

    private CatchGates() {}

    /** Takes one gate message; unknown methods and wrongly typed values are logged and ignored. */
    @SuppressWarnings("unchecked")
    public static void register(String method, Object gate) {
        if ((method.equals(LUCK_BONUS) || method.equals(LURE_BONUS)) && gate instanceof ToIntFunction<?> bonus) {
            (method.equals(LUCK_BONUS) ? LUCK : LURE).add((ToIntFunction<Player>) bonus);
            return;
        }
        if (method.equals(DEPTH_BAND) && gate instanceof ToIntFunction<?> band) {
            DEPTH.add((ToIntFunction<Player>) band);
            return;
        }
        if (method.equals(SEASON) && gate instanceof BiFunction<?, ?, ?> season) {
            SEASONS.add((BiFunction<Level, BlockPos, String>) season);
            return;
        }
        if (method.equals(BAIT) && gate instanceof Function<?, ?> bait) {
            BAITS.add((Function<ItemStack, int[]>) bait);
            return;
        }
        if (method.equals(BAIT_LEFT) && gate instanceof Function<?, ?> left) {
            BAIT_LEFTS.add((Function<ItemStack, ItemStack>) left);
            return;
        }
        if (method.equals(BAIT_WEIGHT) && gate instanceof ToDoubleBiFunction<?, ?> draw) {
            BAIT_WEIGHTS.add((ToDoubleBiFunction<ItemStack, Item>) draw);
            return;
        }
        if (method.equals(BAIT_CRATE_WEIGHT) && gate instanceof ToDoubleFunction<?> draw) {
            BAIT_CRATES.add((ToDoubleFunction<ItemStack>) draw);
            return;
        }
        if (method.equals(BAIT_KEPT) && gate instanceof ToDoubleBiFunction<?, ?> kept) {
            BAIT_KEEPS.add((ToDoubleBiFunction<Player, ItemStack>) kept);
            return;
        }
        if (method.equals(CAST_POWER) && gate instanceof ToDoubleFunction<?> power) {
            CAST_POWERS.add((ToDoubleFunction<Player>) power);
            return;
        }
        if (method.equals(CRATE_WEIGHT) && gate instanceof ToDoubleFunction<?> crate) {
            CRATES.add((ToDoubleFunction<Player>) crate);
            return;
        }
        if (method.equals(SEES_HOOK) && gate instanceof Predicate<?> sees) {
            SEES.add((Predicate<Player>) sees);
            return;
        }
        if (method.equals(CAST_AIM) && gate instanceof Function<?, ?> aim) {
            AIM.add((Function<Player, Vec3>) aim);
            return;
        }
        if (method.equals(TARGET_WEIGHT) && gate instanceof ToDoubleBiFunction<?, ?> target) {
            TARGET.add((ToDoubleBiFunction<Player, Item>) target);
            return;
        }
        if (method.equals(LINE_ROLLER) && gate instanceof Consumer<?> sink) {
            BiFunction<LootParams, Consumer<ItemStack>, List<ItemStack>> line = UnattendedCatch::roll;
            ((Consumer<BiFunction<LootParams, Consumer<ItemStack>, List<ItemStack>>>) sink).accept(line);
            return;
        }
        if (method.equals(CATCH_ROLLER) && gate instanceof Consumer<?> sink) {
            Function<LootParams, List<ItemStack>> roller = UnattendedCatch::roll;
            ((Consumer<Function<LootParams, List<ItemStack>>>) sink).accept(roller);
            return;
        }
        if (!(gate instanceof BiPredicate<?, ?> predicate)) {
            Tide.LOG.warn("Ignoring catch gate '{}': not a BiPredicate ({})", method, gate);
            return;
        }
        switch (method) {
            case FISH_GATE -> FISH.add((BiPredicate<Player, Item>) predicate);
            case MEDIUM_GATE -> MEDIUM.add((BiPredicate<Player, ResourceLocation>) predicate);
            case RIVER_WATER -> RIVERS.add((BiPredicate<Level, BlockPos>) predicate);
            default -> Tide.LOG.warn("Ignoring unknown catch gate '{}'", method);
        }
    }

    /** Whether an external water planner identifies this position as river water. */
    public static boolean riverWater(Level level, BlockPos pos) {
        return RIVERS.stream().anyMatch(river -> river.test(level, pos));
    }

    /** Whether {@code player} may hook {@code fish}; true with no player (tests, commands) or no gates. */
    public static boolean allowsFish(@Nullable Player player, Item fish) {
        if (player == null) return true;
        for (BiPredicate<Player, Item> gate : FISH) if (!gate.test(player, fish)) return false;
        return true;
    }

    /** Extra luck levels for {@code player}'s hook at cast (FORK.md, change 4); 0 with no bonus registered. */
    public static int luckBonus(Player player) {
        return sum(LUCK, player);
    }

    /** Extra lure-speed levels for {@code player}'s hook at cast (FORK.md, change 4); 0 with no bonus registered. */
    public static int lureBonus(Player player) {
        return sum(LURE, player);
    }

    /** The highest depth-hazard band where {@code player} stands (FORK.md, change 12); 0 with none registered. */
    public static int depthBand(Player player) {
        int band = 0;
        for (ToIntFunction<Player> b : DEPTH) band = Math.max(band, b.applyAsInt(player));
        return band;
    }

    /** The season at a place (FORK.md, change 13), or null to ask the seasons mod. */
    public static @Nullable String season(Level level, BlockPos pos) {
        for (BiFunction<Level, BlockPos, String> s : SEASONS) {
            String season = s.apply(level, pos);
            if (season != null) return season;
        }
        return null;
    }

    /** Runs {@code pick} with {@code angler} as the angler of a hookless catch (FORK.md, change 10). */
    static <T> T asAngler(@Nullable Player angler, Supplier<T> pick) {
        ANGLER.set(angler);
        try {
            return pick.get();
        } finally {
            ANGLER.remove();
        }
    }

    /** The angler whose catch is being picked with no hook, or null. */
    public static @Nullable Player hooklessAngler() {
        return ANGLER.get();
    }

    /** Bait another mod knows (FORK.md, change 15): {speed, luck, lavaproof 0 or 1}, or null. */
    @Nullable
    public static int[] bait(ItemStack stack) {
        for (Function<ItemStack, int[]> b : BAITS) {
            int[] found = b.apply(stack);
            if (found != null && found.length >= 3) return found;
        }
        return null;
    }

    /** What one spent {@code bait} leaves the angler (FORK.md, change 15); empty with none registered. */
    public static ItemStack baitLeft(ItemStack bait) {
        for (Function<ItemStack, ItemStack> l : BAIT_LEFTS) {
            ItemStack left = l.apply(bait);
            if (left != null && !left.isEmpty()) return left;
        }
        return ItemStack.EMPTY;
    }

    /** Where {@code player}'s cast should land (FORK.md, change 9); null for Tide's own cast. */
    public static @Nullable Vec3 castAim(Player player) {
        for (Function<Player, Vec3> aim : AIM) {
            Vec3 at = aim.apply(player);
            if (at != null) return at;
        }
        return null;
    }

    /**
     * The starting speed that lands a hook cast from {@code from} on {@code to}, by the hook's own flight: horizontally
     * it covers {@code v * s} in {@code n} ticks ({@code s} the sum of {@code DRAG^k}), and it falls
     * {@code GRAVITY * ((n - s) / (1 - DRAG) + s)}. Longer casts fly longer, up to two seconds.
     */
    public static Vec3 aimedVelocity(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        int n = Math.max(8, Math.min(40, (int) Math.round(8 + d.horizontalDistance() * 0.75)));
        double s = (1 - Math.pow(DRAG, n)) / (1 - DRAG);
        double fall = GRAVITY * ((n - s) / (1 - DRAG) + s);
        return new Vec3(d.x / s, (d.y + fall) / s, d.z / s);
    }

    /** The factor on {@code fish}'s bite weight for {@code player}'s hook (FORK.md, change 9); 1 with no player. */
    public static double targetWeight(@Nullable Player player, Item fish) {
        if (player == null) return 1;
        double w = 1;
        for (ToDoubleBiFunction<Player, Item> target : TARGET) w *= target.applyAsDouble(player, fish);
        return w;
    }

    /** The factor on every crate's bite weight for {@code player}'s hook (FORK.md, change 17); 1 with no player. */
    public static double crateWeight(@Nullable Player player) {
        if (player == null) return 1;
        double w = 1;
        for (ToDoubleFunction<Player> crate : CRATES) w *= crate.applyAsDouble(player);
        return w;
    }

    /** Whether {@code player} learns what bit their hook, as the echo rod shows it (FORK.md, change 17). */
    public static boolean seesHook(@Nullable Player player) {
        if (player == null) return false;
        for (Predicate<Player> sees : SEES) if (sees.test(player)) return true;
        return false;
    }

    /**
     * The factor the baits on {@code rod} put on {@code fish}'s bite weight (FORK.md, change 22): each bait's own
     * factors multiplied together; 1 with no rod, no bait or no sender.
     */
    public static double baitWeight(@Nullable ItemStack rod, Item fish) {
        if (rod == null || BAIT_WEIGHTS.isEmpty()) return 1;
        double w = 1;
        for (ItemStack bait : com.li64.tide.util.BaitUtils.getBaitItems(rod))
            for (ToDoubleBiFunction<ItemStack, Item> draw : BAIT_WEIGHTS) w *= draw.applyAsDouble(bait, fish);
        return w;
    }

    /** The factor the baits on {@code rod} put on every crate's bite weight (FORK.md, change 22). */
    public static double baitCrateWeight(@Nullable ItemStack rod) {
        if (rod == null || BAIT_CRATES.isEmpty()) return 1;
        double w = 1;
        for (ItemStack bait : com.li64.tide.util.BaitUtils.getBaitItems(rod))
            for (ToDoubleFunction<ItemStack> draw : BAIT_CRATES) w *= draw.applyAsDouble(bait);
        return w;
    }

    /**
     * The chance that a fish leaves {@code bait} on {@code angler}'s hook (FORK.md, change 22): each sender's chance is
     * its own save, so two halves keep it three times in four. 0 with no sender.
     */
    public static double baitKept(@Nullable Player angler, ItemStack bait) {
        double eaten = 1;
        for (ToDoubleBiFunction<Player, ItemStack> kept : BAIT_KEEPS)
            eaten *= 1 - Math.max(0, Math.min(1, kept.applyAsDouble(angler, bait)));
        return 1 - eaten;
    }

    /** The factor on the speed of {@code player}'s cast with a foreign rod (FORK.md, change 22); 1 with no sender. */
    public static float castPower(Player player) {
        double power = 1;
        for (ToDoubleFunction<Player> p : CAST_POWERS) power *= p.applyAsDouble(player);
        return (float) Math.max(0.25, Math.min(2.5, power));
    }

    private static int sum(List<ToIntFunction<Player>> bonuses, Player player) {
        int total = 0;
        for (ToIntFunction<Player> bonus : bonuses) total += bonus.applyAsInt(player);
        return total;
    }

    /** Whether {@code player}'s hook works in {@code medium}; true with no player or no gates. */
    public static boolean allowsMedium(@Nullable Player player, ResourceLocation medium) {
        if (player == null) return true;
        for (BiPredicate<Player, ResourceLocation> gate : MEDIUM) if (!gate.test(player, medium)) return false;
        return true;
    }
}
