package com.cybersicilian.exile_commons.law.contraband;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.ContrabandRules;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.fence.FenceSale;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The smuggler's trade on top of the search ({@link Contraband}; #2720, docs/crime/contraband.md):
 * <ul>
 *   <li>A town's fence buys the goods its town bans, at {@link ContrabandRules#FENCE_PAYS} of their honest price; each
 *       sale trains Smuggling.</li>
 *   <li><b>Night Market</b> (Smuggling 70): each week the fence wants one banned good ({@link #wanted}); after dark it
 *       pays {@link ContrabandRules#WANTED_PAYS} for it to a Night Market smuggler.</li>
 *   <li><b>Smuggler's Road</b> (Smuggling 99): passing a town's toll posts with its banned goods unfound counts a run
 *       there; after {@link ContrabandRules#ROAD_RUNS} the town's guards and posts never search you ({@link #roadOwned}).</li>
 * </ul>
 */
public final class Smuggling {
    /** Per player: runs past each town's posts with its banned goods, by town id. */
    static final String RUNS = "exile_smuggler_roads";

    private Smuggling() {}

    /** Whether {@code town} bans this good. */
    public static boolean bannedIn(ServerLevel level, UUID town, ItemStack stack) {
        return !stack.isEmpty() && Contraband.banned(Law.charter(level, town), stack);
    }

    /** Whether the player carries anything {@code town} bans. */
    public static boolean carries(ServerPlayer p, UUID town) {
        Charter charter = Law.charter(p.serverLevel(), town);
        return p.getInventory().hasAnyMatching(s -> Contraband.banned(charter, s));
    }

    /**
     * What {@code town}'s fence pays this player for a stack it bans; 0 for anything it doesn't ban. The week's wanted
     * good pays more after dark to a Night Market smuggler.
     */
    public static long fencePrice(ServerPlayer p, SettlementData.Town town, ItemStack stack) {
        ServerLevel level = p.serverLevel();
        if (!bannedIn(level, town.settlement.id, stack)) return 0;
        boolean wanted = LocalSky.isNightAt(level, p.blockPosition()) && Contraband.level(p) >= ContrabandRules.NIGHT_MARKET
                && stack.is(wanted(level, town).getItem());
        return ContrabandRules.fencePays(FenceSale.honest(p, stack), wanted);
    }

    /** A sale of banned goods to a fence trains Smuggling, by its worth. */
    public static void sold(ServerPlayer p, long copper) {
        NicheActs.credit(p, Contraband.SMUGGLE, null, ContrabandRules.trainLevel(copper));
    }

    /** The banned good {@code town}'s fence wants this week, or empty when it bans nothing. */
    public static ItemStack wanted(ServerLevel level, SettlementData.Town town) {
        List<Item> goods = banned(Law.charter(level, town.settlement.id));
        UUID id = town.settlement.id;
        int i = ContrabandRules.wanted(id.getMostSignificantBits() ^ id.getLeastSignificantBits(),
                WorldCalendar.today(level.getServer()), goods.size());
        return i < 0 ? ItemStack.EMPTY : new ItemStack(goods.get(i));
    }

    /** Every tagged good a holding of this charter bans, in id order (brews aside: they are banned by effect). */
    static List<Item> banned(Charter charter) {
        List<Item> out = new ArrayList<>();
        for (var tag : List.of(Contraband.GRAVE, Contraband.VICE)) {
            BuiltInRegistries.ITEM.getTag(tag).ifPresent(set -> {
                for (Holder<Item> h : set) {
                    if (!out.contains(h.value()) && Contraband.banned(charter, new ItemStack(h.value()))) out.add(h.value());
                }
            });
        }
        out.sort(Comparator.comparing(i -> BuiltInRegistries.ITEM.getKey(i).toString()));
        return out;
    }

    /** Smuggler's Road: whether {@code town}'s guards and posts no longer search this player. */
    public static boolean roadOwned(ServerPlayer p, UUID town) {
        return Contraband.level(p) >= ContrabandRules.SMUGGLERS_ROAD
                && ContrabandRules.roadOwned(runs(p).getInt(town.toString()));
    }

    /**
     * A paid pass at one of {@code keeper}'s toll posts: searched at {@code chance} unless the road is the player's;
     * carrying its banned goods through unfound counts a run on that road.
     */
    public static void tollPass(ServerPlayer p, SettlementData.Town keeper, BlockPos pos, double chance) {
        UUID town = keeper.settlement.id;
        if (roadOwned(p, town)) return;
        if (!carries(p, town)) return;
        boolean caught = p.getRandom().nextDouble() < chance && Contraband.search(p, keeper, pos, null).caught();
        if (caught) return;
        CompoundTag runs = runs(p);
        runs.putInt(town.toString(), runs.getInt(town.toString()) + 1);
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.put(RUNS, runs);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);   // kept through death
    }

    private static CompoundTag runs(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(RUNS);
    }
}
