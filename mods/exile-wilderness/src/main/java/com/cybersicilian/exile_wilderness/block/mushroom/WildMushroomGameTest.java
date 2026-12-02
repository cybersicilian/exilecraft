package com.cybersicilian.exile_wilderness.block.mushroom;

import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.mushroom.Flush;
import com.cybersicilian.exile.rules.mushroom.Species;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Woodland mushrooms (#1776): the flush follows the local season, the print needs a night, the death cap poisons. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class WildMushroomGameTest {
    private WildMushroomGameTest() {
    }

    /** Wet threads flush exactly when the local season is the species' own; every dry look keeps them down. */
    @GameTest(template = "empty")
    public static void mushroomsFlushInTheirLocalSeasonAfterRain(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 2, 1), at = h.absolutePos(rel);
        h.setBlock(rel.below(), Blocks.DIRT);
        Season season = LocalSeasons.at(h.getLevel(), at).season();
        RandomSource random = RandomSource.create(3);
        for (Species s : Species.values()) {
            if (s == Species.OYSTER) h.setBlock(rel.below(), Blocks.OAK_LOG);
            else h.setBlock(rel.below(), Blocks.DIRT);
            BlockState wet = WildMushrooms.block(s).defaultBlockState().setValue(WoodlandMushroomBlock.WET, Flush.SOAKED);
            h.getLevel().setBlockAndUpdate(at, wet);
            boolean fruited = false;
            for (int i = 0; i < 80 && !fruited; i++) {
                BlockState b = h.getLevel().getBlockState(at);
                if (!b.is(WildMushrooms.block(s))) { h.fail(s + " did not survive on its ground"); return; }
                if (b.getValue(WoodlandMushroomBlock.WET) == 0) break;
                b.randomTick(h.getLevel(), at, random);
                fruited = h.getLevel().getBlockState(at).getValue(WoodlandMushroomBlock.FRUITING);
            }
            if (fruited != s.fruitsIn(season)) h.fail(s + " in " + season + ": fruited " + fruited);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aCapPrintsThroughOneNight(GameTestHelper h) {
        BlockState laid = WildMushrooms.SPORE_PAPER.get().defaultBlockState().setValue(SporePaperBlock.CAP, SporePaperBlock.Cap.DEATH_CAP);
        BlockState evening = SporePaperBlock.step(SporePaperBlock.step(laid, false), true);
        if (evening.getValue(SporePaperBlock.STAGE) != 1) h.fail("A night should be noticed");
        else if (SporePaperBlock.step(evening, false).getValue(SporePaperBlock.STAGE) != 2) h.fail("Morning should show the print");
        else if (laid.getValue(SporePaperBlock.STAGE) != 0) h.fail("A cap laid by day has not printed");
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void theDeathCapPoisonsAndTheOthersDoNot(GameTestHelper h) {
        for (Species s : Species.values()) {
            Pig eater = h.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
            WildMushrooms.item(s).finishUsingItem(new ItemStack(WildMushrooms.item(s)), h.getLevel(), eater);
            boolean poisoned = eater.hasEffect(MobEffects.POISON);
            eater.discard();
            if (poisoned != s.deadly()) h.fail(s + " poisoned: " + poisoned);
        }
        h.succeed();
    }
}
