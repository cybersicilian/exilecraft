package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.work.PartsPlan;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Optional;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The machine shop's done criteria (#2337): built from its own file, it forms when its frame is struck with a forming
 * hammer; a stick doesn't load on the rack, iron ingots do, and a plate doesn't until the laser grade; with no charge a
 * pass makes nothing; FE fed through the power block's energy face pays for a pass, and on the Plates plan eight ingots
 * come out as the press's sheets in the bins. On the Kit plan a pass comes out as plates, rods, wire and screws
 * together, each at the count the lower rungs give; a funnel takes from the bins; at the laser grade a plate on the
 * rack is cut to wire; breaking the frame unforms the shop and drops the rack's stock. Without the definition, a
 * forming hammer or Create's press recipe for iron, the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MachineShopGameTest {
    private MachineShopGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "machine_shop", timeoutTicks = 100)
    public static void aShopCutsBarStockToItsPlan(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(MachineShop.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        if (pattern.isEmpty() || hammer.isEmpty() || !MetalStock.beats(level, iron)) {
            ExileCore.LOGGER.warn("Machine shop GameTest skipped: definition {}, a forming hammer or create:pressing for iron missing", MachineShop.ID);
            h.succeed();
            return;
        }
        FormedBehaviour behaviour = FormBehaviours.of(MachineShop.ID).orElseThrow(() -> new AssertionError("no shop behaviour"));
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos frame = controller.offset(-2, 0, 1);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, frame, player, hammer.get()) == FormService.Outcome.FORMED, "the shop didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the lathe");

            ItemStack sheet = MetalStock.pressed(level, iron);
            BlockPos rack = controller.offset(-1, 0, 0);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(rack), Direction.UP, rack, false);
            ItemStack sticks = new ItemStack(Items.STICK, 4);
            behaviour.use(master, MachineShop.RACK, player, InteractionHand.MAIN_HAND, sticks, hit);
            h.assertTrue(sticks.getCount() == 4, "the rack takes no sticks");
            ItemStack plates = sheet.copyWithCount(4);
            behaviour.use(master, MachineShop.RACK, player, InteractionHand.MAIN_HAND, plates, hit);
            h.assertTrue(plates.getCount() == 4, "the rack takes no plates before the laser grade");
            ItemStack ingots = new ItemStack(Items.IRON_INGOT, 2 * MachineShop.BATCH + 4);
            behaviour.use(master, MachineShop.RACK, player, InteractionHand.MAIN_HAND, ingots, hit);
            h.assertTrue(ingots.isEmpty(), "iron ingots load on the rack");

            h.assertTrue(MachineShop.cut(master, level, 1, false) == 0, "no charge, no pass");
            IEnergyStorage power = level.getCapability(Capabilities.EnergyStorage.BLOCK, controller.offset(0, 0, -1), Direction.NORTH);
            if (power == null) throw new AssertionError("the power block has no energy face");
            // The recipe, the reserve dial and the actual cut must agree when
            // only a single piece is paid for and one product fits in the bins.
            int cost = MachineShop.feFor(master);
            var first = ShopPanel.recipe(master).batch();
            h.assertTrue(first != null && first.costs().getFirst().amount() == 1
                    && first.costs().getLast().amount() == cost, "the reserve shows the smallest payable pass");
            feed(power, cost);
            var original = MachineShop.stock(master);
            var almostFull = MachineShop.stock(master);
            for (int i = 0; i < almostFull.slots() - 1; i++) almostFull.lay(FormGameTest.fullStack(Items.STONE));
            int space = sheet.getMaxStackSize() - sheet.getCount();
            if (space > 0) almostFull.lay(sheet.copyWithCount(space));
            MachineShop.save(master, almostFull);
            h.assertTrue(ShopPanel.state(master).kind() == MachinePanel.Kind.WORKING, "one funded piece fits");
            var one = ShopPanel.recipe(master);
            h.assertTrue(one.queue().getFirst().getCount() == sheet.getCount() && one.batch().costs().getLast().amount() == cost,
                    "the operator sees exactly one paid-for piece");
            feed(power, cost);
            h.assertTrue(ShopPanel.state(master).kind() == MachinePanel.Kind.BLOCKED, "two funded pieces no longer fit");
            h.assertTrue(MachineShop.cut(master, level, 1, false) == 0 && MachineShop.charge(master) == 2 * cost
                    && MachineShop.stock(master).count() == original.count(), "blocked pass altered its inputs");
            MachineShop.save(master, original);
            feed(power, (MachineShop.BATCH - 2) * cost);
            var full = ShopPanel.recipe(master).batch();
            h.assertTrue(full.costs().getFirst().amount() == MachineShop.BATCH
                    && full.costs().getLast().amount() == MachineShop.BATCH * cost
                    && full.ticks() == master.data().getInt(MachineShop.PERIOD), "recovered pass or schedule misreported");
            h.assertTrue(MachineShop.cut(master, level, 1, false) == MachineShop.BATCH, "a charged pass cuts a batch");
            FormedStock s = MachineShop.stock(master);
            h.assertTrue(s.count() == MachineShop.BATCH + 4, "the rest stays on the rack");
            h.assertTrue(count(s, sheet.getItem()) == sheet.getCount() * MachineShop.BATCH,
                    "plates: the press's sheet an ingot, got " + count(s, sheet.getItem()));

            MachineSettings.set(master, ShopPanel.PLAN, PartsPlan.KIT.ordinal());
            int sheetsBefore = count(s, sheet.getItem());
            feed(power, MachineShop.BATCH * MachineShop.FE_PER_PIECE);
            h.assertTrue(MachineShop.cut(master, level, 1, false) == MachineShop.BATCH, "a kit pass cuts a batch");
            s = MachineShop.stock(master);
            int each = MachineShop.BATCH / 4;
            ItemStack rods = MetalStock.rolled(level, iron);
            ItemStack wire = MetalStock.rolled(level, sheet);
            if (rods.isEmpty() || wire.isEmpty()) {
                h.assertTrue(count(s, sheet.getItem()) > sheetsBefore, "no rolling mill: the kit's shares stay plates");
            } else {
                h.assertTrue(count(s, sheet.getItem()) == sheetsBefore + each * sheet.getCount(), "kit: a quarter as plates");
                h.assertTrue(count(s, wire.getItem()) == each * sheet.getCount() * wire.getCount(), "kit: a quarter as wire, got " + count(s, wire.getItem()));
                ItemStack screws = MetalStock.filed(rods);
                int rodsWant = each * rods.getCount() + (screws.isEmpty() ? each * rods.getCount() : 0);
                h.assertTrue(count(s, rods.getItem()) == rodsWant, "kit: a quarter as rods, got " + count(s, rods.getItem()));
                if (!screws.isEmpty())
                    h.assertTrue(count(s, screws.getItem()) == each * rods.getCount() * screws.getCount(), "kit: a quarter as screws, got " + count(s, screws.getItem()));
            }

            IItemHandler bins = level.getCapability(Capabilities.ItemHandler.BLOCK, controller.offset(1, 0, 0), Direction.UP);
            h.assertTrue(bins != null && bins.extractItem(0, 64, true).is(sheet.getItem()), "a funnel can take the plates");

            // The laser grade: the rack takes sheet, and cuts it to wire.
            h.assertTrue(!Machining.machines(level, sheet, false), "sheet is no bar stock for the cutters");
            if (Machining.machines(level, sheet, true)) {
                h.assertTrue(Machining.parts(level, sheet, PartsPlan.PLATES, 4, true).isEmpty(), "plates to plates is no pass");
                ItemStack cut = Machining.parts(level, sheet, PartsPlan.WIRE, 4, true).stream().findFirst().orElse(ItemStack.EMPTY);
                h.assertTrue(cut.is(wire.getItem()) && cut.getCount() == 4 * wire.getCount(), "the beam cuts four plates to wire");
            }

            // A two-lane order pays for every piece. A short bin can shed the extra lane.
            MachineSettings.set(master, ShopPanel.PLAN, PartsPlan.PLATES.ordinal());
            int lane = MachineShop.BATCH;
            behaviour.use(master, MachineShop.RACK, player, InteractionHand.MAIN_HAND,
                    new ItemStack(Items.IRON_INGOT, 2 * lane), hit);
            feed(power, 2 * lane * cost);
            var loaded = MachineShop.stock(master);
            var tight = MachineShop.stock(master);
            tight.table().clear();
            for (int i = 0; i < tight.slots() - 1; i++) tight.lay(FormGameTest.fullStack(Items.STONE));
            int lastSpace = sheet.getMaxStackSize() - lane * sheet.getCount();
            if (lastSpace > 0) tight.lay(sheet.copyWithCount(lastSpace));
            h.assertTrue(MachineShop.pass(master, tight, 2, false) == lane, "extra pass blocked a fitting pass");
            int energy = MachineShop.charge(master);
            int before = count(loaded, sheet.getItem());
            h.assertTrue(MachineShop.cut(master, level, 2, false) == 2 * lane, "two funded passes");
            var after = MachineShop.stock(master);
            h.assertTrue(loaded.count() - after.count() == 2 * lane
                    && energy - MachineShop.charge(master) == 2 * lane * cost
                    && count(after, sheet.getItem()) - before == 2 * lane * sheet.getCount(), "parallel pass balance");
            int left = after.count();
            level.destroyBlock(frame, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the frame unforms the shop");
            int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(3)).stream()
                    .filter(e -> e.getItem().is(Items.IRON_INGOT)).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(left > 0 && dropped == left, "the rack's ingots drop: " + left + ", dropped " + dropped);
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    private static void feed(IEnergyStorage power, int fe) {
        int fed = 0;
        while (fed < fe) {
            int took = power.receiveEnergy(Math.min(MachineShop.MAX_IN, fe - fed), false);
            if (took <= 0) throw new AssertionError("the power block took no more FE at " + fed);
            fed += took;
        }
    }

    private static int count(FormedStock s, Item item) {
        return s.table().stream().filter(i -> i.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, block(pattern, pattern.controller()));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), block(pattern, c.key()));
    }

    private static BlockState block(MultiblockPattern pattern, char key) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(pattern.keys().get(key).get(0).value()))
                .orElse(Blocks.AIR).defaultBlockState();
    }
}
