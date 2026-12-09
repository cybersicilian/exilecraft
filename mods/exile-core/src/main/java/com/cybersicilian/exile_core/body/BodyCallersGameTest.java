package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.HitLocator;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.StarvingEvent;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #80's done-criterion in a dev world with First Aid loaded: starving hurts the torso alone, and a healing flask heals
 * the most hurt part it treats (head or torso), never a limb. A fake player stands in, as in
 * {@code survey/MovementAndSicknessGameTest}. Without First Aid there is no part health and both pass at once.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BodyCallersGameTest {
    private BodyCallersGameTest() {}

    private static ServerPlayer player(GameTestHelper helper, String name) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }

    /** True (and the test done) when there is no part health: fine without First Aid, a failure with it. */
    private static boolean noBody(GameTestHelper helper, BodyHealth body) {
        if (body != null) return false;
        helper.assertFalse(ModList.get().isLoaded("firstaid"), "First Aid is loaded but the player has no part health");
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void starvingHurtsTheTorso(GameTestHelper helper) {
        ServerPlayer p = player(helper, "exile_test_80_starve");
        BodyHealth before = ExileBody.health(p);
        if (noBody(helper, before)) return;
        StarvingEvent starving = NeoForge.EVENT_BUS.post(new StarvingEvent(p, 2f, 60));
        helper.assertTrue(starving.isCanceled(), "the body takes starving over");
        BodyHealth after = ExileBody.health(p);
        helper.assertTrue(after.health(BodyPart.TORSO) < before.health(BodyPart.TORSO), "starving hurts the torso");
        for (BodyPart part : BodyPart.values()) {
            if (part == BodyPart.TORSO) continue;
            helper.assertTrue(after.health(part) == before.health(part), "starving leaves the " + part + " alone");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFlaskHealsTheHeadOrTorso(GameTestHelper helper) {
        ServerPlayer p = player(helper, "exile_test_80_flask");
        if (noBody(helper, ExileBody.health(p))) return;
        ExileBody.hurt(p, BodyPart.HEAD, 2f, HitLocator.Kind.DIRECTIONAL);
        ExileBody.hurt(p, BodyPart.LEFT_ARM, 2f, HitLocator.Kind.DIRECTIONAL);
        BodyHealth hurt = ExileBody.health(p);
        helper.assertTrue(hurt.health(BodyPart.HEAD) < hurt.max(BodyPart.HEAD), "the head was hurt");

        helper.assertTrue(ExileBody.flask(p, 2), "a flask goes through the body when First Aid is loaded");
        BodyHealth healed = ExileBody.health(p);
        helper.assertTrue(healed.health(BodyPart.HEAD) > hurt.health(BodyPart.HEAD), "the flask heals the hurt head");
        helper.assertTrue(healed.health(BodyPart.LEFT_ARM) == hurt.health(BodyPart.LEFT_ARM),
                "a flask leaves a hurt arm to splints and bandages");
        helper.succeed();
    }
}
