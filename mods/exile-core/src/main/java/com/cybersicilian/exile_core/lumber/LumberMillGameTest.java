package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.work.CutPlan;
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
 * The lumber mill's done criteria (#2332): built from its own file, it forms when its frame is struck with a forming
 * hammer; a stick doesn't load on the deck, oak logs do; with no charge a cut makes nothing; FE fed through the power
 * block's energy face pays for a cut, and on the Boards plan four logs come out as twenty-four planks on the tables
 * (six a log, the crank sawmill's yield). On the Mixed plan a log comes out as planks, slabs and sticks together; a
 * debarker peels each log (none off a stripped one); on the Beams plan a log comes out as Hearth &amp; Timber's beams
 * (or planks with no beam item, #2682); a funnel takes from the tables; breaking the frame unforms the mill and drops the deck's logs. Without the definition
 * or a forming hammer, the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LumberMillGameTest {
    private LumberMillGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "lumber_mill", timeoutTicks = 100)
    public static void aMillCutsLogsToItsPlan(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(LumberMill.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Lumber mill GameTest skipped: definition {} or a forming hammer missing", LumberMill.ID);
            h.succeed();
            return;
        }
        FormedBehaviour behaviour = FormBehaviours.of(LumberMill.ID).orElseThrow(() -> new AssertionError("no mill behaviour"));
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos frame = controller.offset(-2, 0, 1);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, frame, player, hammer.get()) == FormService.Outcome.FORMED, "the mill didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the saw");

            BlockPos deck = controller.offset(-1, 0, 0);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(deck), Direction.UP, deck, false);
            ItemStack sticks = new ItemStack(Items.STICK, 4);
            behaviour.use(master, LumberMill.DECK, player, InteractionHand.MAIN_HAND, sticks, hit);
            h.assertTrue(sticks.getCount() == 4, "the deck takes no sticks");
            ItemStack logs = new ItemStack(Items.OAK_LOG, 8);
            behaviour.use(master, LumberMill.DECK, player, InteractionHand.MAIN_HAND, logs, hit);
            h.assertTrue(logs.isEmpty(), "oak logs load on the deck");

            h.assertTrue(LumberMill.cut(master, level, 1) == 0, "no charge, no cut");
            IEnergyStorage power = level.getCapability(Capabilities.EnergyStorage.BLOCK, controller.offset(0, 0, -1), Direction.NORTH);
            if (power == null) throw new AssertionError("the power block has no energy face");
            int fed = 0;
            while (fed < LumberMill.BATCH * LumberMill.FE_PER_LOG) {
                int extra = power.receiveEnergy(LumberMill.MAX_IN, false);
                h.assertTrue(extra > 0, "the saw refused power");
                fed += extra;
            }
            var saw = MillPanel.recipe(master).batch();
            h.assertTrue(saw != null && saw.costs().getFirst().amount() == 1
                    && saw.costs().getLast().amount() == LumberMill.feFor(master)
                    && saw.limit() == LumberMill.BATCH && saw.ticks() == master.data().getInt(LumberMill.PERIOD),
                    "the saw prices each log once and shows the current interval");
            h.assertTrue(MillPanel.state(master).kind() == MachinePanel.Kind.WORKING
                    && LumberMill.charge(master) == fed, "reading the saw spent charge");
            h.assertTrue(LumberMill.cut(master, level, 1) == LumberMill.BATCH, "a charged cut saws a batch");
            FormedStock s = LumberMill.stock(master);
            h.assertTrue(s.count() == 8 - LumberMill.BATCH, "four logs left on the deck");
            h.assertTrue(count(s, Items.OAK_PLANKS) == 6 * LumberMill.BATCH, "boards: six planks a log, got " + count(s, Items.OAK_PLANKS));

            MachineSettings.set(master, MillPanel.PLAN, CutPlan.MIXED.ordinal());
            power.receiveEnergy(LumberMill.MAX_IN, false);
            h.assertTrue(LumberMill.cut(master, level, 1) >= 1, "a mixed cut saws");
            s = LumberMill.stock(master);
            h.assertTrue(count(s, Items.OAK_SLAB) > 0 && count(s, Items.STICK) > 0, "mixed: slabs and sticks beside the planks");
            ItemStack bark = Milling.bark(new ItemStack(Items.OAK_LOG));
            h.assertTrue(bark.isEmpty() || count(s, bark.getItem()) >= LumberMill.BATCH, "the debarker peels each oak log");
            h.assertTrue(Milling.bark(new ItemStack(Items.STRIPPED_OAK_LOG)).isEmpty(), "a stripped log gives no bark");

            MachineSettings.set(master, MillPanel.PLAN, CutPlan.BEAMS.ordinal());
            int planksBefore = count(LumberMill.stock(master), Items.OAK_PLANKS);
            power.receiveEnergy(LumberMill.FE_PER_LOG, false);   // one log, so the deck keeps some for the drop check
            h.assertTrue(LumberMill.cut(master, level, 1) >= 1, "a beam cut saws");
            s = LumberMill.stock(master);
            Optional<Item> beam = Milling.beam(new ItemStack(Items.OAK_PLANKS));
            if (beam.isPresent()) {
                h.assertTrue(count(s, beam.get()) > 0, "beams: oak beams on the tables");
                h.assertTrue(count(s, Items.OAK_PLANKS) == planksBefore, "beams: no planks cut on the beam plan");
            } else {
                h.assertTrue(count(s, Items.OAK_PLANKS) > planksBefore, "no beam item: the beam share stays planks");
            }

            IItemHandler tables = level.getCapability(Capabilities.ItemHandler.BLOCK, controller.offset(1, 0, 0), Direction.UP);
            h.assertTrue(tables != null && tables.extractItem(0, 64, true).is(Items.OAK_PLANKS), "a funnel can take the planks");

            int left = LumberMill.stock(master).count();
            level.destroyBlock(frame, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the frame unforms the mill");
            int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(3)).stream()
                    .filter(e -> e.getItem().is(Items.OAK_LOG)).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(left > 0 && dropped == left, "the deck's logs drop: " + left + ", dropped " + dropped);
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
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
