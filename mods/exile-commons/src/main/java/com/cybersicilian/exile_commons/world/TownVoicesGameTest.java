package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.names.Fluency;
import com.cybersicilian.exile.rules.names.TownTongue;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.cue.TalkStages;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.tongue.Tongues;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
 * Per-townsperson voices (#2278): 20 townsfolk across two towns with distinct home tongues deliver 20 distinct
 * greetings for the exact same base situation, carrying idioms and home-tongue code-switches while keeping the
 * core matter intact once understood.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownVoicesGameTest {
    private static final String BASE_MATTER = "The mill needs grain before dusk.";
    private static final String[] JOBS = {"farmer", "blacksmith", "scribe", "baker", "carpenter",
            "miller", "weaver", "guard", "merchant", "tanner"};

    private TownVoicesGameTest() {}

    @GameTest(template = "empty", batch = "town_voices")
    public static void twentyTownsfolkFromTwoTownsProduceTwentyDistinctGreetings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(2, 2, 2));
        SettlementData.Town townA = data.found(level, here.offset(100, 0, 100), "Oakford");
        SettlementData.Town townB = data.found(level, here.offset(4500, 0, 4500), "Saltmere");
        List<TownspersonEntity> spawned = new ArrayList<>();
        try {
            List<String> tongues = Tongues.all().keySet().stream().sorted().toList();
            helper.assertTrue(tongues.size() >= 2, "pack should load at least two tongues");
            townA.settlement.homeTongue = tongues.get(0);
            townB.settlement.homeTongue = tongues.get(1);

            ServerPlayer listener = FakePlayerFactory.get(level,
                    new GameProfile(UUID.randomUUID(), "town_voices_test"));
            // Fluent in both tongues so we verify the composed voices & intact matter directly.
            listener.getData(Hearing.STUDY).add(tongues.get(0), Fluency.FULL);
            listener.getData(Hearing.STUDY).add(tongues.get(1), Fluency.FULL);

            Set<String> greetings = new HashSet<>();
            for (int i = 0; i < 20; i++) {
                SettlementData.Town town = i < 10 ? townA : townB;
                Townsperson p = new Townsperson(new UUID(0x2278A000L + i * 7919L, 0xBEEF0000L + i * 104729L), null);
                p.profession = JOBS[i % JOBS.length];
                p.birthTongue = town.settlement.homeTongue;
                p.commonFluency = TownTongue.BILINGUAL + 0.15;
                town.settlement.people.add(p);

                TownspersonEntity body = CommonsRegistries.TOWNSPERSON.get().create(level);
                helper.assertTrue(body != null, "could not create TownspersonEntity");
                body.setUUID(p.id);
                body.setHome(town.center);
                body.moveTo(here.getX() + 0.5, here.getY(), here.getZ() + 0.5, 0F, 0F);
                level.addFreshEntity(body);
                spawned.add(body);

                String heard = TalkStages.compose(listener, body, Component.literal(BASE_MATTER)).getString();
                helper.assertTrue(heard.contains(BASE_MATTER),
                        "matter should stay plain once understood: " + heard);
                greetings.add(heard);
            }
            helper.assertTrue(greetings.size() == 20,
                    "expected 20 distinct greetings from 20 townsfolk across two towns, got " + greetings.size());
            helper.succeed();
        } finally {
            for (TownspersonEntity e : spawned) e.discard();
            data.forget(townA.settlement.id);
            data.forget(townB.settlement.id);
        }
    }
}
