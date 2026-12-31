package com.cybersicilian.exile_commons.world;

import static com.cybersicilian.exile_commons.world.RoomOffersGameTest.*;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.house.BedBuilders;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.PropertyPerks;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TenancyGameTest {
    private TenancyGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aVisitorIsNotATenantUntilTheyTakeTheRoom(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(0, 90, 0));
        var bed = room(level, origin);
        var inside = origin.offset(3, 1, 3);
        var sign = origin.offset(2, 1, 5);
        level.setBlockAndUpdate(sign, Blocks.OAK_SIGN.defaultBlockState());
        var f = folk(h, inside, "Showing");
        var owner = MockPlayers.trained(MockPlayers.join(h, "tour_host"), inside, Skill.named("property"), 99,
                "property.show_round", "property.rent_holiday", "property.notice");
        var by = Characters.id(owner);
        BedBuilders.get(level).built(level, bed, by);
        var service = new Tenancies();
        try {
            h.assertTrue(service.vacancy(level, by, sign, inside, false), "a vacant house should take a sign");
            h.assertFalse(service.vacancy(level, UUID.randomUUID(), sign, inside, false), "another builder's room");
            h.assertTrue(Tenancies.judge(owner, f.body()), "tour gave no answer in a suitable bedroom");
            h.assertTrue(f.body().bed() == null, "a tour took a bed");
            h.assertFalse(service.act(owner, f.body(), PropertyPerks.Action.WAIVE, true), "a visitor got a waiver");
            RoomOffers.press(owner, f.body());
            h.assertTrue(bed.equals(f.body().bed()), "offer failed");
            h.assertFalse(service.vacancy(level, by, sign, inside, false), "occupied house advertised");
            h.assertFalse(service.act(owner, f.body(), PropertyPerks.Action.MOVE, true), "no destination available");
            h.assertTrue(bed.equals(f.body().bed()), "failed notice released the resident's only home");
            h.assertFalse(service.act(owner, f.body(), PropertyPerks.Action.WAIVE, true), "no rent has been agreed");
            var chest = origin.offset(5, 1, 4);
            level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            f.person().needs.food = 90;
            long day = level.getServer().overworld().getDayTime() / 24_000;
            f.town().finance.day = day;
            h.assertTrue(service.chest(owner, chest, false, true), "local rent chest not marked");
            int before = f.person().relationship(by);
            long purse = Purse.balance(owner);
            h.assertTrue(service.act(owner, f.body(), PropertyPerks.Action.WAIVE, true), "waiver refused");
            int after = f.person().relationship(by);
            var book = f.town().counterEscrow.rents;
            h.assertTrue(after > before && book.through(f.person().id, by) == day + 7, "missing liking or rent waiver");
            h.assertFalse(service.act(owner, f.body(), PropertyPerks.Action.WAIVE, true), "duplicate claim accepted");
            h.assertTrue(Purse.balance(owner) == purse && after == f.person().relationship(by), "duplicate payment or liking");
            h.assertTrue(service.chest(owner, chest, true, true) && service.chest(owner, chest, false, true), "re-mark refused");
            h.assertFalse(service.act(owner, f.body(), PropertyPerks.Action.WAIVE, true), "re-mark renewed relief");
            h.assertTrue(f.person().relationship(by) == after, "re-mark farmed liking");
            h.assertTrue(service.chest(owner, chest, true, true), "could not withdraw the mark");
            h.succeed();
        } finally {
            f.body().discard();
            MockPlayers.leave(owner);
        }
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void noticeSecuresAnotherRoomAndPreservesTheTown(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(0, 110, 0));
        var old = room(level, origin);
        var other = origin.east(10);
        var next = room(level, other);
        var f = folk(h, origin.offset(3, 1, 3), "Notice");
        var owner = MockPlayers.join(h, "move_host");
        var by = Characters.id(owner);
        BedBuilders.get(level).built(level, old, by);
        try {
            standIn(owner, level, origin);
            RoomOffers.press(owner, f.body());
            double standing = f.town().settlement.standing(by);
            int liking = f.person().relationship(by);
            f.town().placedRooms = List.of(new SettlementData.Town.PlacedRoom("bedroom", other.offset(1, 1, 1),
                    other.offset(5, 3, 5), true));
            h.assertTrue(new Tenancies().act(owner, f.body(), PropertyPerks.Action.MOVE, true), "safe transfer failed");
            h.assertTrue(next.equals(f.body().bed()) && f.person().bed == next.asLong() && f.person().housed, "wrong destination");
            h.assertTrue(f.town().settlement.person(f.person().id).isPresent() && f.person().relationship(by) == liking
                    && f.town().settlement.standing(by) == standing,
                    "notice expelled a resident or caused a grudge");
            h.assertTrue(RoomOffers.reserve(level, old), "old ticket not released");
            level.getPoiManager().release(old);
            h.succeed();
        } finally {
            f.body().discard();
            MockPlayers.leave(owner);
        }
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void onlyTheRightReplacementLiftsTheTenantsMood(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(0, 130, 0));
        var bed = room(level, origin);
        var light = origin.offset(5, 1, 1);
        var f = folk(h, origin.offset(3, 1, 3), "Repair");
        var host = MockPlayers.trained(MockPlayers.join(h, "fix_host"), f.body().blockPosition(),
                Skill.named("property"), 99, "property.fix_it");
        BedBuilders.get(level).built(level, bed, Characters.id(host));
        f.person().needs.home = 50;
        var before = f.person().needs.mood();
        RoomOffers.press(host, f.body());
        f.town().placedRooms = List.of(new SettlementData.Town.PlacedRoom("bedroom", origin.offset(1, 1, 1),
                origin.offset(5, 3, 5), false, f.person().id));
        TenantRepairs.breaking(level, light, host);
        var data = TenantRepairs.get(level);
        var saved = data.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        boolean own = saved.getList("lost", 10).stream().anyMatch(t ->
                ((net.minecraft.nbt.CompoundTag)t).getLong("at") == light.asLong());
        TenantRepairs.breaking(level, light, null);
        level.removeBlock(light, false);
        var away = origin.offset(4, 1, 1);
        level.setBlockAndUpdate(away, Blocks.LANTERN.defaultBlockState());
        TenantRepairs.replacing(level, away, host);
        h.runAfterDelay(2, () -> {
            boolean wrong = f.person().needs.mood() != before;
            level.setBlockAndUpdate(light, Blocks.LANTERN.defaultBlockState());
            TenantRepairs.replacing(level, light, host);
            h.runAfterDelay(2, () -> {
                try {
                    h.assertFalse(own || wrong, "self damage or an unrelated light was credited");
                    h.assertTrue(f.person().needs.mood() > before, "repair did not change mood");
                    h.succeed();
                } finally {
                    f.body().discard();
                    MockPlayers.leave(host);
                }
            });
        });
    }

    @GameTest(template = "empty", batch = "perk_verbs", timeoutTicks = 80)
    public static void fourBoardersNeedFourRealBedrooms(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(0, 150, 0));
        var host = MockPlayers.join(h, "four_host");
        var owner = Characters.id(host);
        var f = folk(h, origin.offset(3, 1, 3), "Boarders");
        List<TownspersonEntity> bodies = new ArrayList<>(List.of(f.body()));
        List<BlockPos> beds = new ArrayList<>();
        try {
            standIn(host, level, origin);
            for (int i = 0; i < 4; i++) {
                var bed = room(level, origin.east(i * 6));
                beds.add(bed);
                if (i < 3) BedBuilders.get(level).built(level, bed, owner);
                if (i == 0) continue;
                var door = origin.offset(6 * i, 1, 3);
                var leaf = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
                level.setBlockAndUpdate(door, leaf);
                level.setBlockAndUpdate(door.above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
                var person = new Townsperson(UUID.randomUUID(), null);
                f.town().settlement.people.add(person);
                var body = CommonsRegistries.TOWNSPERSON.get().create(level);
                body.setUUID(person.id);
                body.moveTo(host.position());
                body.setNoAi(true);
                level.addFreshEntity(body);
                bodies.add(body);
            }
            List<UUID> met = new ArrayList<>();
            Tenancies.Housemates introduce = (server, s, ids, commit) -> {
                if (commit) met.addAll(ids);
                return ids.size() == 4 && ids.stream().distinct().count() == 4;
            };
            h.assertFalse(Tenancies.boarding(host, true, introduce), "three rooms housed four");
            h.assertTrue(met.isEmpty() && bodies.stream().allMatch(b -> b.bed() == null), "partial move");
            BedBuilders.get(level).built(level, beds.getLast(), owner);
            h.assertTrue(Tenancies.boarding(host, true, introduce), "four-bedroom invitation failed");
            h.assertTrue(met.size() == 4 && bodies.stream().allMatch(b -> met.contains(b.getUUID()))
                    && bodies.stream().map(TownspersonEntity::bed).distinct().count() == 4
                    && bodies.stream().allMatch(b -> beds.contains(b.bed())), "bad seats or introductions");
            h.succeed();
        } finally {
            bodies.forEach(TownspersonEntity::discard);
            MockPlayers.leave(host);
        }
    }
}
