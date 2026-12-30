package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_commons.town.*;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.Beverages;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.TradePerks;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** Accounts belong to the resident and customer character, even while either is unloaded. */
public final class ResidentAccounts {
    private ResidentAccounts() {}

    public static boolean invest(ServerPlayer player, SettlementData.Town home, Townsperson trader, boolean collect) {
        if (!CountingHouse.local()) return false;
        var town = home.settlement;
        var who = Characters.id(player);
        if (collect) {
            var account = trader.haggles.get(who);
            if (account == null || account.hundredths < 100) return false;
            long copper = account.hundredths / 100;
            account.hundredths %= 100;
            Purse.add(player, copper);
            player.displayClientMessage(Component.literal("+" + copper), true);
        } else {
            ItemStack coin = player.getMainHandItem();
            long value = Purse.value(coin);
            if (value <= 0 || !TownShop.keeps(player.serverLevel(), trader.id)
                    || trader.haggles.values().stream().mapToInt(m -> m.shares).sum() >= 10) return false;
            var account = TownHaggle.memory(trader, who, town.day);
            coin.shrink(1);
            town.market.addTreasury(value);
            account.shares++;
            player.displayClientMessage(Component.literal(account.shares + "%"), true);
        }
        SettlementData.get(player.server).setDirty();
        return true;
    }

    /** One percent of settled gross receipts per share. Carry fractional copper across visits. */
    static void dividend(Settlement town, Townsperson keeper, long price) {
        if (price <= 0 || !CountingHouse.local()) return;
        for (var account : keeper.haggles.values()) {
            if (account.shares <= 0) continue;
            long previous = account.hundredths;
            long next = previous + price * account.shares;
            long reserve = next / 100 - previous / 100;
            if (next < previous || reserve > town.market.treasury()) continue;
            town.market.addTreasury(-reserve);
            account.hundredths = next;
        }
    }

    public static boolean mediate(ServerPlayer player, SettlementData.Town home, Townsperson a, Mob first) {
        var level = player.serverLevel();
        for (var other : level.getEntitiesOfClass(TownspersonEntity.class, first.getBoundingBox().inflate(8))) {
            if (other == first || !other.isAlive() || !first.hasLineOfSight(other)) continue;
            var b = home.settlement.person(other.getUUID()).orElse(null);
            if (b == null || (a.relationships.getOrDefault(b.id,0) >= 0 && b.relationships.getOrDefault(a.id,0) >= 0
                    && first.getTarget() != other && other.getTarget() != first)) continue;
            settle(first, a, other, player);
            settle(other, b, first, player);
            SettlementData.get(player.server).setDirty();
            return true;
        }
        return false;
    }

    private static void settle(Mob body, Townsperson person, Mob rival, ServerPlayer player) {
        if (body.getTarget() == rival) body.setTarget(null);
        if (body.getLastHurtByMob() == rival) body.setLastHurtByMob(null);
        person.relationships.merge(rival.getUUID(), 0, Math::max);
        var who = Characters.id(player);
        person.relationships.put(who, Relationship.clamp(person.relationship(who) + 5));
        person.haggles.computeIfAbsent(who, ignored -> new HaggleMemory()).helped = true;
        body.getLookControl().setLookAt(rival);
        Cue.done(player.serverLevel(), body.blockPosition());
    }

    static boolean priority(ServerPlayer player, TownspersonEntity giver) {
        if (!TradePerks.isPatron(player)) return false;
        return giver.talkPerson(player.serverLevel()).map(p -> p.haggles.get(Characters.id(player)))
                .filter(m -> m.helped).isPresent();
    }

    /** Offer the actual errand privately, without opening a screen or accepting work for the player. */
    static void invite(ServerLevel level, TownspersonEntity giver) {
        var home = giver.talkTown(level).orElse(null);
        if (home == null) return;
        var town = home.settlement;
        var person = town.person(giver.getUUID()).orElse(null);
        if (person == null) return;
        for (var entry : person.haggles.entrySet()) {
            var m = entry.getValue();
            if (!m.helped || m.invited >= town.day) continue;
            ServerPlayer friend = Characters.awake(level.getServer(), entry.getKey());
            if (friend == null || friend.level() != level || !TradePerks.isPatron(friend)
                    || friend.distanceToSqr(giver) > 256 || !giver.hasLineOfSight(friend)) continue;
            var errand = TownErrands.errand(friend, giver).orElse(null);
            if (errand == null) continue;
            m.invited = town.day;
            SettlementData.get(level.getServer()).setDirty();
            giver.getLookControl().setLookAt(friend);
            friend.displayClientMessage(giver.getName().copy().append(" · ").append(TownErrands.describe(friend, errand)), false);
            Cue.show(friend, giver.blockPosition(), TownErrands.icon(errand.ask()));
            return;
        }
    }

    private static Pos feet(Entity e) {
        var b = e.blockPosition();
        return new Pos(b.getX(), b.getY(), b.getZ());
    }

    public static boolean round(ServerPlayer buyer, SettlementData.Town home, Mob server) {
        var level = buyer.serverLevel();
        var room = RoomScan.scan(new LevelBlockGrid(level), feet(buyer), RoomScan.DEFAULT_MAX_VOLUME);
        if (!room.enclosed() || !room.interior().contains(feet(server))
                || RoomTypeRules.classify(RoomSummaries.of(level,room)).best() != RoomType.TAVERN) return false;
        var town = home.settlement;
        var who = Characters.id(buyer);
        var guests = new ArrayList<Mob>();
        for (var resident : town.people) {
            if (!(level.getEntity(resident.id) instanceof Mob guest) || !guest.isAlive()
                    || !room.interior().contains(feet(guest))) continue;
            var previous = resident.haggles.get(who);
            if (previous != null && previous.roundDay == town.day) return false;
            guests.add(guest);
        }
        var drink = Beverages.INSTANCE.rows().stream().filter(row -> row.drink().getPath().contains("juice")
                || row.drink().getPath().contains("tea")).flatMap(row -> row.resolve().stream()).findFirst().orElse(null);
        if (guests.isEmpty() || drink == null || !Purse.pay(buyer, guests.size() * 2L)) return false;
        town.market.addTreasury(guests.size() * 2L);
        for (Mob guest : guests) {
            var person = town.person(guest.getUUID()).orElseThrow();
            var account = TownHaggle.memory(person, who, town.day);
            int before = person.relationship(who);
            account.roundDay = town.day;
            account.warmth = Relationship.clamp(before + 5) - before;
            person.relationships.put(who, before + account.warmth);
            var cup = new ItemStack(drink.drink());
            Cue.show(buyer, guest.blockPosition(), cup.copy());
            cup.finishUsingItem(level, guest);
        }
        SettlementData.get(level.getServer()).setDirty();
        return true;
    }
}
