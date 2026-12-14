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

    private static void moveOut(SettlementData.Town town, Cow cow) {
        BlockPos away = town.center.east(TownGround.RADIUS + 16);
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
            moveOut(town, own);
            Rustling.leashed(level, own);
            Rustling.leashed(level, towns);
            if (Rustling.townOf(towns).isEmpty() || Rustling.townOf(own).isPresent()) {
                h.fail("a cow leashed in town is the town's; one leashed out of town is the player's");
                return;
            }
            double safety = town.settlement.safety;
            if (Rustling.ledOff(level, p, List.of(towns, own)) != 0 || town.settlement.safety != safety) {
                h.fail("leading a town's cow about town, or your own anywhere, is nothing");
                return;
            }
            moveOut(town, towns);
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
}
