package com.cybersicilian.exile_core.food.silo;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The grain silo's done criteria (#2355): the smallest tower built from its own file forms when its footing is struck
 * with a forming hammer; wheat poured at the hatch is held and an iron ingot is refused; the plate over the chute shows
 * the fill; an empty hand at the chute draws a stack; breaking a wall unforms it, gives the frame back and drops the
 * grain still held. The seal is checked on the store directly: grain stamped two days old comes out two days old
 * however long it stood. Hoppers and funnels use the hatch's and chute's item faces by the same rules (#2597).
 * Without the definition or any hammer the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GrainSiloGameTest {
    private GrainSiloGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "grain_silo", timeoutTicks = 100)
    public static void aSiloFormsHoldsAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ResourceLocation id = GrainSilo.id(GrainSilo.HEIGHTS[0]);
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Grain silo GameTest skipped: definition {} or a forming hammer missing", id);
            h.succeed();
            return;
        }
        FormedBehaviour behaviour = FormBehaviours.of(id).orElseThrow(() -> new AssertionError("no silo behaviour"));
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos footing = controller.offset(0, b.minY(), b.minZ() + 2);
            var before = new java.util.HashMap<BlockPos,BlockState>();
            for (var c : p.cells(0)) {
                var pos = controller.offset(c.dx(), c.dy(), c.dz());
                before.put(pos, level.getBlockState(pos));
            }
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, footing, player, hammer.get()) == FormService.Outcome.FORMED, "the tower didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the chute");

            FormLayout.PartCell hatchCell = master.layout().cellsOf(GrainSilo.HATCH).get(0);
            BlockPos hatch = master.worldPos(hatchCell);
            BlockHitResult top = new BlockHitResult(Vec3.atCenterOf(hatch), Direction.UP, hatch, false);
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 4);
            behaviour.use(master, GrainSilo.HATCH, player, InteractionHand.MAIN_HAND, iron, top);
            h.assertTrue(iron.getCount() == 4, "the hatch takes no iron");
            int stackSize = new ItemStack(Items.WHEAT).getMaxStackSize();
            ItemStack wheat = new ItemStack(Items.WHEAT, stackSize);
            behaviour.use(master, GrainSilo.HATCH, player, InteractionHand.MAIN_HAND, wheat, top);
            behaviour.use(master, GrainSilo.HATCH, player, InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 40), top);
            var oldGrain = master.data().getCompound(SiloStore.TAG).copy();
            var oldMoves = MachineActivity.events(master.data(), level.getGameTime()).size();
            int cap = GrainSilo.capacity(master);
            h.assertTrue(MachineActivity.state(master.data()).getInt("capacity") == cap, "current fitted limit");
            h.assertTrue(GrainSilo.sight(master, 1) && !GrainSilo.sight(master, 1), "changed limit reports once");
            h.assertTrue(oldGrain.equals(master.data().getCompound(SiloStore.TAG))
                    && oldMoves == MachineActivity.events(master.data(), level.getGameTime()).size(),
                    "a smaller sight maximum cannot trim paid grain or replay a transfer");
            GrainSilo.sight(master, cap);
            h.assertTrue(wheat.isEmpty(), "a stack of wheat pours in at the hatch");
            h.assertTrue(SiloStore.read(master.data(), level.registryAccess()).count() == stackSize + 40, "the silo holds what was poured");

            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(0).share() > 0f, "the plate over the chute shows the fill");

            MachineSettings.set(master, MachineSettings.TRANSFER, MachineSettings.powered(master) ? 2 : 1);
            BlockHitResult front = new BlockHitResult(Vec3.atCenterOf(controller), Direction.SOUTH, controller, false);
            behaviour.use(master, GrainSilo.CHUTE, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, front);
            h.assertTrue(player.getInventory().items.stream().anyMatch(s -> s.is(Items.WHEAT) && s.getCount() == stackSize),
                    "an empty hand at the chute draws a stack");
            h.assertTrue(SiloStore.read(master.data(), level.registryAccess()).count() == 40, "the stack drawn leaves the silo");

            // #2597: the item faces a hopper, chute or funnel uses (vanilla's hopper reaches them through this capability)
            IItemHandler intake = level.getCapability(Capabilities.ItemHandler.BLOCK, hatch, Direction.UP);
            IItemHandler spout = level.getCapability(Capabilities.ItemHandler.BLOCK, controller, Direction.SOUTH);
            h.assertTrue(intake != null && spout != null, "the hatch and the chute have item faces");
            h.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, wallOf(controller), Direction.WEST) == null,
                    "a plain wall has none");
            h.assertTrue(intake.insertItem(0, new ItemStack(Items.IRON_INGOT), false).getCount() == 1, "a hopper can't pour iron in");
            for (boolean simulate : new boolean[]{true, false}) {
                var offered = new ItemStack(Items.WHEAT, 16);
                h.assertTrue(intake.insertItem(0, offered, simulate).getCount() == 16 && offered.getCount() == 16,
                        "a stopped hatch refuses the entire stack");
                h.assertTrue(spout.extractItem(0, 16, simulate).isEmpty(), "a stopped chute offers no grain");
            }
            h.assertTrue(SiloStore.read(master.data(), level.registryAccess()).count() == 40,
                    "neither a hand nor a cached hopper can lose grain to stopped automation");
            MachineSettings.set(master, MachineSettings.TRANSFER, 0);
            h.assertTrue(intake.insertItem(0, new ItemStack(Items.WHEAT, 16), true).isEmpty()
                    && SiloStore.read(master.data(), level.registryAccess()).count() == 40, "a simulated pour changes nothing");
            h.assertTrue(intake.insertItem(0, new ItemStack(Items.WHEAT, 16), false).isEmpty(), "a hopper fills the hatch");
            h.assertTrue(spout.extractItem(0, 64, true).getCount() == 56, "the chute offers what is held, a stack at most");
            h.assertTrue(intake.extractItem(0, 1, false).isEmpty(), "nothing comes out of the hatch");
            h.assertTrue(spout.insertItem(0, new ItemStack(Items.WHEAT), false).getCount() == 1, "nothing goes in at the chute");
            ItemStack funnelled = spout.extractItem(0, 16, false);
            var transfers=MachineActivity.events(master.data(),level.getGameTime());
            var movement=transfers.getLast();
            h.assertTrue(movement.getString("type").equals("silo_out") && movement.getInt("count")==16
                    && movement.getLong("value")==40 && movement.getString("item").equals("minecraft:wheat"),
                    "the real chute withdrawal has to keep the post-action amount and grain");
            h.assertTrue(transfers.stream().filter(e -> e.getString("type").equals("silo_in")
                    && e.getLong("value")==56 && e.getInt("count")==16).count()==1,"only the actual 16 wheat entered");
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(scene.outputs().size() == 1 && scene.outputs().getFirst().units() == 16
                    && scene.outputs().getFirst().sample().is(Items.WHEAT), "only the actual drawn grain leaves the chute");
            h.assertTrue(funnelled.is(Items.WHEAT) && funnelled.getCount() == 16, "a funnel draws from the chute");
            h.assertTrue(SiloStore.read(master.data(), level.registryAccess()).count() == 40, "and the silo counts it out");

            BlockPos wall = controller.offset(-1, 0, 0);
            level.destroyBlock(wall, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking a wall unforms the silo");
            h.assertTrue(!before.get(hatch).isAir() && level.getBlockState(hatch).equals(before.get(hatch)),
                    "the installed hatch comes back exactly as built");
            List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(3));
            int spilled = dropped.stream().filter(e -> e.getItem().is(Items.WHEAT)).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(spilled == 40, "the grain still held drops at the chute");

            SiloStore store = new SiloStore();
            ItemStack stamped = new ItemStack(Items.WHEAT, 8);
            stamped.set(ExileFood.STAMP.get(), FoodStamp.of(8, 0, 0, new Spoilage.Shelf(4, 20, true)));
            store.pour(stamped, 512, 10);
            ItemStack out = store.take(8, 40);
            FoodStamp left = out.get(ExileFood.STAMP.get());
            h.assertTrue(left != null && left.batchDay() == 38, "thirty days in the silo age the grain not a day");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY(), b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    /** A wall cell beside the chute: formed, but no hatch or chute. */
    static BlockPos wallOf(BlockPos controller) { return controller.offset(-1, 0, 0); }

    /** The tower from the file: each key's first exact block, air where the key takes air or anything. */
    static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, first(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), first(pattern.keys().get(c.key())));
    }

    static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(keys.get(0).value())).defaultBlockState();
    }
}
