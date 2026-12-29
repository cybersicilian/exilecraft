package com.cybersicilian.exile_legends.realm.toll;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.crime.ContrabandRules;
import com.cybersicilian.exile.rules.crime.TaxRules;
import com.cybersicilian.exile.rules.realm.trade.TollPost;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.storage.Carried;
import com.cybersicilian.exile_legends.factions.CoreFactionHooks;
import com.cybersicilian.exile_legends.realm.RealmBorders;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Paying at a toll post (#1914; Ian's card, 2026-12-02: players' carts and packs pay at the same share as the towns'
 * trade). The goods a player brings through (Commons' market goods, {@link EconomyData#commodityFor}; packs, boxes,
 * mounts, boats, carts and a ridden contraption count as the inventory does, #1940) owe the post's share of
 * what they sell for in the town the toll is kept by, the nearest town of the realm entered; the coin goes from the
 * purse to that town's treasury, as the towns' own trade pays it. A pass lasts long enough to bring a cart through and
 * come back. Short of coin, the post knocks and shows a coin; going round is the other way. Tax Evasion's Small Change
 * halves the toll for someone wearing no armour; its Charitable Foundation meets a toll from the traveller's account on
 * the keeping town's books first, each copper given counting twice ({@link TaxRules#gift}). A paid post also searches who it lets through for goods the keeping
 * town bans ({@code law/contraband/Contraband}). Core Crown ranks (#3306): Friends ({@code tolls_waived}) pay nothing,
 * Road Wardens ({@code road_warden}) aren't searched, and a Hand of the Crown ({@code council_chancellor}) passes even
 * a shut boom.
 */
final class TollGate {
    /** Ticks before a player standing at the boom short of coin is knocked again. */
    static final int REFUSE_TICKS = 60;
    static final String SMALL_CHANGE = "tax_evasion.small_change";
    static final String CHARITABLE_FOUNDATION = "tax_evasion.charitable_foundation";

    private TollGate() {}

    /** A player at the boom, or using the post: true when it may lift for them, after taking any toll they owe. */
    static boolean pass(TollPostEntity post, ServerLevel level, BlockState state, ServerPlayer p, boolean clicked) {
        return pass(post, level, state, p, clicked, way(post, state, p));
    }

    /**
     * As {@link #pass(TollPostEntity, ServerLevel, BlockState, ServerPlayer, boolean)}, going {@code way} (0 ahead, 1
     * back): for one already through the boom's line by the time the post looks ({@link TollDodge}).
     */
    static boolean pass(TollPostEntity post, ServerLevel level, BlockState state, ServerPlayer p, boolean clicked, int way) {
        BlockPos pos = post.getBlockPos();
        TollPostBlock.Law law = state.getValue(TollPostBlock.LAW);
        UUID who = Characters.id(p);
        long now = level.getGameTime();
        boolean chancellor = CoreFactionHooks.has(p, CoreFactionHooks.COUNCIL_CHANCELLOR);
        if (post.passes.getOrDefault(who, 0L) > now) BorderDodge.cleared(who, now);   // a pass still good (#1501)
        if (post.passes.getOrDefault(who, 0L) > now) return law != TollPostBlock.Law.SHUT || chancellor;
        ExileHints.fire(p, "look", state, pos);   // the process card, once
        if (law == TollPostBlock.Law.SHUT && !chancellor) {
            // walked up to or used: the knock, at most once a refusal spell (#2549)
            if (clicked || post.refused.getOrDefault(who, 0L) <= now) {
                Cue.no(p, pos, Why.OWNED);
                post.refused.put(who, now + REFUSE_TICKS);
            }
            return false;
        }
        if (law == TollPostBlock.Law.FREE) return true;
        Optional<SettlementData.Town> keeper = keeper(post, level, way);
        long due = (law == TollPostBlock.Law.SHUT || CoreFactionHooks.has(p, CoreFactionHooks.TOLLS_WAIVED)) ? 0L
                : lighter(p, smallChange(p, TollPost.due(load(p, keeper), post.share(way))));
        // A receipt covers the same post and direction through the local day, never a shut gate.
        String key = "exile_receipt_" + level.dimension().location() + "_" + pos.asLong() + "_" + way + "_" + who;
        long today = com.cybersicilian.exile_core.sky.LocalSky.localDayAt(level, pos);
        boolean receipt = ExileSkills.has(p, "tax_evasion.receipt");
        if (receipt && p.getPersistentData().contains(key) && p.getPersistentData().getLong(key) == today) due = 0;
        // A forged toll writ (Forgery's Trade Writ, #1501) is shown in place of coin, once: taken, nothing is owed;
        // seen through, the keeper keeps it, the toll stands and it is fraud against the town that keeps the toll.
        boolean waved = due > 0 && keeper.isPresent() && com.cybersicilian.exile_commons.law.Forgery
                .showWrit(p, keeper.get().settlement.id, due, p.getRandom().nextDouble()).orElse(false);
        long full = waved ? 0L : due;
        // Charitable Foundation (Tax Evasion, #1501): coin on the keeping town's books is given to its treasury
        // toward the toll, each copper counting twice; the purse owes only what is left.
        TaxRules.Gift gift = gift(level, p, keeper, full);
        long owed = gift.owed();
        if (owed > 0 && !Purse.pay(p, owed)) {
            if (clicked || post.refused.getOrDefault(who, 0L) <= now) {
                Cue.want(p, pos, new ItemStack(CommonsRegistries.coin(Coins.Kind.GARNET)));
                post.refused.put(who, now + REFUSE_TICKS);
            }
            return false;
        }
        if (full > 0) {
            if (receipt) {
                p.getPersistentData().putLong(key, today);
                Cue.show(p,pos,new ItemStack(net.minecraft.world.item.Items.PAPER));
            }
            keeper.ifPresent(t -> settle(level, who, t, gift));
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 1.6F);
        }
        post.passes.put(who, now + TollPost.PASS_TICKS);
        BorderDodge.cleared(who, now);   // let through at the post: the border itself asks nothing more (#1501)
        keeper.ifPresent(t -> search(p, t, pos));
        return true;
    }

    /**
     * Charitable Foundation: how a toll of {@code full} kept by {@code keeper} is met by {@code p}. With the perk and
     * coin on that town's books, part or all of it is a gift from their account ({@link TaxRules#gift}); otherwise
     * the purse owes it all.
     */
    static TaxRules.Gift gift(ServerLevel level, ServerPlayer p, Optional<SettlementData.Town> keeper, long full) {
        if (full <= 0 || keeper.isEmpty() || !ExileSkills.has(p, CHARITABLE_FOUNDATION)) return new TaxRules.Gift(0, Math.max(0, full));
        return TaxRules.gift(full, SettlementData.get(level.getServer()).balance(keeper.get(), Characters.id(p)));
    }

    /** A toll paid: the gift leaves {@code who}'s account at the keeping town, and it and the purse's part reach its treasury. */
    static void settle(ServerLevel level, UUID who, SettlementData.Town keeper, TaxRules.Gift gift) {
        SettlementData towns = SettlementData.get(level.getServer());
        if (gift.given() > 0) towns.deposit(keeper, who, -gift.given());
        keeper.settlement.market.addTreasury(gift.owed() + gift.given());
        towns.setDirty();
    }

    /**
     * The post searches a player it lets through, half the time, less with Smuggling's bonus (#2645); banned goods
     * carried through unfound count a run on Smuggler's Road, and an owned road isn't searched (#2720), nor is a
     * Crown Road Warden (#3306).
     */
    static void search(ServerPlayer p, SettlementData.Town keeper, BlockPos pos) {
        if (CoreFactionHooks.has(p, CoreFactionHooks.ROAD_WARDEN)) return;
        com.cybersicilian.exile_commons.law.contraband.Smuggling.tollPass(p, keeper, pos,
                ContrabandRules.tollSearch(ExileSkills.bonus(p, "smuggling.chance_guard_searches")));
    }

    /** Small Change (Tax Evasion 5): someone wearing no armour pays half the toll, rounded up. */
    static long smallChange(ServerPlayer p, long owed) {
        if (owed <= 1 || !ExileSkills.has(p, SMALL_CHANGE)) return owed;
        for (ItemStack worn : p.getInventory().armor) {
            if (!worn.isEmpty()) return owed;
        }
        return (owed + 1) / 2;
    }

    /** Tax Evasion's own bonus: the toll falls by its share (up to three tenths at 99), never below one bead. */
    static long lighter(ServerPlayer p, long owed) {
        double less = Math.min(0.9, Math.max(0, ExileSkills.bonus(p, "tax_evasion.tolls_tithes_pay")));
        return owed <= 1 || less <= 0 ? owed : Math.max(1L, Math.round(owed * (1 - less)));
    }

    /** Which way a player goes through: 0 ahead, 1 back, by the side of the boom they stand on. */
    static int way(TollPostEntity post, BlockState state, ServerPlayer p) {
        Direction facing = state.getValue(TollPostBlock.FACING), ahead = TollPostEntity.ahead(facing);
        Vec3 mid = TollPostEntity.middle(post.getBlockPos(), facing);
        return TollPost.heading(p.getX() - mid.x, p.getZ() - mid.z, ahead.getStepX(), ahead.getStepZ()) < 0 ? 1 : 0;
    }

    /** The town that keeps a toll for goods going {@code way}: the nearest town of the land entered. */
    static Optional<SettlementData.Town> keeper(TollPostEntity post, ServerLevel level, int way) {
        int land = way == 0 ? post.aheadLand : post.behindLand;
        if (land == TollPostEntity.NONE) return Optional.empty();
        return RealmBorders.townIn(level.getServer(), new LandId(land), post.getBlockPos());
    }

    /**
     * What a player brings through that a market buys, each line priced where the toll is kept (else at its base value):
     * their inventory, the packs and boxes in it, and what they ride, lead or draw, contraption included (#1940,
     * {@link Carried}). One rule for all of it: the same share of the same price.
     */
    static List<TollPost.Line> load(ServerPlayer p, Optional<SettlementData.Town> keeper) {
        List<TollPost.Line> out = new ArrayList<>();
        for (ItemStack s : Carried.goods(p)) {
            EconomyData.commodityFor(s).ifPresent(c -> out.add(new TollPost.Line(s.getCount(), price(c, keeper))));
        }
        return out;
    }

    private static long price(Commodity c, Optional<SettlementData.Town> keeper) {
        return keeper.map(t -> t.settlement.market.price(c, t.settlement.target(c))).orElse(c.baseValue());
    }
}
