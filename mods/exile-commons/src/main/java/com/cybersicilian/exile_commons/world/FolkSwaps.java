package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Trades between townsfolk in view (#2280 part 4, with #1903's talk you can see): at the market hour two townsfolk
 * of different trades who stand together stop, each holding what their trade makes, and swap. The one whose goods
 * are worth less at the town's market makes up the difference from their own purse, as far as it reaches. It is a
 * scene for whoever is near: a swap only starts round a player, one at a time in a town, and no town stock moves
 * (each trades from what their own household holds, which the town's books don't itemise).
 */
public final class FolkSwaps {
    /** Looks for a pair this often, in ticks, and how long a swap stands; the goods change hands halfway. */
    static final int CHECK_TICKS = 100, SWAP_TICKS = 80;
    /** A townsperson swaps no more often than this, in ticks. */
    static final int REST_TICKS = 2400;
    static final double LOOK_REACH = 24;

    /** One swap under way: who, what each brought, and what each held before. */
    static final class Swap {
        final UUID town;
        final TownspersonEntity first, second;
        final ItemStack firstGoods, secondGoods, firstHeld, secondHeld;
        final long firstWorth, secondWorth, began;
        boolean passed;

        Swap(UUID town, TownspersonEntity first, TownspersonEntity second, ItemStack firstGoods, ItemStack secondGoods,
             long firstWorth, long secondWorth, long began) {
            this.town = town;
            this.first = first;
            this.second = second;
            this.firstGoods = firstGoods;
            this.secondGoods = secondGoods;
            this.firstHeld = first.getMainHandItem().copy();
            this.secondHeld = second.getMainHandItem().copy();
            this.firstWorth = firstWorth;
            this.secondWorth = secondWorth;
            this.began = began;
        }

        boolean going(long now) {
            return now < began + SWAP_TICKS && first.isAlive() && second.isAlive() && first.chatting().with() == second
                    && second.chatting().with() == first;
        }
    }

    private static final List<Swap> SWAPS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    private FolkSwaps() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FolkSwaps::onTick);
    }

    private static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (!SWAPS.isEmpty()) step(server);
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        long now = server.overworld().getGameTime();
        LAST.values().removeIf(t -> now - t > REST_TICKS);
        SettlementData towns = SettlementData.get(server);
        for (ServerLevel level : server.getAllLevels()) {
            Set<UUID> looked = new HashSet<>();
            for (ServerPlayer player : level.players()) {
                if (player.isSpectator()) continue;
                Optional<SettlementData.Town> town = towns.townAt(level, player.blockPosition());
                if (town.isPresent() && looked.add(town.get().settlement.id)) look(level, town.get(), player);
            }
        }
    }

    /** Starts a swap round {@code player} if the town has none going and two of different trades stand together. */
    private static void look(ServerLevel level, SettlementData.Town town, ServerPlayer player) {
        UUID townId = town.settlement.id;
        if (SWAPS.stream().anyMatch(s -> s.town.equals(townId))) return;
        long dayTime = TownClock.dayTime(level, town), now = level.getGameTime();
        List<TownspersonEntity> free = new ArrayList<>(level.getEntitiesOfClass(TownspersonEntity.class,
                player.getBoundingBox().inflate(LOOK_REACH), t -> free(t, town, dayTime, now)));
        Collections.shuffle(free, new Random(level.random.nextLong()));
        for (int i = 0; i < free.size(); i++) {
            for (int j = i + 1; j < free.size(); j++) {
                TownspersonEntity a = free.get(i), b = free.get(j);
                if (a.distanceToSqr(b) > Chatting.REACH * Chatting.REACH) continue;
                if (begin(level, town, a, b, now)) return;
            }
        }
    }

    /** Free to stop and trade now: one of the town's with a trade, awake, idle, off duty, at the market hour. */
    private static boolean free(TownspersonEntity t, SettlementData.Town town, long dayTime, long now) {
        if (!t.isAlive() || t.isSleeping() || t.isBaby() || t.isBound() || t.getTarget() != null || t.chatting().on()
                || t.showing().on() || t.isGuard() || t.keepsPost() || t.getTradingPlayer() != null) return false;
        if (product(town.settlement, t.getUUID()).isEmpty()) return false;
        Long last = LAST.get(t.getUUID());
        if (last != null && now - last < REST_TICKS) return false;
        DayPlan.Phase phase = DayPlan.at(dayTime, DayPlan.offset(t.getUUID()));
        return phase == DayPlan.Phase.MARKET && Gatherings.at(town.settlement.id, t.getUUID(), false, phase, now).isEmpty();
    }

    /** What a townsperson's trade makes, when it is a market good with an item to hold. */
    private static Optional<Commodity> product(Settlement s, UUID person) {
        Townsperson p = s.person(person).orElse(null);
        Profession job = p == null || p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job == null || job.product() == null) return Optional.empty();
        return DailyTick.goods.get(job.product()).filter(c -> TownShop.goods(c.id()).isPresent());
    }

    private static boolean begin(ServerLevel level, SettlementData.Town town, TownspersonEntity a, TownspersonEntity b, long now) {
        Settlement s = town.settlement;
        Optional<Commodity> mine = product(s, a.getUUID()), theirs = product(s, b.getUUID());
        if (mine.isEmpty() || theirs.isEmpty() || mine.get().id().equals(theirs.get().id())) return false;
        Item ai = TownShop.goods(mine.get().id()).orElseThrow(), bi = TownShop.goods(theirs.get().id()).orElseThrow();
        Swap swap = new Swap(s.id, a, b, new ItemStack(ai), new ItemStack(bi),
                s.market.price(mine.get(), s.target(mine.get())), s.market.price(theirs.get(), s.target(theirs.get())), now);
        a.chatting().begin(b, SWAP_TICKS);
        b.chatting().begin(a, SWAP_TICKS);
        LAST.put(a.getUUID(), now);
        LAST.put(b.getUUID(), now);
        a.setItemSlot(EquipmentSlot.MAINHAND, swap.firstGoods.copy());
        b.setItemSlot(EquipmentSlot.MAINHAND, swap.secondGoods.copy());
        SWAPS.add(swap);
        return true;
    }

    /** Halfway the goods change hands and the difference is paid; at the end, or when cut short, hands go back. */
    private static void step(MinecraftServer server) {
        for (Swap s : SWAPS) {
            long now = s.first.level().getGameTime();
            if (!s.going(now)) {
                SWAPS.remove(s);
                s.first.setItemSlot(EquipmentSlot.MAINHAND, s.firstHeld);
                s.second.setItemSlot(EquipmentSlot.MAINHAND, s.secondHeld);
                if (s.first.chatting().with() == s.second) s.first.chatting().end();
                if (s.second.chatting().with() == s.first) s.second.chatting().end();
                continue;
            }
            if (s.passed || now < s.began + SWAP_TICKS / 2) continue;
            s.passed = true;
            s.first.setItemSlot(EquipmentSlot.MAINHAND, s.secondGoods.copy());
            s.second.setItemSlot(EquipmentSlot.MAINHAND, s.firstGoods.copy());
            s.first.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            s.second.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            s.first.level().playSound(null, s.first.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.2F);
            settle(server, s);
        }
    }

    /** The one whose goods are worth less pays the difference from their own purse, as far as it reaches. */
    private static void settle(MinecraftServer server, Swap s) {
        if (!(s.first.level() instanceof ServerLevel level)) return;
        SettlementData data = SettlementData.get(server);
        for (SettlementData.Town town : data.towns()) {
            if (!town.settlement.id.equals(s.town)) continue;
            Townsperson a = town.settlement.person(s.first.getUUID()).orElse(null);
            Townsperson b = town.settlement.person(s.second.getUUID()).orElse(null);
            if (a == null || b == null) return;
            long owed = paid(a, b, s.firstWorth, s.secondWorth);
            if (owed != 0) data.setDirty();
            return;
        }
    }

    /**
     * Moves the difference in worth between two purses: positive when {@code a} paid {@code b} (a's goods were worth
     * less), negative the other way; never more than the payer holds.
     */
    static long paid(Townsperson a, Townsperson b, long aWorth, long bWorth) {
        long diff = bWorth - aWorth;   // what a owes b
        if (diff > 0) {
            long pay = Math.min(diff, Math.max(0, a.purse));
            a.purse -= pay;
            b.purse += pay;
            return pay;
        }
        long pay = Math.min(-diff, Math.max(0, b.purse));
        b.purse -= pay;
        a.purse += pay;
        return -pay;
    }
}
