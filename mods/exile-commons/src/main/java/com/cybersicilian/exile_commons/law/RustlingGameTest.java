package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rustling (#1501): a town's cow led about town is nothing; led off its ground it is a theft the town feels and trains
 * Rustling, once; a cow first leashed out of town is the player's own and never rustled.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RustlingGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private RustlingGameTest() {}

    /**
     * Stands {@code cow} east of {@code town}'s ground, on ground no town holds. Every Commons test founds its town at
     * its own plot, six blocks from the next, and none is ever unfounded, so a fixed step past this town's bounds lands
     * inside a town some test farther along the row founded: a cow leashed there was that town's, not the player's.
     */
    private static void moveOut(ServerLevel level, SettlementData.Town town, Cow cow) {
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos away = town.center.east(TownGround.RADIUS + 16);
        for (int i = 0; i < 512 && data.townAt(level, away).isPresent(); i++) away = away.east(TownGround.RADIUS);
        cow.setPos(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
    }

    @GameTest(template = "empty")
    public static void leadingATownsCowOffItsGroundIsRustling(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), "Pen Test");
        LawData.get(level.getServer()).temper(town.settlement.id, Charter.Temper.FAIR);
        // A town nobody lives in keeps no law, whatever its temper (Law.charter): one resident, so a theft counts.
        town.settlement.people.add(new com.cybersicilian.exile_commons.town.Townsperson(java.util.UUID.randomUUID(), null));
        ServerPlayer p = MockPlayers.join(h, "rustler");
        try {
            Skill rustling = Skill.require("rustling");
            long xp = ExileXp.of(p).xp(rustling);
            Cow towns = h.spawn(EntityType.COW, AT.east(2)), own = h.spawn(EntityType.COW, AT.east(3));
            towns.setNoAi(true);
            own.setNoAi(true);
            moveOut(level, town, own);
            Rustling.leashed(level, own);
            Rustling.leashed(level, towns);
            if (Rustling.townOf(towns).isEmpty() || Rustling.townOf(own).isPresent()) {
                h.fail("a cow leashed in town is the town's; one leashed out of town is the player's: the cow in town is "
                        + Rustling.townOf(towns).map(id -> id.equals(town.settlement.id) ? "this town's" : "another town's").orElse("no town's")
                        + ", the cow out of town (" + own.blockPosition().toShortString() + ") is "
                        + Rustling.townOf(own).map(id -> "a town's: " + SettlementData.get(level.getServer()).town(id)
                                .map(t -> t.settlement.name + " at " + t.center.toShortString()).orElse(id.toString())).orElse("no town's"));
                return;
            }
            double safety = town.settlement.safety;
            if (Rustling.ledOff(level, p, List.of(towns, own)) != 0 || town.settlement.safety != safety) {
                h.fail("leading a town's cow about town, or your own anywhere, is nothing");
                return;
            }
            moveOut(level, town, towns);
            if (Rustling.ledOff(level, p, List.of(towns, own)) != 1 || town.settlement.safety >= safety) {
                h.fail("a town's cow led off its ground is one theft the town feels: safety " + town.settlement.safety);
                return;
            }
            if (Rustling.townOf(towns).isPresent() || Rustling.ledOff(level, p, List.of(towns)) != 0) {
                h.fail("a rustled cow is the rustler's now, rustled once");
                return;
            }
            if (ExileXp.of(p).xp(rustling) <= xp) {
                h.fail("rustling a cow trains Rustling");
                return;
            }
            towns.discard();
            own.discard();
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    /**
     * Rebrand (45) and Stampede (70): shears on a town's cow where it stands make it the rustler's, and leading it
     * off is then nothing; a shot landing by a town's cows scatters them, and the first one led off in that minute
     * is not missed (the town's safety does not move), while the next one is.
     */
    @GameTest(template = "empty")
    public static void aRebrandedCowIsYoursAndAStampedeHidesOne(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), "Brand Test");
        LawData.get(level.getServer()).temper(town.settlement.id, Charter.Temper.FAIR);
        town.settlement.people.add(new com.cybersicilian.exile_commons.town.Townsperson(java.util.UUID.randomUUID(), null));
        ServerPlayer p = MockPlayers.join(h, "brander");
        Cow branded = h.spawn(EntityType.COW, AT.east(2)), first = h.spawn(EntityType.COW, AT.east(3)),
                second = h.spawn(EntityType.COW, AT.east(4));
        String wrong = null;
        try {
            Skill rustling = Skill.require("rustling");
            net.minecraft.world.item.ItemStack shears = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHEARS);
            Rustling.leashed(level, branded);
            Rustling.leashed(level, first);
            Rustling.leashed(level, second);
            if (Rustling.rebrand(p, branded, shears)) wrong = "below Rustling 45 shears mark nothing over";
            MockPlayers.trained(p, p.blockPosition(), rustling, 70);
            if (wrong == null && Rustling.rebrand(p, branded, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHEAT))) {
                wrong = "wheat is no brand";
            }
            if (wrong == null && (!Rustling.rebrand(p, branded, shears) || Rustling.townOf(branded).isPresent())) {
                wrong = "shears on a town's cow at Rustling 45 make it the rustler's";
            }
            double safety = town.settlement.safety;
            moveOut(level, town, branded);
            if (wrong == null && (Rustling.ledOff(level, p, List.of(branded)) != 0 || town.settlement.safety != safety)) {
                wrong = "a rebranded cow led off is nothing";
            }
            net.minecraft.world.phys.Vec3 shot = net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(AT.east(3)));
            if (wrong == null && Rustling.stampede(level, p, shot) < 2) wrong = "a shot by a town's cows scatters them";
            moveOut(level, town, first);
            if (wrong == null && (Rustling.ledOff(level, p, List.of(first)) != 1 || town.settlement.safety != safety)) {
                wrong = "the first cow led off in a stampede is rustled and not missed: safety " + town.settlement.safety;
            }
            moveOut(level, town, second);
            if (wrong == null && (Rustling.ledOff(level, p, List.of(second)) != 1 || town.settlement.safety >= safety)) {
                wrong = "the stampede hides one; the second is a theft the town feels";
            }
        } finally {
            branded.discard();
            first.discard();
            second.discard();
            MockPlayers.leave(p);
        }
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
