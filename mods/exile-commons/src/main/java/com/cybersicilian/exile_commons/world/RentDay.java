package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.finance.MarketDay;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_core.sim.SimSetup;
import net.minecraft.server.MinecraftServer;
import com.cybersicilian.exile_commons.finance.DeskMoney;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.PropertyPerks;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;


/** A chest authorizes a local payment at this address. A moved or replaced block cannot present the old receipt.
 * The reserve is a sealed claim, not loose inventory a hopper could duplicate or withdraw. */
final class RentDay {
    private static final String SEAL = "exile_property_chest";

    private RentDay() {}

    private static long today(ServerLevel level) { return level.getServer().overworld().getDayTime() / 24_000L; }

    private static boolean current(SettlementData data, Town town, long day) {
        return day >= 0 && day == data.lastDay() && day == town.finance.day && CountingHouse.local() && !SimSetup.annalEnabled()
                && !Settlement.SHUT.test(town.settlement);
    }

    private static boolean matches(ServerLevel level, RentBook.Mark mark) {
        var at = BlockPos.of(mark.at());
        return LoadedBlockGrid.ready(level, at) && level.getBlockEntity(at) instanceof ChestBlockEntity box
                && box.getPersistentData().hasUUID(SEAL) && mark.seal().equals(box.getPersistentData().getUUID(SEAL));
    }

    static boolean use(ServerPlayer player, BlockPos chest, boolean stop, boolean execute) {
        var level = player.serverLevel();
        if (!LoadedBlockGrid.ready(level, chest) || !(level.getBlockEntity(chest) instanceof ChestBlockEntity box)
                || box.getLootTable() != null || ChestBlock.isChestBlockedAt(level, chest) || !box.canOpen(player)) return false;
        var data = SettlementData.get(level.getServer());
        var town = data.townAt(level, chest).orElse(null);
        var by = Characters.id(player);
        long day = today(level);
        if (town == null || !town.contains(level, player.blockPosition()) || !current(data, town, day)) return false;
        var book = town.counterEscrow.rents;
        var mark = book.marks.get(by);
        if (mark != null) {
            if (mark.at() != chest.asLong() || !matches(level, mark)) return false;
            if (!execute) return true;
            EconomyLink.financeAccess().requireSettlement();
            if (!book.redeem(by, mark.seal(), town.accounts, stop)) return false;
            if (stop) {
                box.getPersistentData().remove(SEAL);
                box.setChanged();
            }
            data.setDirty();
            player.displayClientMessage(Component.translatable(stop ? "exile_core.property.stopped" : "exile_core.property.collected",
                    DeskMoney.amount(mark.held())), true);
            return true;
        }
        if (stop || ExileSkills.level(player, Skill.named("property")) < 45
                || book.marks.values().stream().anyMatch(m -> m.at() == chest.asLong())) return false;
        var house = PropertyPerks.scan(level, player.blockPosition());
        if (Tenancies.roomOf(house, chest) < 0 || house.rooms().stream().noneMatch(r -> Tenancies.owns(level, town, by, r))) return false;
        if (!execute) return true;
        EconomyLink.financeAccess().requireSettlement();
        UUID seal = UUID.randomUUID();
        if (!book.mark(by, chest.asLong(), seal)) return false;
        box.getPersistentData().putUUID(SEAL, seal);
        box.setChanged();
        seed(level, town, by, day, house, CountingHouse.duplicateResidents(data.towns()));
        data.setDirty();
        Tenancies.say(player, "marked");
        return true;
    }

    static boolean waive(ServerLevel level, Town town, UUID who, UUID by, BlockPos bed, boolean execute) {
        var data = SettlementData.get(level.getServer());
        var book = town.counterEscrow.rents;
        var mark = book.marks.get(by);
        long day = today(level);
        if (mark == null || !matches(level, mark) || !current(data, town, day)
                || CountingHouse.duplicateResidents(data.towns()).contains(who)) return false;
        return book.holiday(who, by, bed.asLong(), day, execute);
    }

    /** The first inspection starts the clock. It cannot collect an earlier week's payment. */
    private static void seed(ServerLevel level, Town town, UUID owner, long day, HouseScan.House house, Set<UUID> duplicates) {
        var book = town.counterEscrow.rents;
        for (var p : town.settlement.people) {
            var bed = TownRooms.bedOf(level, p);
            if (let(level, town, owner, p, bed, house, duplicates))
                book.observe(p.id, owner, bed.asLong(), day, 0, 0);
        }
    }

    private static boolean let(ServerLevel level, Town town, UUID by,
                               com.cybersicilian.exile_commons.town.Townsperson p, BlockPos bed,
                               HouseScan.House house, Set<UUID> duplicate) {
        return !duplicate.contains(p.id) && !p.isChild(town.settlement.day) && p.ownsBedroom && p.housed
                && p.post == null && bed != null && p.bed != null && p.bed == bed.asLong()
                && !Absences.away(town.settlement, p) && p.needs.food >= 60 && town.contains(level, bed)
                && Tenancies.roomOf(house, bed) >= 0 && Tenancies.built(level, by, bed);
    }

    /** Only the private market draft changes before the final authority check. An aborted close leaves
     * the saved household, active waiver and pending receipts untouched. Retirements run before accrual. */
    static Runnable stage(MinecraftServer server, Town town, long day, long settled, MarketDay market,
                          Set<UUID> duplicate, Set<UUID> retiring) {
        var old = town.counterEscrow.rents;
        if (old.empty() || old.last >= day || day < 0 || day != settled || !market.local
                || !CountingHouse.local() || SimSetup.annalEnabled() || Settlement.SHUT.test(town.settlement)
                || day != server.overworld().getDayTime() / 24_000L) return () -> {};
        var level = DailyTick.level(server, town.dimension).orElse(null);
        if (level == null) return () -> {};
        var book = old.draft(day);
        retiring.forEach(book::retire);
        var returns = new java.util.HashMap<UUID, Long>();
        var tenants = new java.util.HashMap<String, MarketDay.Resident>();
        for (var resident : market.people) tenants.put(resident.id(), resident);
        for (var by : List.copyOf(book.marks.keySet())) {
            var mark = book.marks.get(by);
            var at = BlockPos.of(mark.at());
            if (!LoadedBlockGrid.ready(level, at)) continue;
            if (!matches(level, mark)) {
                if (mark.held() > 0) returns.put(by, mark.held());
                book.retire(by);
                continue;
            }
            var house = PropertyPerks.scan(level, at);
            if (!house.valid()) continue;
            for (var person : town.settlement.people) {
                var bed = TownRooms.bedOf(level, person);
                var resident = tenants.get("n" + person.id);
                if (resident == null || !resident.fed() || !let(level, town, by, person, bed, house, duplicate)) continue;
                debit(book, market, resident, person.id, by, bed.asLong(), day);
            }
        }
        book.terms.values().removeIf(t -> t.seen() < day);
        book.last = day;
        return town.counterEscrow.release(book, returns);
    }

    static void debit(RentBook book, MarketDay market, MarketDay.Resident resident, UUID who, UUID by, long bed, long day) {
        if (!market.local || !resident.fed() || !resident.id().equals("n" + who)) return;
        Long purse = market.purses.get(resident.id());
        if (purse == null) return;
        long amount = book.observe(who, by, bed, day, purse, market.households.reserve(resident));
        if (amount != 0) market.purses.put(resident.id(), purse - amount);
    }
}
