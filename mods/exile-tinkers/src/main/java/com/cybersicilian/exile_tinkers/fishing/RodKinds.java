package com.cybersicilian.exile_tinkers.fishing;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * The rod kinds (docs/progression/families/fishing.md § Rods; Ian, 2026-12-18: "different kinds of fishing rods
 * (tinkers?) and bait like in Terraria"). Every kind is a Tinkers tool built from Tinkers' own parts
 * ({@code registry/TinkersItems}, {@code tools/gen_rods.py}) that casts Tide's hook ({@code #tide:casts_tide_hook}),
 * so all of them take Tide's hooks, lines, bobbers and bait. A kind is told from the others by one born trait:
 * <ul>
 *   <li>the cane pole is {@link #THRIFTY}: a fish leaves the bait on the hook half the time, and it casts short;</li>
 *   <li>the jig rod is {@link #JIGGING}: the bite comes {@value #JIG_LURE} lure levels sooner;</li>
 *   <li>the surf rod is {@link #LONG_CAST}: it casts {@value #SURF_CAST} times as fast, so about that much farther;</li>
 *   <li>the tandem rod is {@link #TANDEM}: a fish on the line brings a second roll of the same water, which uses the
 *       rod's bait again and wears the rod once more.</li>
 * </ul>
 * Tinkers' own fishing rod stays the plain one. All five are born {@code angling} ({@link AnglingModifier}): the limb's
 * material sets Fishing power, the Terraria ladder of better rods.
 *
 * <p>The traits act through the Tide fork's catch gates (FORK.md, changes 4, 10 and 22), sent over InterModComms, so
 * only JDK and Minecraft types cross and this mod names no Tide class. Without Tide the rods fish as Tinkers' rod does
 * and the traits do nothing.
 */
public final class RodKinds {
    public static final String TIDE = "tide";
    public static final ModifierId ANGLING = new ModifierId(ExileTinkers.id("angling"));
    public static final ModifierId THRIFTY = new ModifierId(ExileTinkers.id("thrifty"));
    public static final ModifierId JIGGING = new ModifierId(ExileTinkers.id("jigging"));
    public static final ModifierId LONG_CAST = new ModifierId(ExileTinkers.id("long_cast"));
    public static final ModifierId TANDEM = new ModifierId(ExileTinkers.id("tandem"));
    /** The new kinds' item ids, in the order the station and the docs list them. */
    public static final List<String> KINDS = List.of("cane_pole", "jig_rod", "surf_rod", "tandem_rod");

    /** The chance a fish leaves the bait on a cane pole's hook. */
    public static final double THRIFT = 0.5;
    /** Lure-speed levels a jig rod adds at cast (plain bait is 2). */
    public static final int JIG_LURE = 2;
    /** Cast speed against a plain rod's: the cane pole has no reel, the surf rod is twice the length. */
    public static final double CANE_CAST = 0.6, SURF_CAST = 1.6;

    private static Function<LootParams, List<ItemStack>> roller = p -> List.of();
    /** Set while the tandem rod's second catch is posted, so it does not bring a third. */
    private static boolean second;

    private RodKinds() {}

    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(RodKinds::onFished);
        if (ModList.get().isLoaded(TIDE)) modBus.addListener(RodKinds::sendGates);
    }

    /** Swaps the roller a tandem rod asks for its second catch, and returns the one it had (GameTests). */
    static Function<LootParams, List<ItemStack>> roller(Function<LootParams, List<ItemStack>> next) {
        Function<LootParams, List<ItemStack>> was = roller;
        roller = next;
        return was;
    }

    static boolean has(ItemStack stack, ModifierId trait) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, trait) > 0;
    }

    /** Lure-speed levels this rod adds at cast. */
    public static int lure(ItemStack rod) {
        return has(rod, JIGGING) ? JIG_LURE : 0;
    }

    /** The factor on this rod's cast speed. */
    public static double castPower(ItemStack rod) {
        return has(rod, LONG_CAST) ? SURF_CAST : has(rod, THRIFTY) ? CANE_CAST : 1.0;
    }

    /** The chance a fish leaves the bait on this rod's hook. */
    public static double keep(ItemStack rod) {
        return has(rod, THRIFTY) ? THRIFT : 0.0;
    }

    /** The rod in the hand that fishes: the main hand's when it is a rod kind, else the off hand's. */
    static ItemStack fishing(Player player) {
        ItemStack main = player.getMainHandItem();
        return has(main, ANGLING) ? main : player.getOffhandItem();
    }

    private static void sendGates(InterModEnqueueEvent event) {
        ToIntFunction<Player> lure = p -> lure(fishing(p));
        ToDoubleFunction<Player> cast = p -> castPower(fishing(p));
        ToDoubleBiFunction<Player, ItemStack> kept = (p, bait) -> p == null ? 0.0 : keep(fishing(p));
        Consumer<Function<LootParams, List<ItemStack>>> sink = r -> roller = r;
        InterModComms.sendTo(TIDE, "lure_bonus", () -> lure);
        InterModComms.sendTo(TIDE, "cast_power", () -> cast);
        InterModComms.sendTo(TIDE, "bait_kept", () -> kept);
        InterModComms.sendTo(TIDE, "catch_roller", () -> sink);
        ExileTinkers.LOGGER.info("Exile Tinkers: rod kinds sent to Tide");
    }

    /**
     * The tandem rod's second hook: when a fish comes in on one, Tide rolls the same water once more for the angler
     * (its hookless roll, so their gates, the bait's draws and the spot's tables hold). The roll needs bait still on
     * the rod and uses it; the rod wears by one more. The second catch is posted as a catch of its own, so it trains
     * Fishing and is recorded like the first.
     */
    static void onFished(ItemFishedEvent event) {
        if (second || !(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        InteractionHand hand = has(player.getMainHandItem(), TANDEM) ? InteractionHand.MAIN_HAND
                : has(player.getOffhandItem(), TANDEM) ? InteractionHand.OFF_HAND : null;
        if (hand == null || event.getDrops().stream().noneMatch(s -> s.is(ItemTags.FISHES))) return;
        ItemStack rod = player.getItemInHand(hand);
        Vec3 at = event.getHookEntity() != null ? event.getHookEntity().position() : player.position();
        List<ItemStack> more = roller.apply(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, at)
                .withParameter(LootContextParams.TOOL, rod)
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.FISHING));
        if (more.isEmpty()) return;
        rod.hurtAndBreak(1, level, player, item -> {});
        second = true;
        try {
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.copyOf(more), 0, event.getHookEntity()));
        } finally {
            second = false;
        }
        for (ItemStack stack : more) if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
