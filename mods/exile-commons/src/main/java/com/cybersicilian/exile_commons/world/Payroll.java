package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.work.DayHire;
import com.cybersicilian.exile.rules.work.Wages;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Employment;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.StockpileAccess;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Station workers' employment and pay (docs/station-work.md, #690). Exile Command hires and releases them when a
 * commander assigns them a station from a post, and asks for payday before each stretch of work. The wage
 * ({@link com.cybersicilian.exile_commons.town.Settlement#wage}) is taken once a day from beads in the station's in
 * crates, making change, and goes into the town's treasury. A day it isn't there they don't work, a ghost garnet bead
 * bobs over the in crate, and after {@link Wages#QUIT_AFTER} such days in a row they quit and say so.
 */
public final class Payroll {
    /** How far a worker's cues are seen. */
    public static final double VIEW = 16;
    /** Ticks between reminders over the in crate while a worker waits unpaid. */
    public static final int REMIND_EVERY = 200;
    /** A station worker's day wage paid from the in crates: trains the employer's Middle Management (act_xp/niche.json). */
    public static final ResourceLocation PAID_WAGE = com.cybersicilian.exile_commons.ExileCommons.id("paid_wage");

    private Payroll() {
    }

    /** What payday came to for one person. */
    public enum Pay {
        /** Paid for today: they work. */
        PAID,
        /** Not paid today: they wait. */
        UNPAID,
        /** That was the last unpaid day: they have left the job. */
        QUIT,
        /** On the town's books but not hired (released, or quit before). */
        NOT_EMPLOYED,
        /** Not on any town's books, so nobody pays or is paid. */
        NOT_ON_BOOKS
    }

    /** A station move keeps its existing account. An active day contract owns
     * the worker through its final tick. A fresh hire cannot resell a paid shift. */
    record Availability(boolean station, boolean stationPaid, boolean shiftPaid, DayHire.Contract contract, long now) {
        boolean serving() {
            return contract != null && !contract.over(now);
        }

        boolean stationOpen() {
            return !serving() && (station || stationPaid || !shiftPaid);
        }

        boolean dayOpen(UUID employer) {
            return !station && DayHire.free(contract, employer, now) && (serving() || !stationPaid && !shiftPaid);
        }
    }

    private static Availability availability(ServerLevel level, Entity person, @Nullable Booked b) {
        var server = level.getServer();
        long day = today(server.overworld());
        return new Availability(b != null && b.person.employed(),
                b != null && b.person.stationPaidThrough >= today(level),
                b != null && b.town.finance.paidShift(b.person.id, day),
                HiredHands.get(server).contracts.get(person.getUUID()), HiredHands.now(server));
    }

    /** For Command previews. Unbooked hands retain their existing unpaid path. */
    public static boolean canWork(ServerLevel level, Entity person) {
        return availability(level, person, booked(level, person).orElse(null)).stationOpen();
    }

    /** Recheck before replacing a station, including orders sent after a stale preview. */
    public static boolean hire(ServerLevel level, Entity person, BlockPos station, UUID employer) {
        var b = booked(level, person).orElse(null);
        if (b == null || !availability(level, person, b).stationOpen()) return false;
        b.town.settlement.hire(b.person, station.asLong(), level.dimension().location().toString(), employer, today(level));
        b.data.setDirty();
        return true;
    }

    public static void release(ServerLevel level, Entity person) {
        booked(level, person).filter(x -> x.person.employed()).ifPresent(x -> {
            x.town.settlement.release(x.person);
            x.data.setDirty();
        });
    }

    /** Where a hired person works, if they are hired in this dimension. */
    public static Optional<BlockPos> station(ServerLevel level, Entity person) {
        return booked(level, person).map(x -> x.person.employment)
                .filter(e -> e != null && e.dimension.equals(level.dimension().location().toString()))
                .map(e -> BlockPos.of(e.station));
    }

    /** Only the awake employer of this station can extend the hand's own shift. Payroll still applies. */
    public static boolean nightShift(ServerLevel level, Entity person) {
        var job = booked(level,person).map(x -> x.person.employment).orElse(null);
        if (job == null || !job.dimension.equals(level.dimension().location().toString())) return false;
        var boss = Characters.awake(level.getServer(),job.employer);
        return boss != null && boss.level() == level && boss.isAlive() && !boss.isSpectator()
                && !boss.isSleeping() && !com.cybersicilian.exile_core.skills.FeatRest.virtual(boss)
                && ExileSkills.has(boss,"insomnia.up_all_night");
    }

    /** Today's payday for a hired person: pays the wage from the station's in crates if it is due and there. */
    public static Pay payday(ServerLevel level, Entity person) {
        Optional<Booked> found = booked(level, person);
        if (found.isEmpty()) return Pay.NOT_ON_BOOKS;
        Booked b = found.get();
        Employment job = b.person.employment;
        if (job == null) return Pay.NOT_EMPLOYED;
        // Older saves could contain both jobs. Pause the station without
        // taking beads, granting training or counting a missed payday.
        if (HiredHands.serving(level.getServer(), person.getUUID())) return Pay.UNPAID;
        long day = today(level);
        BlockPos station = BlockPos.of(job.station);
        boolean due = !job.account.paidOn(day);
        long wage = b.town.settlement.wage(b.person, DailyTick.professions, DailyTick.goods);
        if (due) wage = SkillGains.wage(wage, ExileSkills.bonus(Characters.awake(level.getServer(), job.employer),
                "middle_management.wages"));
        boolean paying = due && take(level, WorkCrates.supply(level, station), station, wage);
        Wages.Settled s = job.account.settle(day, paying);
        job.account = s.account();
        if (paying) {
            b.town.settlement.market.addTreasury(wage);
            // Middle Management (#1008): the employer, if awake, once for each worker's day wage paid
            NicheActs.credit(Characters.awake(level.getServer(), job.employer), PAID_WAGE, null, 0);
        }
        if (paying || s.newMiss()) b.data.setDirty();
        return switch (s.outcome()) {
            case PAID -> {
                var be = level.getBlockEntity(station);
                boolean held = be != null && be.getPersistentData().hasUUID("exile_hold")
                        && job.employer.equals(be.getPersistentData().getUUID("exile_hold"));
                yield held ? Pay.UNPAID : Pay.PAID;
            }
            case UNPAID -> {
                if (s.newMiss() || level.getGameTime() % REMIND_EVERY < 20) {
                    remind(level, station, person);
                    var employer = Characters.awake(level.getServer(), job.employer);
                    if (employer != null && employer.level() == level && person instanceof net.minecraft.world.entity.Mob worker
                            && com.cybersicilian.exile_core.skills.ExileSkills.has(employer, "middle_management.open_door")) {
                        worker.getNavigation().moveTo(employer, 1.15);
                        Cue.show(employer, station, new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET), (int)Math.min(999, wage));
                    }
                }
                yield Pay.UNPAID;
            }
            case QUIT -> {
                b.town.settlement.release(b.person);
                b.data.setDirty();
                Cue.say(person, Component.translatable("exile_commons.work.quit"));
                LedgerNotes.add(level.getServer(), job.employer, "exile_commons.ledger.note.worker_quit");
                yield Pay.QUIT;
            }
        };
    }

    /** The day number payday counts by (a day starts at sunrise). */
    public static long today(ServerLevel level) {
        return level.getDayTime() / 24000L;
    }

    /**
     * A squad soldier's daily wage (Exile Command squads, #1049): the station wage their trade would earn them at a
     * soldier's {@code rate} ({@link Wages#soldier}), in good coins from {@code purse} (the squad's supply crate) or,
     * with none, from the stores within {@code radius} of {@code near}, into their town's treasury. True when paid,
     * and for someone no town has on its books, since nobody could pay them. Command keeps the soldier's account.
     */
    public static boolean paySoldier(ServerLevel level, Entity person, @Nullable IItemHandler purse, BlockPos near, int radius,
                                     double rate) {
        Optional<Booked> found = booked(level, person);
        if (found.isEmpty()) return true;
        Booked b = found.get();
        long wage = Wages.soldier(b.town.settlement.wage(b.person, DailyTick.professions, DailyTick.goods), rate);
        boolean paid = purse != null ? take(level, purse, near, wage) : takeFromStores(level, near, radius, wage);
        if (paid) {
            b.town.settlement.market.addTreasury(wage);
            b.data.setDirty();
        }
        return paid;
    }

    /** Takes {@code wage} in good coins from the stores near {@code near}, smallest first, and stores the change. */
    static boolean takeFromStores(ServerLevel level, BlockPos near, int radius, long wage) {
        StockpileAccess stores = ExileServices.stockpiles();
        List<ItemStack> taken = new ArrayList<>();
        long got = 0;
        for (Coins.Kind kind : Coins.Kind.values()) {
            CoinItem coin = CommonsRegistries.coin(kind);
            while (got < wage) {
                int want = (int) Math.min(64, (wage - got + kind.value - 1) / kind.value);
                ItemStack t = stores.takeNear(level, near, radius, s -> s.is(coin), want, false);
                if (t.isEmpty()) break;
                taken.add(t);
                got += kind.value * t.getCount();
            }
        }
        if (got < wage) {
            for (ItemStack t : taken) store(level, near, radius, t);
            return false;
        }
        long[] counts = Coins.split(got - wage);
        for (int k = 0; k < counts.length; k++) {
            for (long n = counts[k]; n > 0; ) {
                ItemStack coins = new ItemStack(CommonsRegistries.coin(Coins.Kind.values()[k]), (int) Math.min(n, 64));
                n -= coins.getCount();
                store(level, near, radius, coins);
            }
        }
        return true;
    }

    private static void store(ServerLevel level, BlockPos near, int radius, ItemStack stack) {
        ItemStack rest = ExileServices.stockpiles().putNear(level, near, radius, stack, false);
        if (!rest.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, near.getX() + 0.5, near.getY() + 1, near.getZ() + 0.5, rest);
    }

    /** Takes {@code wage} in good coins from {@code supply}, smallest first, and puts the change back (spilling at {@code at}). */
    static boolean take(ServerLevel level, IItemHandler supply, BlockPos station, long wage) {
        List<Integer> slots = new ArrayList<>();
        long have = 0;
        for (int i = 0; i < supply.getSlots(); i++) {
            ItemStack s = supply.getStackInSlot(i);
            if (s.getItem() instanceof CoinItem coin) {
                slots.add(i);
                have += coin.kind.value * s.getCount();
            }
        }
        if (have < wage) return false;
        slots.sort(Comparator.comparingLong(i -> value(supply.getStackInSlot(i))));
        long owed = wage, taken = 0;
        for (int i : slots) {
            if (owed <= 0) break;
            long each = value(supply.getStackInSlot(i));
            int n = (int) Math.min(supply.getStackInSlot(i).getCount(), (owed + each - 1) / each);
            ItemStack out = supply.extractItem(i, n, false);
            taken += each * out.getCount();
            owed -= each * out.getCount();
        }
        change(level, station, supply, taken - wage);
        return true;
    }

    private static long value(ItemStack s) {
        return s.getItem() instanceof CoinItem coin ? coin.kind.value : Long.MAX_VALUE;
    }

    private static void change(ServerLevel level, BlockPos station, IItemHandler supply, long copper) {
        if (copper <= 0) return;
        long[] counts = Coins.split(copper);
        for (int k = 0; k < counts.length; k++) {
            long n = counts[k];
            while (n > 0) {
                ItemStack coins = new ItemStack(CommonsRegistries.coin(Coins.Kind.values()[k]), (int) Math.min(n, 64));
                n -= coins.getCount();
                ItemStack rest = ItemHandlerHelper.insertItem(supply, coins, false);
                if (!rest.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, station.getX() + 0.5,
                        station.getY() + 1, station.getZ() + 0.5, rest);
            }
        }
    }

    /** A ghost garnet bead over the in crate, for the players near enough to see it. */
    private static void remind(ServerLevel level, BlockPos station, Entity person) {
        BlockPos at = station.above();
        for (WorkCrateBlockEntity crate : WorkCrates.around(level, station)) {
            if (crate.mark() == WorkMark.IN) {
                at = crate.getBlockPos();
                break;
            }
        }
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(person) <= VIEW * VIEW) Cue.want(p, at, CommonsRegistries.coin(Coins.Kind.GARNET));
        }
    }

    // --- hired for the day (#2508, after Millenaire's hired villagers; rules in DayHire) ---

    /** What hiring {@code hand} for a day comes to for {@code player}: the hand's wage and the player's share of it. */
    public record DayWage(long wage, long playerPays, boolean guard) {}

    /** The day wage {@code hand} asks of {@code player}; empty for someone who can't be hired (a child, a station hand). */
    public static Optional<DayWage> dayWage(ServerPlayer player, TownspersonEntity hand) {
        ServerLevel level = player.serverLevel();
        return booked(level, hand).filter(b -> hireable(b, hand) &&
                availability(level, hand, b).dayOpen(Characters.id(player))).map(b -> {
            boolean guard = hand.isGuard();
            long wage = DayHire.wage(b.town.settlement.wage(b.person, DailyTick.professions, DailyTick.goods),
                    b.town.settlement.market.level(), guard);
            boolean member = b.town.member(player);
            wage = SkillGains.wage(wage, ExileSkills.bonus(player, "middle_management.wages"));
            return new DayWage(wage, DayHire.playerShare(wage, member), guard);
        });
    }

    private static boolean hireable(Booked b, TownspersonEntity hand) {
        return !hand.isBaby() && !b.person.isChild(b.town.settlement.day) && !b.person.employed() && !b.person.isSpecialist();
    }

    /** {@code hand}'s contract now, if they are hired and the day isn't over. */
    public static Optional<DayHire.Contract> contract(ServerLevel level, Entity hand) {
        long now = HiredHands.now(level.getServer());
        return Optional.ofNullable(HiredHands.get(level.getServer()).contracts.get(hand.getUUID())).filter(c -> !c.over(now));
    }

    /** Why {@code player} can't hire or extend {@code hand} now, or empty when the day's wage was paid and they serve. */
    public static Optional<String> hireForDay(ServerPlayer player, TownspersonEntity hand) {
        ServerLevel level = player.serverLevel();
        UUID me = Characters.id(player);
        HiredHands hands = HiredHands.get(level.getServer());
        long now = HiredHands.now(level.getServer());
        DayHire.Contract current = hands.contracts.get(hand.getUUID());
        if (!DayHire.free(current, me, now)) return Optional.of("taken");
        Optional<Booked> b = booked(level, hand).filter(x -> hireable(x, hand));
        Optional<DayWage> w = dayWage(player, hand);
        if (b.isEmpty() || w.isEmpty()) return Optional.of("not_for_hire");
        Booked x = b.get();
        if (x.person.purse > Long.MAX_VALUE - w.get().wage()) return Optional.of("not_for_hire");
        // A member's town covers the rest from its treasury, as far as the treasury goes; the player pays what it can't.
        long townPays = Math.min(w.get().wage() - w.get().playerPays(), Math.max(0, x.town.settlement.market.treasury()));
        if (!Purse.pay(player, w.get().wage() - townPays)) return Optional.of("short");
        x.town.settlement.market.addTreasury(-townPays);
        x.person.purse += w.get().wage();   // The hand keeps the full wage (docs/economy.md § Purses).
        boolean extending = current != null && !current.over(now);
        hands.contracts.put(hand.getUUID(), extending ? current.extended() : DayHire.hire(me, now));
        hands.setDirty();
        x.data.setDirty();
        return Optional.empty();
    }

    /** Lets {@code player}'s hand go before their day is over; nothing is paid back. */
    public static boolean releaseHand(ServerPlayer player, TownspersonEntity hand) {
        HiredHands hands = HiredHands.get(player.getServer());
        DayHire.Contract c = hands.contracts.get(hand.getUUID());
        if (c == null || !c.employer().equals(Characters.id(player))) return false;
        hands.contracts.remove(hand.getUUID());
        hands.setDirty();
        HiredHands.goHome(hand);
        return true;
    }

    /** Sets the stance of every hand {@code player} hired within {@link DayHire#STANCE_REACH}; how many heard it. */
    public static int stance(ServerPlayer player, boolean aggressive) {
        HiredHands hands = HiredHands.get(player.getServer());
        UUID me = Characters.id(player);
        int heard = 0;
        for (TownspersonEntity t : player.serverLevel().getEntitiesOfClass(TownspersonEntity.class,
                player.getBoundingBox().inflate(DayHire.STANCE_REACH))) {
            DayHire.Contract c = hands.contracts.get(t.getUUID());
            if (c == null || !c.employer().equals(me)) continue;
            hands.contracts.put(t.getUUID(), c.stance(aggressive));
            if (!aggressive) t.setTarget(null);
            heard++;
        }
        if (heard > 0) hands.setDirty();
        return heard;
    }

    private record Booked(SettlementData data, SettlementData.Town town, Townsperson person) {}

    private static Optional<Booked> booked(ServerLevel level, Entity person) {
        SettlementData data = SettlementData.get(level.getServer());
        for (SettlementData.Town town : data.towns()) {
            Optional<Townsperson> p = town.settlement.person(person.getUUID());
            if (p.isPresent()) return Optional.of(new Booked(data, town, p.get()));
        }
        return Optional.empty();
    }
}
