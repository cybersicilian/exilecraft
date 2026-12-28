package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.campfire.SaltPanBlock;
import com.cybersicilian.exile_core.hunt.pelt.SaltRecipe;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Run with -PwithTwilight. Exercises the real ingredient tests, saved clock, mixin and rack handler. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DryingRackClimateGameTest {
    private DryingRackClimateGameTest() {}

    private static BlockPos loft(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) for (int y = 1; y <= 5; y++) for (int z = 0; z <= 4; z++) {
            if (x == 0 || y == 1 || z == 0 || x == 4 || y == 5 || z == 4)
                h.setBlock(new BlockPos(x, y, z), Blocks.OAK_PLANKS);
        }
        return h.absolutePos(new BlockPos(2, 3, 2));
    }

    private static void pans(ServerLevel level, BlockPos at, boolean wet) {
        for (BlockPos p : List.of(at.east().below(), at.west().below())) {
            level.setBlockAndUpdate(p, CampfireRegistry.SALT_PAN.get().defaultBlockState()
                    .setValue(SaltPanBlock.WATER, wet ? 3 : 0).setValue(SaltPanBlock.SALT, 6));
            RoomClimates.panChanged(level, p);
        }
    }

    @GameTest(template = "empty")
    public static void aPanSpreadsHeatAndCold(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = loft(h);
        pans(level, at, false);
        BlockPos support = at.east().below(2);
        level.setBlockAndUpdate(support, Blocks.SNOW_BLOCK.defaultBlockState());
        h.assertTrue(RoomClimates.effectsAt(level, at).control().heat() == -1, "cold pan");
        level.setBlockAndUpdate(support, Blocks.MAGMA_BLOCK.defaultBlockState());
        h.assertTrue(RoomClimates.effectsAt(level, at).control().heat() == 1, "hot pan");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void saltSelectsLeatherAndASecondHangNeedsDryAir(GameTestHelper h) {
        Block rack = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("twilightforest:oak_drying_rack"));
        if (rack == Blocks.AIR) {
            ExileCore.LOGGER.info("DryingRackClimateGameTest: needs -PwithTwilight");
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockPos at = loft(h);
        level.setBlockAndUpdate(at, rack.defaultBlockState());
        pans(level, at, true);
        ItemStack flesh = new ItemStack(Items.ROTTEN_FLESH);
        ItemStack salted = new SaltRecipe(CraftingBookCategory.MISC).assemble(CraftingInput.of(2, 1,
                List.of(flesh, new ItemStack(AlchemyRegistry.ROCK_SALT.get()))), level.registryAccess());
        for (ItemStack input : List.of(flesh, salted)) {
            var matches = DryingRacks.recipes(level).stream().map(r -> r.value())
                    .filter(r -> r.getIngredients().stream().anyMatch(i -> i.test(input))).toList();
            h.assertTrue(matches.size() == 1, "exactly one recipe for " + input);
            ItemStack result = matches.getFirst().getResultItem(level.registryAccess());
            h.assertTrue(input == flesh ? result.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("twilightforest:monster_jerky")))
                    : result.is(Items.LEATHER), "wrong output " + result);
        }
        var slot = DryingRacks.read(level, at).slot();
        h.assertTrue(slot.insertItem(0, salted, false).isEmpty(), "hang salted flesh");
        BlockEntity be = level.getBlockEntity(at);
        CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
        tag.putInt("dry_time", tag.getInt("total_dry_time"));
        be.loadWithComponents(tag, level.registryAccess());
        h.runAfterDelay(4, () -> {
            be.loadWithComponents(be.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            h.assertTrue(DryingRacks.done(level, DryingRacks.read(level, at)), "leather stays ready across reload");
            ItemStack leather = slot.extractItem(0, 1, false);
            h.assertTrue(leather.is(Items.LEATHER), "courier can collect ordinary leather");
            h.assertTrue(slot.insertItem(0, leather, false).isEmpty(), "rehang leather");
            CompoundTag saved = be.saveWithoutMetadata(level.registryAccess());
            saved.putInt("dry_time", 100);
            be.loadWithComponents(saved, level.registryAccess());
        });
        h.runAfterDelay(30, () -> {
            DryingRacks.Rack paused = DryingRacks.read(level, at);
            h.assertTrue(paused.dried() == 100 && paused.rate() == 0 && !DryingRacks.done(level, paused), "wet air pauses");
            pans(level, at, false);
        });
        h.runAfterDelay(60, () -> {
            h.assertTrue(DryingRacks.read(level, at).dried() > 100, "dry air resumes");
            CompoundTag saved = be.saveWithoutMetadata(level.registryAccess());
            saved.putInt("dry_time", saved.getInt("total_dry_time"));
            be.loadWithComponents(saved, level.registryAccess());
        });
        h.runAfterDelay(65, () -> {
            h.assertTrue(slot.extractItem(0, 1, false).is(CampfireRegistry.DRY_LEATHER.get()), "finished dry leather");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void woodMustStayInsideADryLoft(GameTestHelper h) {
        Block rack = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("twilightforest:oak_drying_rack"));
        if (rack == Blocks.AIR) {
            ExileCore.LOGGER.info("woodMustStayInsideADryLoft: requires Twilight Forest");
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockPos at = loft(h);
        level.setBlockAndUpdate(at, rack.defaultBlockState());
        pans(level, at, false);
        var slot = DryingRacks.read(level, at).slot();
        var timber = new ItemStack(Items.SPRUCE_LOG);
        h.assertTrue(slot.insertItem(0, timber, false).isEmpty(), "hang one spruce log");
        h.assertTrue(DryingRacks.read(level, at).rate() > 0, "dry loft starts curing");
        BlockEntity be = level.getBlockEntity(at);
        BlockPos roof = at.above(2);
        level.removeBlock(roof, false);
        h.assertTrue(DryingRacks.read(level, at).rate() == 0, "open roof is no curing room");
        level.setBlockAndUpdate(roof, Blocks.OAK_PLANKS.defaultBlockState());
        pans(level, at, true);
        CompoundTag saved = be.saveWithoutMetadata(level.registryAccess());
        int before = saved.getInt("total_dry_time") - 1;
        saved.putInt("dry_time", before);
        be.loadWithComponents(saved, level.registryAccess());
        h.runAfterDelay(25, () -> {
            var paused = DryingRacks.read(level, at);
            h.assertTrue(paused.dried() == before && "dry_room".equals(paused.pause()), "wet loft holds even the last tick");
            pans(level, at, false);
        });
        h.runAfterDelay(55, () -> {
            be.loadWithComponents(be.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            var ready = DryingRacks.read(level, at);
            h.assertTrue(DryingRacks.done(level, ready), "cured log waits after a reload");
            ItemStack cured = slot.extractItem(0, 1, false);
            h.assertTrue(cured.is(com.cybersicilian.exile_core.lumber.CuredWood.LOG.get().asItem()), "take cured timber");
            h.assertTrue(DryingRacks.recipeFor(level, cured).isEmpty(), "no recuring loop");
            h.succeed();
        });
    }
}
