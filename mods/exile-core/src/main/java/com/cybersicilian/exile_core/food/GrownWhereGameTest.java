package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionData;
import com.cybersicilian.exile_core.pollution.PollutionService;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import com.cybersicilian.exile_core.world.GrowRooms;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Grow clean (#2385): the same ripe potatoes in an open field come out stamped with a toxin load under heavy smog and
 * clean in clean air. The drops are rolled through the crop's loot table, as every harvester does. The level's air map
 * is saved before and put back after. The second test builds the clean greenhouse (#2468): a glass room with an iron
 * door and Create's encased fan in its wall keeps smog's stamp off the crop inside, while the same crop outside, under
 * the same smog, is stamped. It needs Create in the run (the fan is the filter) and passes with a note without it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GrownWhereGameTest {
    private GrownWhereGameTest() {}

    /** Coal smoke with both metals at a tenth each, past the share that carries a full load (#977). */
    private static final Mix COAL = Mix.of(Map.of(Compound.SOOT, 8.0, Compound.MERCURY, 1.0, Compound.ARSENIC, 1.0));

    @GameTest(template = "empty")
    public static void smogTaintsTheOpenFieldsHarvest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 2, 1);
        BlockPos crop = helper.absolutePos(rel);
        helper.setBlock(rel.below(), Blocks.FARMLAND.defaultBlockState());
        BlockState ripe = Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        helper.setBlock(rel, ripe);

        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        Map<Compound, Map<Long, Double>> savedMix = copy(data.mix());
        double heavy = PollutionTable.INSTANCE.effects().heavy() * 2 + 1;
        PollutionService.INSTANCE.addAir(level, crop, heavy, COAL);
        Toxins.Load smog = load(Block.getDrops(ripe, level, crop, null));
        long here = ChunkPos.asLong(crop.getX() >> 4, crop.getZ() >> 4);
        Map<Long, Double> clear = new HashMap<>(saved);
        clear.remove(here);
        data.set(clear);
        data.setMix(savedMix);
        Toxins.Load clean = load(Block.getDrops(ripe, level, crop, null));
        // #2469: a chunk polluted only by a mercury source stamps mercury and no arsenic.
        data.setMix(Map.of());
        PollutionService.INSTANCE.addAir(level, crop, heavy, Mix.of(Map.of(Compound.MERCURY, 1.0)));
        Toxins.Load mercury = load(Block.getDrops(ripe, level, crop, null));
        // Wood smoke carries no metal: heavy, but nothing stamped.
        data.set(clear);
        data.setMix(Map.of());
        PollutionService.INSTANCE.addAir(level, crop, heavy, Mix.DEFAULT);
        Toxins.Load wood = load(Block.getDrops(ripe, level, crop, null));
        data.set(saved);
        data.setMix(savedMix);
        helper.setBlock(rel, Blocks.AIR.defaultBlockState());
        helper.setBlock(rel.below(), Blocks.AIR.defaultBlockState());

        if (smog.clean()) {
            helper.fail("Potatoes harvested under heavy smog carried no toxin load");
            return;
        }
        if (!clean.clean()) {
            helper.fail("Potatoes harvested in clean air carried " + clean);
            return;
        }
        if (mercury.mercury() == 0 || mercury.arsenic() != 0) {
            helper.fail("A chunk polluted only by mercury stamped " + mercury + ", not mercury alone");
            return;
        }
        if (!wood.clean()) {
            helper.fail("Wood smoke, which carries no metal, stamped " + wood);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSealedFilteredGreenhouseGrowsClean(GameTestHelper helper) {
        Block fan = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "encased_fan"));
        if (fan == Blocks.AIR) {
            ExileCore.LOGGER.info("GrownWhereGameTest: no encased fan without Create; the greenhouse case is skipped");
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        // A glass shell from (1,1,1) to (6,5,6): a 4x3x4 room (48 open blocks, one filter's worth).
        for (int x = 1; x <= 6; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 6; z++) {
            boolean shell = x == 1 || x == 6 || y == 1 || y == 5 || z == 1 || z == 6;
            helper.setBlock(new BlockPos(x, y, z), shell ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        helper.setBlock(new BlockPos(1, 2, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(new BlockPos(1, 3, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        helper.setBlock(new BlockPos(6, 3, 4), fan.defaultBlockState());
        BlockState ripe = Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        BlockPos inRel = new BlockPos(3, 2, 3), outRel = new BlockPos(9, 2, 3);
        for (BlockPos rel : List.of(inRel, outRel)) {
            helper.setBlock(rel.below(), Blocks.FARMLAND.defaultBlockState());
            helper.setBlock(rel, ripe);
        }
        BlockPos in = helper.absolutePos(inRel), out = helper.absolutePos(outRel);

        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        Map<Compound, Map<Long, Double>> savedMix = copy(data.mix());
        double heavy = PollutionTable.INSTANCE.effects().heavy() * 2 + 1;
        PollutionService.INSTANCE.addAir(level, in, heavy, COAL);
        if (ChunkPos.asLong(in.getX() >> 4, in.getZ() >> 4) != ChunkPos.asLong(out.getX() >> 4, out.getZ() >> 4)) {
            PollutionService.INSTANCE.addAir(level, out, heavy, COAL);
        }
        boolean clean = GrowRooms.cleanAir(level, in);
        Toxins.Load inside = load(Block.getDrops(ripe, level, in, null));
        Toxins.Load outside = load(Block.getDrops(ripe, level, out, null));
        data.set(saved);
        data.setMix(savedMix);

        if (!clean) {
            helper.fail("The glass room with an iron door and an encased fan isn't a clean greenhouse: " + GrowRooms.judge(level, in, GrowRoom.CLEAN_AIR));
            return;
        }
        if (!inside.clean()) {
            helper.fail("Potatoes from the sealed, filtered greenhouse carried " + inside);
            return;
        }
        if (outside.clean()) {
            helper.fail("Potatoes outside the greenhouse, under the same smog, carried no toxin load");
            return;
        }
        helper.succeed();
    }

    /** A deep copy of the compound maps, so a test can put the level's air back as it was. */
    private static Map<Compound, Map<Long, Double>> copy(Map<Compound, Map<Long, Double>> mix) {
        Map<Compound, Map<Long, Double>> out = new EnumMap<>(Compound.class);
        mix.forEach((c, m) -> out.put(c, new HashMap<>(m)));
        return out;
    }

    /** The worst load on any potato dropped; none when no potato drops or none carries one. */
    private static Toxins.Load load(List<ItemStack> drops) {
        Toxins.Load worst = Toxins.Load.NONE;
        for (ItemStack s : drops) if (s.is(Items.POTATO)) worst = Toxins.Load.worse(worst, GrownWhere.load(s));
        return worst;
    }
}
