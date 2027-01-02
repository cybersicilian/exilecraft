package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The cloning vat's done criteria (#2360): the vat built from its own file forms when its roof is struck with a forming
 * hammer; a swab takes a cow's genome and not a zombie's; with no sample, then no beam, it grows nothing; with the
 * sample set, feed in the barrel and the charge filled (as an Enderic Laser on the port would fill it, through
 * {@code compat/FormedBeams}), the first step takes the clone's feed and the steps bear a calf into the vat, which then
 * waits while it stands there; the plate shows the charge; breaking the roof unforms it, the barrel stands and the
 * sample drops. Steps are run directly, as the clock is the master's. Without the definition, a forming hammer or a
 * feed item the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CloningVatGameTest {
    private CloningVatGameTest() {}

    /**
     * The per-creature strip list (#2611, {@link GenomeStrips}): a bee's sample keeps no flower it remembered, nor the
     * common individual keys (its UUID).
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "cloning_vat")
    public static void aBeesSampleForgetsItsFlower(GameTestHelper h) {
        Bee bee = EntityType.BEE.create(h.getLevel());
        if (bee == null) throw new AssertionError("no bee");
        bee.setSavedFlowerPos(h.absolutePos(new BlockPos(2, 2, 2)));
        ItemStack swab = Genomes.sample(bee);
        CustomData data = swab.get(DataComponents.ENTITY_DATA);
        h.assertTrue(data != null, "the swab holds no sample");
        CompoundTag tag = data.copyTag();
        h.assertTrue("minecraft:bee".equals(tag.getString("id")), "the sample lost what it is: " + tag.getString("id"));
        h.assertFalse(tag.contains("flower_pos") || tag.contains("FlowerPos"), "the sample kept the bee's flower: " + tag.getAllKeys());
        h.assertFalse(tag.contains("UUID"), "the sample kept the bee's UUID");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "cloning_vat", timeoutTicks = 100)
    public static void aVatFormsGrowsACalfAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(CloningVat.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        Optional<Item> feed = BuiltInRegistries.ITEM.getTag(CloningVat.FEED).flatMap(set -> set.stream().findFirst()).map(i -> i.value());
        if (pattern.isEmpty() || hammer.isEmpty() || feed.isEmpty()) {
            ExileCore.LOGGER.warn("Cloning vat GameTest skipped: definition {}, a forming hammer or a feed item missing", CloningVat.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        var player = MockPlayers.join(h, "vat_feeder");
        try {
            build(level, p, controller);
            BlockPos roof = controller.offset(1, 0, 0);
            h.assertTrue(FormService.strike(level, roof, player, hammer.get()) == FormService.Outcome.FORMED, "the vat didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the port");

            Cow cow = EntityType.COW.create(level);
            Zombie zombie = EntityType.ZOMBIE.create(level);
            if (cow == null || zombie == null) throw new AssertionError("no cow or zombie");
            h.assertFalse(Genomes.clonable(zombie), "a monster can't be sampled");
            ItemStack swab = Genomes.sample(cow);
            h.assertTrue(Genomes.genome(swab).isPresent(), "a swab takes a cow's genome");

            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.NO_SAMPLE, "no sample, no growth");
            CloningVat.setSample(master, swab);
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.NO_BEAM, "no beam, no growth");
            h.assertTrue(BeamCharge.fill(master, CloningVat.CHARGE_FE, CloningVat.CHARGE_FE) == CloningVat.CHARGE_FE, "the port holds two steps of charge");
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.NO_FEED, "no feed, no clone");

            IItemHandler barrel = CloningVat.feeder(master, level);
            h.assertTrue(barrel != null && ItemHandlerHelper.insertItemStacked(barrel, new ItemStack(feed.get(), CloningVat.FEED_PER_CLONE + 2), false).isEmpty(), "feed goes in");
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.GREW, "the first step grows");
            h.assertTrue(CloningVat.feedCount(barrel) == 2, "the first step took the clone's feed");
            var first = MachineActivity.state(master.data()).copy();
            h.assertTrue("minecraft:cow".equals(first.getString("species")) && first.getInt("grown") == 1
                    && first.getInt("feed_used") == CloningVat.FEED_PER_CLONE
                    && first.getLong("charge_used") == CloningVat.STEP_FE && !first.contains("genome"),
                    "growth must account for the feed and retain the sample privately");
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(scene.inputs().size() == 1 && scene.inputs().getFirst().sample().is(feed.get())
                    && scene.inputs().getFirst().units() == CloningVat.FEED_PER_CLONE && scene.outputs().isEmpty(),
                    "only the paid feed enters the vat");
            h.assertTrue(BeamCharge.get(master) == CloningVat.CHARGE_FE - CloningVat.STEP_FE, "the step spent its charge");

            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(0).share() > 0f, "the plate shows the charge");

            CloningVat.Step last = CloningVat.Step.GREW;
            for (int i = 1; i < CloningVat.STEPS && last == CloningVat.Step.GREW; i++) {
                BeamCharge.fill(master, CloningVat.STEP_FE, CloningVat.CHARGE_FE);
                last = CloningVat.grow(master, level);
            }
            h.assertTrue(last == CloningVat.Step.BORN, "the last step bears the creature (got " + last + ")");
            BlockPos vat = CloningVat.vat(master).orElseThrow();
            List<Cow> calves = level.getEntitiesOfClass(Cow.class, new AABB(vat).expandTowards(0, 1, 0));
            h.assertTrue(calves.size() == 1 && calves.get(0).isBaby(), "a calf stands in the vat");
            BeamCharge.fill(master, CloningVat.STEP_FE, CloningVat.CHARGE_FE);
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.VAT_FULL, "the vat waits while the calf stands in it");
            var events = MachineActivity.events(master.data(), level.getGameTime());
            h.assertTrue(events.stream().filter(t -> "vat_feed".equals(t.getString("type"))).count() == 1
                    && events.stream().filter(t -> "vat_born".equals(t.getString("type"))).count() == 1
                    && events.stream().filter(t -> "vat_step".equals(t.getString("type"))).count() == CloningVat.STEPS - 1
                    && MachineActivity.state(master.data()).getBoolean("occupied")
                    && MachineActivity.state(master.data()).getLong("charge_used") == 0, "blocked growth repeated payment or birth");
            calves.get(0).discard();

            BlockPos barrelAt = CloningVat.cell(master, CloningVat.FEED_PART).orElseThrow();
            BlockState feeder = level.getBlockState(barrelAt);
            level.destroyBlock(roof, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the roof unforms the vat");
            h.assertTrue(level.getBlockState(barrelAt).equals(feeder), "the feed barrel stands");
            boolean dropped = !level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(6),
                    e -> e.getItem().is(Genomes.SWAB.get())).isEmpty();
            h.assertTrue(dropped, "the sample drops");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
            h.killAllEntitiesOfClass(Cow.class);
        }
    }

    private static boolean isOpen(List<BlockMatcher> ms) {
        for (BlockMatcher m : ms) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return true;
        return false;
    }

    /** The frame from the file; the door's two cells are set as one door, lower then upper. */
    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, state(pattern.keys().get(pattern.controller())));
        List<MultiblockPattern.Cell> cells = pattern.cells(0).stream().sorted((x, y) -> Integer.compare(x.dy(), y.dy())).toList();
        for (MultiblockPattern.Cell c : cells) {
            BlockPos at = controller.offset(c.dx(), c.dy(), c.dz());
            BlockState s = state(pattern.keys().get(c.key()));
            if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && level.getBlockState(at.below()).is(s.getBlock()))
                s = s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
            level.setBlock(at, s, Block.UPDATE_CLIENTS);
        }
    }

    private static BlockState state(List<BlockMatcher> ms) {
        if (isOpen(ms)) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value())).orElse(Blocks.AIR).defaultBlockState();
    }
}
