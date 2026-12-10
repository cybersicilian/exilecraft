package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Resonance pool is Iron's mana bar (#284): Mana Crystals grow it, and it fills and spends in whole R. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IronsResonanceGameTest {
    private IronsResonanceGameTest() {}

    private static ServerPlayer player(GameTestHelper helper, String name) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
    }

    @GameTest(template = "empty")
    public static void focusPicksGrowThePool(GameTestHelper helper) {
        ServerPlayer p = player(helper, "exile_resonance_focus");
        IronsResonance.applyFocus(p);
        int base = ResonancePool.capacity(p);
        helper.assertTrue(base > 0, "Iron's gives a base bar, got " + base);
        ExileXp.of(p).progress().restoreAttribute(Attribute.FOCUS, 2);
        IronsResonance.applyFocus(p);
        int per = Attribute.FOCUS.mana + Attribute.FOCUS.resonance;
        helper.assertTrue(ResonancePool.capacity(p) == base + 2 * per, "two picks add " + 2 * per + ", got "
                + (ResonancePool.capacity(p) - base));
        IronsResonance.applyFocus(p);
        helper.assertTrue(ResonancePool.capacity(p) == base + 2 * per, "refreshing doesn't stack the modifier");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void thePoolFillsToCapacityAndSpendsOnlyWhatItHolds(GameTestHelper helper) {
        ServerPlayer p = player(helper, "exile_resonance_spend");
        IronsResonance.applyFocus(p);
        int cap = ResonancePool.capacity(p);
        ResonancePool.spend(p, ResonancePool.amount(p));
        helper.assertTrue(ResonancePool.amount(p) == 0, "emptied, got " + ResonancePool.amount(p));
        helper.assertTrue(ResonancePool.add(p, 30) == 30 && ResonancePool.amount(p) == 30, "30 R in");
        helper.assertTrue(ResonancePool.spend(p, 20) && ResonancePool.amount(p) == 10, "20 R spent leaves 10");
        helper.assertFalse(ResonancePool.spend(p, 11), "can't spend more than it holds");
        helper.assertTrue(ResonancePool.amount(p) == 10, "a refused spend takes nothing");
        int in = ResonancePool.add(p, cap + 100);
        helper.assertTrue(in == cap - 10 && ResonancePool.amount(p) == cap, "fills only to capacity (" + in + " in)");
        helper.succeed();
    }
}
