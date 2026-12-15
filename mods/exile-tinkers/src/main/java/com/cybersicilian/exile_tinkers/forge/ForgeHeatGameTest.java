package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile_core.pottery.KilnHatchBlock;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.smelting.BlastFurnaceBlockEntity;
import com.cybersicilian.exile_core.smelting.SmeltingRegistry;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #416: forging reads heat through Exile Core's {@code Heat.at} first. A steel ingot heats over a lit Kiln Hatch
 * (Fire) and a white-hot Blast Furnace hearth (Hot); an unlit hatch, a hearth below Fire and the retired vanilla
 * furnaces give nothing; a lit campfire still heats through its {@code heat_sources.json} row.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ForgeHeatGameTest {
    private ForgeHeatGameTest() {
    }

    @GameTest(template = "empty")
    public static void kilnHatchAndHearthHeatSteel(GameTestHelper helper) {
        BlockState hatch = PotteryRegistry.KILN_HATCH.get().defaultBlockState();
        BlockState hearth = SmeltingRegistry.BLAST_FURNACE.get().defaultBlockState();
        expect(helper, new BlockPos(0, 1, 0), hatch.setValue(KilnHatchBlock.LIT, true), Optional.of(HeatLevel.FIRE));
        expect(helper, new BlockPos(1, 1, 0), hatch, Optional.empty());
        expect(helper, new BlockPos(2, 1, 0), hearth, Optional.of(HeatLevel.HOT), 1500);
        // Heat 2 (1000 °C and up) but short of Fire's 1100 °C: no heat yet.
        expect(helper, new BlockPos(0, 1, 2), hearth, Optional.empty(), 1050);
        BlockState lit = Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true);
        expect(helper, new BlockPos(1, 1, 2), lit, Optional.empty());
        expect(helper, new BlockPos(2, 1, 2), Blocks.BLAST_FURNACE.defaultBlockState()
                .setValue(BlockStateProperties.LIT, true), Optional.empty());
        expect(helper, new BlockPos(3, 1, 2), Blocks.CAMPFIRE.defaultBlockState(), Optional.of(HeatLevel.FIRE));
        helper.succeed();
    }

    /**
     * #2851: a glowing piece (550 °C and up) burns a hand that holds it without tongs in the other; tongs hold it
     * safely, and a cold or merely warm piece burns nobody.
     */
    @GameTest(template = "empty")
    public static void hotMetalBurnsABareHandNotTongs(GameTestHelper helper) {
        long now = helper.getLevel().getGameTime();
        ItemStack tongs = new ItemStack(Forge.TONGS.get());
        if (!Tongs.holds(tongs)) {
            helper.fail("exile_tinkers:tongs is not in #exile_tinkers:forging/tongs");
        }
        ItemStack glowing = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:steel_ingot")));
        Heat.set(glowing, 900, now, 0);
        if (!Tongs.burns(glowing, ItemStack.EMPTY, now)) {
            helper.fail("a 900 °C ingot did not burn a bare hand");
        }
        if (!Tongs.burns(glowing, new ItemStack(net.minecraft.world.item.Items.STICK), now)) {
            helper.fail("a stick in the other hand held a 900 °C ingot safely");
        }
        if (Tongs.burns(glowing, tongs, now)) {
            helper.fail("a 900 °C ingot burned a hand with tongs in the other");
        }
        ItemStack warm = glowing.copy();
        Heat.set(warm, WorkpieceBlock.GLOW_AT - 100, now, 0);
        if (Tongs.burns(warm, ItemStack.EMPTY, now)) {
            helper.fail("an ingot below glowing heat burned a bare hand");
        }
        if (Tongs.burns(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT), ItemStack.EMPTY, now)) {
            helper.fail("a cold ingot burned a bare hand");
        }
        if (Tongs.burns(tongs, ItemStack.EMPTY, now)) {
            helper.fail("the tongs themselves burned a bare hand");
        }
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, BlockPos at, BlockState state, Optional<HeatLevel> heat) {
        expect(helper, at, state, heat, -1);
    }

    /** Places {@code state} (a hearth at {@code celsius} when not negative) and holds steel over it. */
    private static void expect(GameTestHelper helper, BlockPos at, BlockState state, Optional<HeatLevel> heat,
                               double celsius) {
        helper.setBlock(at, state);
        BlockPos pos = helper.absolutePos(at);
        ServerLevel level = helper.getLevel();
        if (celsius >= 0 && level.getBlockEntity(pos) instanceof BlastFurnaceBlockEntity be) {
            CompoundTag tag = new CompoundTag();
            tag.putDouble("celsius", celsius);
            be.loadCustomOnly(tag, level.registryAccess());
        }
        Optional<HeatLevel> got = ForgeTable.heatAt(level, pos);
        if (!got.equals(heat)) {
            helper.fail(state + " gave " + got + ", expected " + heat);
        }
        long now = level.getGameTime();
        ItemStack steel = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:steel_ingot")));
        double temp = got.map(h -> ForgeEvents.heat(steel, h.celsius(), 200, now, 0)).orElse(Heat.of(steel, now));
        double workTemp = ForgeTable.metalFor(steel).orElseThrow().workTemp();
        if (heat.isPresent() != temp >= workTemp) {
            helper.fail("steel over " + state + " reached " + (int) temp + " °C");
        }
    }
}
