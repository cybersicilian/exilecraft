package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.tongue.Tongues;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Townsfolk speaking for themselves (#3321): one of a species born to a tongue mutters in it among their own
 * ({@link Hearing#mutter}), and a town's change of tier is said aloud by whoever stands nearest its hall
 * ({@link TownCrier#tier}), or by nobody when nobody is there.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownSpeechGameTest {
    private TownSpeechGameTest() {}

    private static TownspersonEntity body(ServerLevel level, SettlementData.Town town, Townsperson person, BlockPos at) {
        TownspersonEntity body = CommonsRegistries.TOWNSPERSON.get().create(level);
        body.setUUID(person.id);
        body.setHome(town.center);
        body.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        body.setNoAi(true);
        level.addFreshEntity(body);
        return body;
    }

    @GameTest(template = "empty", batch = "town_speech")
    public static void aTownspersonMuttersInTheTongueTheyWereBornTo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A species the pack gives a starting tongue with lines to mutter (every species but the Adami has one).
        String species = null;
        Tongue tongue = null;
        for (var s : CharacterTable.species().values()) {
            List<Tongue> born = Tongues.born(s.id(), s.culture());
            if (!born.isEmpty() && !born.get(0).mutters().isEmpty()) {
                species = s.id();
                tongue = born.get(0);
                break;
            }
        }
        if (species == null) { helper.fail("no species is born to a tongue with lines to mutter"); return; }
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(2, 2, 2));
        SettlementData.Town town = data.found(level, here, "Mutter Test");
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        town.settlement.people.add(person);
        TownspersonEntity who = body(level, town, person, here);
        ServerPlayer p = MockPlayers.join(helper, "town_mutter");
        try {
            who.setSpecies(species);
            Tongue birth = Tongues.birth(who).orElse(null);
            if (birth == null || !birth.id().equals(tongue.id())) {
                helper.fail("a " + species + " townsperson should speak " + tongue.id() + " among their own, not " + (birth == null ? "nothing" : birth.id()));
                return;
            }
            p.moveTo(who.position().add(1, 0, 0));
            if (!Hearing.mutter(p)) { helper.fail("a townsperson who hasn't noticed the player should mutter"); return; }
            who.setSpecies(null);
            if (Tongues.birth(who).isPresent()) { helper.fail("a townsperson with no species has no birth tongue"); return; }
            helper.succeed();
        } finally {
            who.discard();
            MockPlayers.leave(p);
            data.forget(town.settlement.id);
        }
    }

    @GameTest(template = "empty", batch = "town_speech")
    public static void aTiersChangeIsSaidByWhoeverIsNearTheHall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(2, 2, 2));
        SettlementData.Town town = data.found(level, here, "Crier Test");
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        town.settlement.people.add(person);
        TownspersonEntity who = body(level, town, person, here);
        try {
            if (TownCrier.tier(level, town, Tier.VILLAGE, Tier.VILLAGE)) { helper.fail("no change of tier is nothing to say"); return; }
            if (!TownCrier.tier(level, town, Tier.HAMLET, Tier.VILLAGE)) { helper.fail("growing to a village went unsaid with someone at the hall"); return; }
            if (!TownCrier.tier(level, town, Tier.TOWN, Tier.VILLAGE)) { helper.fail("shrinking to a village went unsaid with someone at the hall"); return; }
            who.discard();
            who.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            helper.runAfterDelay(2, () -> {
                try {
                    // Other tests' townsfolk may stand within reach of this hall, so only the empty case is checked
                    // when the ground really is empty.
                    boolean anyone = !level.getEntitiesOfClass(TownspersonEntity.class,
                            new net.minecraft.world.phys.AABB(town.center).inflate(TownCrier.REACH), TownspersonEntity::isAlive).isEmpty();
                    if (!anyone && TownCrier.tier(level, town, Tier.HAMLET, Tier.VILLAGE)) {
                        helper.fail("nobody was near the hall, yet the change was said");
                        return;
                    }
                    helper.succeed();
                } finally {
                    data.forget(town.settlement.id);
                }
            });
        } catch (RuntimeException e) {
            who.discard();
            data.forget(town.settlement.id);
            throw e;
        }
    }
}
