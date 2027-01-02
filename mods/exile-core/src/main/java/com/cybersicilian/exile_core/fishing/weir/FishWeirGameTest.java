package com.cybersicilian.exile_core.fishing.weir;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.world.RunningWater;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The fish weir's done criteria (#2354): the weir built from its own file in water forms when a stake is struck with a
 * forming hammer, the water staying water; one lift with a stand-in roll (a cod and a stick: Tide is not asked, as its
 * tables have their own tests) puts the cod in the basket and leaves the stick in the river; held from the panel it
 * traps nothing; the plate shows the basket; an empty hand on the basket lifts the catch out; breaking a stake unforms
 * it and gives the basket back. Without the definition or any hammer the test passes as skipped.
 *
 * <p>#2598: the stakes are built waterlogged and keep their water formed; the weir's roll carries no rod, so Tide reads
 * it as a trap's (fork change 14); a stand-in drainage plan that calls the place a stream makes the weir's water run.
 * Whether Tide's own tables give a river fish to that roll is a check in play (a weir in a river), not here.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FishWeirGameTest {
    private FishWeirGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fish_weir", timeoutTicks = 100)
    public static void aWeirFormsTrapsAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(FishWeir.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Fish weir GameTest skipped: definition {} or a forming hammer missing", FishWeir.ID);
            h.succeed();
            return;
        }
        FormedBehaviour behaviour = FormBehaviours.of(FishWeir.ID).orElseThrow(() -> new AssertionError("no weir behaviour"));
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos stake = controller.offset(b.minX(), 0, b.minZ());
            // A plain mock Player initializes Parcool's client-only input config on dedicated servers.
            Player player = FakePlayerFactory.get(level,
                    new GameProfile(UUID.randomUUID(), "[WeirSmith]"));
            h.assertTrue(FormService.strike(level, stake, player, hammer.get()) == FormService.Outcome.FORMED, "the weir didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the basket");
            BlockPos water = FishWeir.water(master, level).orElseThrow(() -> new AssertionError("the water cells stay water"));
            h.assertTrue(level.getFluidState(stake).is(Fluids.WATER), "a formed stake keeps the water it stood in");
            h.assertTrue(FishWeir.params(level, water).getOptionalParameter(LootContextParams.TOOL) == null,
                    "the weir rolls with no rod: Tide's trap roll, no bait");
            List<BlockPos> asked = new ArrayList<>();
            RunningWater.Plan was = RunningWater.register((l, at) -> {
                asked.add(at);
                return RunningWater.Answer.RUNNING;
            });
            try {
                h.assertTrue(FishWeir.running(master, level) && asked.contains(controller), "the drainage plan's stream runs at the basket");
            } finally {
                RunningWater.register(was);
            }

            List<ItemStack> roll = List.of(new ItemStack(Items.COD), new ItemStack(Items.STICK));
            MachineSettings.set(master, MachineSettings.RUN, 1);
            h.assertFalse(MachineSettings.running(master), "Hold on the panel lifts the basket: the tick skips its lift");
            MachineSettings.set(master, MachineSettings.RUN, 0);
            var gate = Fittings.port(master, "release").orElseThrow().at();
            level.setBlockAndUpdate(gate, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.OPEN, true));
            int stock = FishWeir.stock(master, level);
            h.assertTrue(FishWeir.cycle(master, level, x -> { throw new AssertionError("gate rolled catch"); }, true, 0) == 0
                    && FishWeir.stock(master, level) == stock, "release charged the river");
            level.removeBlock(gate, false);
            int caught = FishWeir.cycle(master, level, x -> roll, true, 0);
            WeirBasket basket = WeirBasket.read(master.data(), level.registryAccess());
            h.assertTrue(caught == 1 && basket.items() == 1 && basket.stacks().get(0).is(Items.COD), "a lift keeps the cod, not the stick");
            var catchEvents=MachineActivity.events(master.data(),level.getGameTime()).stream()
                    .filter(e -> e.getString("type").equals("weir_catch")).toList();
            h.assertTrue(catchEvents.size()==1 && catchEvents.getFirst().getInt("count")==caught
                    && catchEvents.getFirst().getString("item").equals("minecraft:cod")
                    && catchEvents.getFirst().getLong("from")==MachineActivity.local(master,water).asLong(),
                    "a bypass, a missed roll and the stick must not start a fish");
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(FishWeir.stock(master, level) == stock - caught && scene.legs().size() == 1
                    && scene.legs().getFirst().outward() && scene.legs().getFirst().cargo().sample().is(Items.COD)
                    && scene.legs().getFirst().cargo().units() == caught, "only paid river fish enter the basket");
            h.assertTrue(level.getFluidState(water).is(Fluids.WATER), "the river runs on through the weir");

            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(0).share() > 0f, "the post's plate shows the basket");

            var chute = level.getCapability(Capabilities.ItemHandler.BLOCK, controller, Direction.DOWN);
            h.assertTrue(chute != null && chute.extractItem(0, 1, true).is(Items.COD)
                    && !chute.insertItem(0, new ItemStack(Items.COD), false).isEmpty(), "one-way weir extraction");
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(controller), Direction.UP, controller, false);
            behaviour.use(master, FishWeir.BASKET, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit);
            h.assertTrue(player.getInventory().items.stream().anyMatch(s -> s.is(Items.COD)), "an empty hand lifts the catch out");

            h.assertTrue(chute.extractItem(0, 1, false).isEmpty(), "duplicated the lifted catch");
            var lifts=MachineActivity.events(master.data(),level.getGameTime()).stream()
                    .filter(e -> e.getString("type").equals("weir_lift")).toList();
            h.assertTrue(lifts.size()==1 && lifts.getFirst().getInt("count")==1,"only the hand lifted a fish");
            level.destroyBlock(stake, true);
            h.assertTrue(chute.getSlots() == 0, "a retained basket stayed connected");
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking a stake unforms the weir");
            h.assertFalse(level.getBlockState(controller).isAir(), "the basket comes back");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    /** The weir from the file, each key's first exact block, with a stone bed under it so the water stands. */
    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        MultiblockPattern.Bounds b = pattern.bounds(0);
        for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY() - 1, b.minZ() - 1),
                controller.offset(b.maxX() + 1, b.minY() - 1, b.maxZ() + 1))) level.setBlockAndUpdate(q, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(controller, first(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0)) {
            BlockState s = first(pattern.keys().get(c.key()));
            if (s.hasProperty(BlockStateProperties.WATERLOGGED)) s = s.setValue(BlockStateProperties.WATERLOGGED, true);   // stakes stand in the river
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), s);
        }
    }

    private static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        ResourceLocation id = ResourceLocation.parse(keys.get(0).value());
        return BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.BARREL).defaultBlockState();
    }
}
