package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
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
import net.minecraft.util.Unit;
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
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The curing chamber's done criteria (#2374): the room built from its own file forms when a wall is struck with a
 * forming hammer; a salted cut hangs on a chain (an unsalted one doesn't); three cellar days cure it and it comes down
 * Cured; breaking a wall unforms it, gives the chain back and drops the cut still hanging. The days are given to the
 * chamber directly ({@link CuringChamber#advance}), as the room read is the larder's and has its own tests. Without
 * the definition or any hammer the test passes as skipped. The panel (#2582): the plate by the door shows the hooks
 * filled, and set to take cured cuts only, an empty hand leaves an uncured cut hanging.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CuringChamberGameTest {
    private CuringChamberGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "curing_chamber", timeoutTicks = 100)
    public static void aChamberFormsCuresAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(CuringChamber.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Curing chamber GameTest skipped: definition {} or a forming hammer missing", CuringChamber.ID);
            h.succeed();
            return;
        }
        FormedBehaviour behaviour = FormBehaviours.of(CuringChamber.ID).orElseThrow(() -> new AssertionError("no chamber behaviour"));
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos wall = controller.offset(b.minX(), b.minY(), b.minZ());
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, wall, player, hammer.get()) == FormService.Outcome.FORMED, "the room didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the ridge beam");

            FormLayout.PartCell first = master.layout().cellsOf(CuringChamber.HOOKS).get(0);
            BlockPos chain = master.worldPos(first);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(chain), Direction.DOWN, chain, false);
            ItemStack raw = new ItemStack(Items.BEEF, 2);
            behaviour.use(master, CuringChamber.HOOKS, player, InteractionHand.MAIN_HAND, raw, hit);
            h.assertTrue(raw.getCount() == 2, "an unsalted cut doesn't hang");

            ItemStack salted = new ItemStack(Items.BEEF, 2);
            salted.set(Pelts.SALTED.get(), Unit.INSTANCE);
            behaviour.use(master, CuringChamber.HOOKS, player, InteractionHand.MAIN_HAND, salted, hit);
            behaviour.use(master, CuringChamber.HOOKS, player, InteractionHand.MAIN_HAND, salted, hit);
            h.assertTrue(salted.isEmpty(), "two salted cuts hang on one chain");
            var hooks=MachineActivity.events(master.data(),level.getGameTime()).stream()
                    .filter(e -> e.getString("type").equals("hook_in")).toList();
            h.assertTrue(hooks.size()==2 && hooks.get(0).getInt("slot")==0 && hooks.get(1).getInt("slot")==1
                    && hooks.stream().allMatch(e -> e.getLong("to")==MachineActivity.local(master,chain).asLong()),
                    "accepted cuts need distinct hooks on this chain");
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(scene.legs().size() == 1 && !scene.legs().getFirst().outward()
                    && scene.legs().getFirst().offset().equals(chain.subtract(controller))
                    && scene.inputs().getFirst().sample().has(Pelts.SALTED.get()), "salted cut reaches this chain");

            // Two lofts emptied in sequence and saved between removals. No world drops or extra live hooks.
            var storage = new net.minecraft.nbt.CompoundTag();
            var lo = new BlockPos(0,2,0);
            var hi = new BlockPos(0,5,0);
            var registry = level.registryAccess();
            var held = new ChamberRacks();
            var active = new ChamberRacks();
            var stocker = player.getUUID();
            for (var spot : java.util.List.of(hi, lo)) {
                var meat = new ItemStack(Items.BEEF);
                meat.set(Pelts.SALTED.get(), Unit.INSTANCE);
                active.add(spot);
                h.assertTrue(active.at(spot).hang(meat, 10L, stocker), "fixture failed to hang meat");
                held.park(spot, active.remove(spot));
                held.storeReserve(storage, registry);
                held = ChamberRacks.reserve(storage.copy(),registry);
            }
            h.assertTrue(ChamberRacks.reserveCount(storage) == 2 && active.all().isEmpty(), "lost or shared hook");
            active.restore(lo, held, registry, 40L);
            held.storeReserve(storage, registry);
            var hook = active.at(lo).save(registry).getCompound(0);
            h.assertTrue(hook.getLong("last") == 40 && hook.getDouble("cool") == 0
                    && hook.getUUID("stocker").equals(stocker), "storage aged or changed ownership");
            h.assertTrue(ChamberRacks.reserveCount(storage) == 1 && held.at(hi) != null, "wrong offset restored");
            var recovered = held.at(hi).takeDown(level,null);
            h.assertTrue(recovered.has(Pelts.SALTED.get()) && !recovered.has(ExileFood.CURED.get())
                    && held.at(hi).takeDown(level,null).isEmpty(), "wrong cut or double collection");
            held.storeReserve(storage,registry);
            h.assertTrue(ChamberRacks.reserveCount(storage) == 0, "removed hook retained");

            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent(), "the wall by the door carries the chamber's plate");
            h.assertTrue(plate.get().gauges().size() == 2 && plate.get().gauges().get(0).share() > 0f, "the plate shows the hooks filled");
            MachineSettings.set(master, CuringPanel.TAKE, 1);
            behaviour.use(master, CuringChamber.HOOKS, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit);
            h.assertFalse(player.getInventory().items.stream().anyMatch(s -> s.is(Items.BEEF)), "set to cured only, an uncured cut stays up");
            MachineSettings.set(master, CuringPanel.TAKE, 0);
            var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, controller, Direction.UP);
            var out = level.getCapability(Capabilities.ItemHandler.BLOCK, wall, Direction.DOWN);
            var cut = new ItemStack(Items.BEEF);
            cut.set(Pelts.SALTED.get(), Unit.INSTANCE);
            h.assertTrue(feed != null && out != null && feed.insertItem(0, raw, false).getCount() == 2
                    && feed.insertItem(0, cut, true).isEmpty() && cut.getCount() == 1, "automatic curing inputs");
            h.assertTrue(out.extractItem(0, 1, false).isEmpty(), "raw cut escaped despite the cure gate");

            CuringChamber.advance(master, FoodStacks.today(level) + 3, () -> Spoilage.Storage.CELLAR);
            var ready = out.extractItem(0, 1, true);
            var reports=MachineActivity.events(master.data(),level.getGameTime());
            h.assertTrue(reports.stream().filter(e -> e.getString("type").equals("hook_ready")).count()==2
                    && reports.stream().noneMatch(e -> e.getString("type").equals("hook_out")),
                    "only real hooks cure and a preview cannot move one");
            h.assertTrue(ready.is(Items.BEEF) && ready.has(ExileFood.CURED.get()), "missing cured preview");
            behaviour.use(master, CuringChamber.HOOKS, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit);
            h.assertTrue(player.getInventory().items.stream().anyMatch(s -> s.is(Items.BEEF) && s.has(ExileFood.CURED.get())),
                    "three cellar days cure a cut and it comes down Cured");

            level.destroyBlock(wall, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking a wall unforms the chamber");
            h.assertTrue(level.getBlockState(chain).is(Blocks.CHAIN), "the chain comes back");
            List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(chain).inflate(3));
            h.assertTrue(dropped.stream().anyMatch(e -> e.getItem().is(Items.BEEF)), "the cut still hanging drops");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY(), b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    /** The room from the file: each key's first exact block, air where the key takes air or anything (the doorway too). */
    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, first(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), first(pattern.keys().get(c.key())));
    }

    private static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(keys.get(0).value())).defaultBlockState();
    }
}
