package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.names.Fluency;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile.rules.names.TownTongue;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.cue.TalkStages;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.tongue.Tongues;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Town NPCs' tongues by locale, dialects of common, foreign-born townsfolk, and interpreters (#2277):
 * two far-apart towns take distinct home tongues and common shares; understanding of the same line falls with
 * distance and rises with fluency; a foreign-born townsperson speaks their birth tongue to a fluent listener;
 * hiring a bilingual interpreter lifts comprehension to full.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownTonguesGameTest {
    private static final String SAMPLE = "Bring me wheat and timber before the storm reaches the valley.";

    private TownTonguesGameTest() {}

    @GameTest(template = "empty", batch = "town_tongues")
    public static void fathomTownUsesDeepsong(GameTestHelper helper) {
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_wilderness", "fathom"));
        ServerLevel fathom = helper.getLevel().getServer().getLevel(key);
        if (fathom == null) { helper.fail("Fathom dimension is not loaded"); return; }
        SettlementData data = SettlementData.get(fathom.getServer());
        SettlementData.Town town = data.found(fathom, helper.absolutePos(new BlockPos(2, 2, 2)), "Deep Hold");
        try {
            helper.assertTrue(TownTongues.homeTongue(fathom, town).map(Tongue::id).orElse("").equals("deepsong"),
                    "a new Fathom town should speak Deepsong");
            Townsperson resident = new Townsperson(UUID.randomUUID(), null);
            TownTongues.ensurePerson(fathom, town, resident);
            helper.assertTrue(resident.birthTongue.equals("deepsong"), "resident should inherit the town tongue");
            helper.succeed();
        } finally { data.forget(town.settlement.id); }
    }

    @GameTest(template = "empty", batch = "town_tongues")
    public static void comprehensionFallsWithDistanceAndRisesWithFluency(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos spawn = level.getSharedSpawnPos();
        SettlementData.Town near = data.found(level, spawn.offset(120, 0, 120), "Nearham");
        SettlementData.Town far = data.found(level, spawn.offset(7000, 0, 7000), "Fardale");
        TownspersonEntity nearBody = null;
        TownspersonEntity farBody = null;
        try {
            Tongue nearTongue = TownTongues.homeTongue(level, near).orElse(null);
            Tongue farTongue = TownTongues.homeTongue(level, far).orElse(null);
            helper.assertTrue(nearTongue != null && farTongue != null, "both towns should resolve a home tongue");
            double nearShare = TownTongues.commonShare(level, near);
            double farShare = TownTongues.commonShare(level, far);
            helper.assertTrue(nearShare > farShare,
                    "near town commonShare (" + nearShare + ") should exceed far town (" + farShare + ")");

            Townsperson nearP = new Townsperson(UUID.randomUUID(), null);
            nearP.commonFluency = 0.85;
            near.settlement.people.add(nearP);
            nearBody = spawnPerson(level, here, near, nearP);

            Townsperson farP = new Townsperson(UUID.randomUUID(), null);
            farP.commonFluency = 0.85;
            far.settlement.people.add(farP);
            farBody = spawnPerson(level, here, far, farP);

            ServerPlayer listener = FakePlayerFactory.get(level,
                    new GameProfile(UUID.randomUUID(), "tongue_dist_test"));
            double compNear = TownTongues.comprehension(listener, nearBody);
            double compFar = TownTongues.comprehension(listener, farBody);
            helper.assertTrue(compNear > compFar,
                    "comprehension near (" + compNear + ") should exceed far (" + compFar + ")");

            Component before = TalkStages.compose(listener, farBody, Component.literal(SAMPLE));
            listener.getData(Hearing.STUDY).add(farTongue.id(), Fluency.FULL);
            double compAfter = TownTongues.comprehension(listener, farBody);
            Component after = TalkStages.compose(listener, farBody, Component.literal(SAMPLE));
            helper.assertTrue(compAfter > compFar,
                    "comprehension should rise with fluency: before=" + compFar + " after=" + compAfter);
            helper.assertTrue(after.getString().contains(SAMPLE) && !before.getString().contains(SAMPLE),
                    "line should garble before study and read plain at full fluency");
            helper.succeed();
        } finally {
            if (nearBody != null) nearBody.discard();
            if (farBody != null) farBody.discard();
            data.forget(near.settlement.id);
            data.forget(far.settlement.id);
        }
    }

    @GameTest(template = "empty", batch = "town_tongues")
    public static void foreignBornSpeaksBirthTongueAndInterpreterLiftsComprehension(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(2, 2, 2));
        SettlementData.Town town = data.found(level, here.offset(6000, 0, 0), "Crossroads");
        TownspersonEntity migrantBody = null;
        TownspersonEntity elderBody = null;
        TownspersonEntity interpBody = null;
        try {
            List<String> ids = Tongues.all().keySet().stream().sorted().toList();
            helper.assertTrue(ids.size() >= 2, "pack should load at least two tongues");
            town.settlement.homeTongue = ids.get(0);
            String foreignId = ids.get(1);

            Townsperson migrant = new Townsperson(UUID.randomUUID(), null);
            migrant.birthTongue = foreignId;
            migrant.commonFluency = 0.70;
            town.settlement.people.add(migrant);
            migrantBody = spawnPerson(level, here, town, migrant);

            Townsperson elder = new Townsperson(UUID.randomUUID(), null);
            elder.birthTongue = ids.get(0);
            elder.commonFluency = TownTongue.MONOLINGUAL - 0.1;
            town.settlement.people.add(elder);
            elderBody = spawnPerson(level, here, town, elder);

            Townsperson interpreter = new Townsperson(UUID.randomUUID(), null);
            interpreter.birthTongue = ids.get(0);
            interpreter.commonFluency = TownTongue.BILINGUAL + 0.2;
            town.settlement.people.add(interpreter);
            interpBody = spawnPerson(level, here, town, interpreter);

            ServerPlayer listener = FakePlayerFactory.get(level,
                    new GameProfile(UUID.randomUUID(), "tongue_foreign_test"));
            // Fluent in migrant's birth tongue: migrant addresses listener in birth tongue and is understood.
            listener.getData(Hearing.STUDY).add(foreignId, Fluency.FULL);
            Tongue resolved = TownTongues.speakerTongue(level, town, migrant).orElse(null);
            helper.assertTrue(resolved != null && foreignId.equals(resolved.id()),
                    "foreign-born townsperson should keep their birth tongue");
            helper.assertTrue(TownTongue.speaksOwnTongue(Hearing.known(listener, resolved), migrant.commonFluency, true),
                    "foreign-born townsperson should speak birth tongue to fluent listener");
            helper.assertTrue(TownTongues.comprehension(listener, migrantBody) >= 0.99,
                    "fluent listener should fully understand foreign-born townsperson");

            // Monolingual elder in home tongue: low comprehension until bilingual interpreter is hired.
            double elderBefore = TownTongues.comprehension(listener, elderBody);
            helper.assertTrue(elderBefore < 0.5, "elder in unlearned home tongue should be hard to understand");
            helper.assertTrue(TownTongues.option(listener, interpBody).isPresent(),
                    "bilingual townsperson should offer to interpret");
            // Set friendly regard so hiring succeeds without purse setup.
            interpreter.relationships.put(com.cybersicilian.exile_core.character.Characters.id(listener), 30);
            TownTongues.hire(listener, interpBody);
            helper.assertTrue(TownTongues.hasInterpreter(listener, town.settlement.id),
                    "hiring interpreter should activate interpreting for today");
            helper.assertTrue(TownTongues.comprehension(listener, elderBody) >= 0.99,
                    "active interpreter should lift elder comprehension to full");
            TownTongues.clearInterpreter(listener, town.settlement.id);
            helper.succeed();
        } finally {
            if (migrantBody != null) migrantBody.discard();
            if (elderBody != null) elderBody.discard();
            if (interpBody != null) interpBody.discard();
            data.forget(town.settlement.id);
        }
    }

    private static TownspersonEntity spawnPerson(ServerLevel level, BlockPos at, SettlementData.Town town, Townsperson p) {
        TownspersonEntity body = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (body == null) throw new IllegalStateException("Could not create TownspersonEntity");
        body.setUUID(p.id);
        body.setHome(town.center);
        body.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(body);
        return body;
    }
}
