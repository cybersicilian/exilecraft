package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class VampireSquidGameTest {
    private VampireSquidGameTest() {}

    @GameTest(template = "empty")
    public static void strikeStartsEscapeAndReloadRestoresVisibility(GameTestHelper h) {
        var type = WildEntities.SEA_CREATURES.get(SeaCreature.Kind.VAMPIRE_SQUID).get();
        SeaCreature squid = h.spawn(type, new BlockPos(1, 2, 1));
        SeaVerbs.struck(squid, h.getLevel().damageSources().generic());
        h.assertTrue(squid.flag(SeaCreature.HIDDEN), "damage starts the escape even without an attacker");
        h.assertFalse(squid.isInvisible(), "the cloak is visible before the squid disappears");
        h.assertTrue(squid.cooldown == 100 && squid.target != null, "escape has a destination and duration");
        squid.setInvisible(true);
        CompoundTag saved = squid.saveWithoutId(new CompoundTag());
        SeaCreature restored = type.create(h.getLevel());
        h.assertTrue(restored != null, "the squid can be recreated");
        restored.load(saved);
        h.assertFalse(restored.isInvisible(), "a reload cannot strand the squid invisible");
        h.succeed();
    }
}
