package com.cybersicilian.exile_tinkers.act0;

import com.cybersicilian.exile_core.gametest.BorderTicks;
import com.cybersicilian.exile_core.pottery.CrucibleBlock;
import com.cybersicilian.exile_core.pottery.CrucibleBlockEntity;
import com.cybersicilian.exile_core.pottery.MouldBlockEntity;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Act 0's first metal (#288): two raw copper melt in a fired crucible on a lit campfire into Tinkers' molten copper,
 * and a fired pick head mould, which matches {@code #c:molten_copper}, takes the pour and casts a copper pick head.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class CopperCastingGameTest {
    private static final BlockPos FIRE = new BlockPos(1, 2, 3);
    private static final BlockPos MOULD = new BlockPos(3, 2, 3);
    private static final ResourceLocation MOLTEN_COPPER = ResourceLocation.parse("tconstruct:molten_copper");

    private CopperCastingGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 1600)
    public static void rawCopperMeltsAndCastsAPickHead(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(id, "cast_" + id.toString().substring(0, 8)));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        h.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        h.setBlock(FIRE.above(), PotteryRegistry.CRUCIBLE.get());
        h.setBlock(MOULD, PotteryRegistry.PICK_HEAD_MOULD.get());
        // Rerun pass 4 (2026-12-14): a charged crucible over a lit fire with a melt share of 0.0 after 1600 ticks. The
        // crucible melts and the mould cools on their own block-entity ticks, and the level gives none past the
        // world border, where the runner's grid lies when Wilderness is on the runtime (BorderTicks).
        BorderTicks.keep(h, FIRE.above(), MOULD);
        CrucibleBlockEntity crucible = h.getBlockEntity(FIRE.above());
        ItemStack ore = new ItemStack(Items.RAW_COPPER, 2);
        crucible.addCharge(p, ore);
        h.assertTrue(ore.isEmpty(), "The crucible took " + (2 - ore.getCount()) + " of 2 raw copper");
        h.succeedWhen(() -> {
            // fuel is not under test: keep the fire lit while the copper melts
            if (!h.getBlockState(FIRE).getValue(CampfireBlock.LIT)) {
                h.setBlock(FIRE, h.getBlockState(FIRE).setValue(CampfireBlock.LIT, true));
            }
            h.assertTrue(MOLTEN_COPPER.equals(crucible.fluid()) && crucible.amount() == 180,
                    "Melted " + crucible.amount() + " mB of " + crucible.fluid() + probe(h, crucible));
            MouldBlockEntity mould = h.getBlockEntity(MOULD);
            if (mould.empty()) {
                // lifted off the fire, the crucible carries its metal as an item component
                ItemStack lifted = new ItemStack(PotteryRegistry.CRUCIBLE.get());
                lifted.set(PotteryRegistry.MOLTEN.get(), crucible.molten());
                h.assertTrue(mould.pour(p, lifted) && !mould.empty(), "The mould refused the copper");
                h.assertTrue(lifted.get(PotteryRegistry.MOLTEN.get()) == null, "The pour left metal in the crucible");
            }
            ItemStack want = TinkersParts.part(ResourceLocation.parse("tconstruct:pick_head"), "tconstruct:copper");
            h.assertTrue(!want.isEmpty() && ItemStack.isSameItemSameComponents(mould.cast(), want),
                    "The mould cast " + mould.cast() + ", not a copper pick head");
        });
    }

    /**
     * Why nothing melted, for the failure message: whether the crucible the test charged is still the one in the world
     * (a neighbouring test may have built over it: the template is one block), what is left of its charge, how far the
     * piece has gone, the block under it and whether that counts as a fire, and the rain that douses an open campfire.
     */
    private static String probe(GameTestHelper h, CrucibleBlockEntity crucible) {
        BlockPos at = h.absolutePos(FIRE.above());
        return " [crucible in the world " + (h.getLevel().getBlockEntity(at) == crucible) + ", removed " + crucible.isRemoved()
                + ", charge " + crucible.charge() + ", melt share " + crucible.meltShare()
                + ", under it " + h.getLevel().getBlockState(at.below())
                + ", heated " + CrucibleBlock.heated(h.getLevel(), at)
                + ", raining " + h.getLevel().isRaining() + ", game time " + h.getLevel().getGameTime()
                + ", past the world border " + BorderTicks.leftOut(h, FIRE.above()) + "]";
    }
}
