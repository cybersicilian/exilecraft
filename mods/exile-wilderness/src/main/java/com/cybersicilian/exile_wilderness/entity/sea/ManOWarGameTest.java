package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class ManOWarGameTest {
    private ManOWarGameTest() {}

    @GameTest(template = "empty")
    public static void threadsStingSwimmers(GameTestHelper h) {
        BlockPos sailPos = new BlockPos(4, 8, 4);
        BlockPos swimmerPos = new BlockPos(4, 4, 4);
        BlockPos dryPos = new BlockPos(4, 6, 4);
        BlockPos belowPos = new BlockPos(4, 1, 4);
        h.setBlock(swimmerPos, Blocks.WATER);
        h.setBlock(belowPos, Blocks.WATER);
        SeaCreature sail = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.MAN_O_WAR).get(), sailPos);
        SeaCreature swimmer = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.CUTTLEFISH).get(), swimmerPos);
        SeaCreature dry = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.CUTTLEFISH).get(), dryPos);
        SeaCreature below = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.CUTTLEFISH).get(), belowPos);
        sail.tickCount = (10 - sail.getId() % 10) % 10;
        SeaVerbs.tick(sail, h.getLevel());
        h.assertTrue(swimmer.hasEffect(MobEffects.POISON), "a native swimmer within the threads is stung");
        h.assertFalse(dry.hasEffect(MobEffects.POISON), "a dry creature is not stung");
        h.assertFalse(below.hasEffect(MobEffects.POISON), "a swimmer below five blocks is not stung");
        h.assertFalse(sail.hasEffect(MobEffects.POISON), "the colony does not sting itself");
        h.succeed();
    }
}
