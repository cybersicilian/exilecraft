package com.cybersicilian.exile_commons.pickpocket;

import com.cybersicilian.exile.rules.pickpocket.PickpocketRules.Mark;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.TownShopGameTest;
import com.cybersicilian.exile_core.pickpocket.Pickpocket;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Pickpocketing a townsperson (#1430): Core takes them for townsfolk and opens their pocket from behind, not from the
 * front; caught, they hold a grudge, a full {@link Relationship.Event#THEFT} or half with the skill's bonus at 99. Core's
 * {@code PickpocketGameTest} checks that a caught lift calls the grudge, with its witnesses reported.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PickpocketGrudgeGameTest {
    private PickpocketGrudgeGameTest() {}

    private static ServerPlayer thief(GameTestHelper h, String name) {
        return FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
    }

    @GameTest(template = "empty")
    public static void aTownspersonIsAMarkFromBehindOnly(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "farmer");
        var e = shop.entity();
        e.setYRot(0);
        e.setYBodyRot(0);
        if (Pickpocket.mark(e) != Mark.TOWNSFOLK) { h.fail("a townsperson should be townsfolk to a thief"); return; }
        ServerPlayer p = thief(h, "pp_town");
        p.setShiftKeyDown(true);
        p.moveTo(e.getX(), e.getY(), e.getZ() + 1.5); // in front: yaw 0 faces +z
        if (Pickpocket.open(p, e)) { h.fail("from the front, the pocket stays shut"); return; }
        p.moveTo(e.getX(), e.getY(), e.getZ() - 1.5);
        if (!Pickpocket.open(p, e)) { h.fail("from behind, the pocket opens"); return; }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void caughtTheyHoldAGrudgeTheBonusSoftens(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "farmer");
        ServerPlayer novice = thief(h, "pp_novice"), master = thief(h, "pp_master");
        PickpocketGrudge.hold(h.getLevel(), shop.entity(), novice, 1.0);
        PickpocketGrudge.hold(h.getLevel(), shop.entity(), master, 0.5);
        int n = shop.person().relationship(novice.getUUID()), m = shop.person().relationship(master.getUUID());
        if (n != Relationship.Event.THEFT.delta) { h.fail("a full grudge is THEFT: " + n); return; }
        if (m >= 0 || m <= n) { h.fail("a softened grudge is less, still a grudge: " + m); return; }
        h.succeed();
    }
}
