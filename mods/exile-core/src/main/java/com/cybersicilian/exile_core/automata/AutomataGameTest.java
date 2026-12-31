package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile.rules.automata.Automaton.Duty;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.SpawnUtil;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Golem automata: cells power and drain, villagers can't summon golems, powered presses carry power, carriers haul. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AutomataGameTest {
    private AutomataGameTest() {}

    private static void floor(GameTestHelper h, int size) {
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    private static ItemStack cell(int r) {
        ItemStack s = new ItemStack(Automata.RESONANCE_CELL.get());
        Automata.setCharge(s, r);
        return s;
    }

    private static IronGolem golem(GameTestHelper h, BlockPos at, int charge) {
        IronGolem g = h.spawn(EntityType.IRON_GOLEM, at);
        g.setNoAi(true);
        g.setItemSlot(Automata.CELL_SLOT, cell(charge));
        return g;
    }

    @GameTest(template = "empty")
    public static void jobHoldsExpireAndKeepTheirChannelsSeparate(GameTestHelper h) {
        var g = golem(h, new BlockPos(0, 2, 0), 5);
        var owner = java.util.UUID.randomUUID();
        long now = h.getLevel().getGameTime();
        var duty = WorkOrders.Channel.DUTY;
        h.assertTrue(WorkOrders.set(g, duty, owner, now, 2) && !Automata.powered(g), "held duty");
        for (int i = 0; i < Automaton.TICKS_PER_R / AutomataWork.STEP; i++)
            AutomataWork.step(g, Duty.GUARD, h.getLevel());
        h.assertTrue(Automata.charge(Automata.cell(g)) == 5, "a hold consumed charge");
        h.assertTrue(!WorkOrders.set(g, duty, java.util.UUID.randomUUID(), now, 0), "another operator released it");
        h.assertTrue(WorkOrders.remaining(g, duty, now + 39) == 1, "ended too soon");
        h.assertTrue(WorkOrders.remaining(g, duty, now + 40) == 0 && Automata.powered(g), "did not expire");
        Object port = new Object();
        var build = WorkOrders.Channel.CONSTRUCTION;
        var haul = WorkOrders.Channel.LOGISTICS;
        h.assertTrue(!WorkOrders.set(port, build, owner, now, 61), "accepted an unbounded hold");
        WorkOrders.set(port, build, owner, now, 5);
        h.assertTrue(WorkOrders.remaining(port, haul, now) == 0, "blocked both fleets");
        WorkOrders.set(port, haul, owner, now, 6);
        WorkOrders.set(port, build, owner, now, 0);
        h.assertTrue(WorkOrders.remaining(port, haul, now) == 120, "released both fleets");
        WorkOrders.clear(port);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void programFiltersCargoAndYieldsToNativeWork(GameTestHelper h) {
        floor(h, 5);
        BlockPos post = new BlockPos(2, 2, 2);
        h.setBlock(post.east(), Blocks.CHEST);
        IronGolem g = golem(h, post, 5);
        var level = h.getLevel();
        var at = h.absolutePos(post);
        g.getPersistentData().putLong(CellSlot.POST, at.asLong());
        var drop = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, new ItemStack(Items.BONE));
        drop.setNoPickUpDelay();
        level.addFreshEntity(drop);
        var owner = java.util.UUID.randomUUID();
        var channel = WorkOrders.Channel.DUTY;
        var now = level.getGameTime();
        var gather = WorkProgram.parse(WorkProgram.Verb.GATHER, java.util.Map.of("item", "minecraft:stick"));
        WorkOrders.assign(g, channel, now, new WorkOrders.Task(owner, now + 200, gather, at, pos -> true));
        Porter.step(g, GolemBody.PLAIN, level);
        h.assertTrue(drop.isAlive() && g.getMainHandItem().isEmpty(), "ignored selected material");
        WorkOrders.set(g, channel, owner, now, 0);
        Porter.step(g, GolemBody.PLAIN, level);
        h.assertTrue(!drop.isAlive() && g.getMainHandItem().is(Items.BONE), "native carrying did not resume");
        var patrol = WorkProgram.parse(WorkProgram.Verb.PATROL,
                java.util.Map.of("fromX", 2, "fromY", 3, "fromZ", 4, "x", 7, "y", 8, "z", 9));
        h.assertTrue(patrol.from().equals(new BlockPos(2, 3, 4)) && patrol.at().equals(new BlockPos(7, 8, 9)), "patrol route");
        h.assertTrue(WorkProgram.find(WorkProgram.Role.CARRY, "attack") == null, "armed a carrier");
        var order = WorkProgram.parse(WorkProgram.Verb.BUILD, java.util.Map.of("x", 0, "y", 1, "z", 2, "radius", 3));
        h.assertTrue(order.includes(new BlockPos(3, 1, 2)) && !order.includes(new BlockPos(4, 1, 2)), "job radius");
        try {
            WorkProgram.parse(WorkProgram.Verb.DELIVER, java.util.Map.of("fromX", 7));
            h.fail("incomplete source became an unrestricted delivery");
            return;
        } catch (IllegalArgumentException expected) {
            h.succeed();
        }
    }

    @GameTest(template = "empty")
    public static void aCellPowersAGolemAndDrainsAsItWorks(GameTestHelper h) {
        floor(h, 3);
        IronGolem g = golem(h, new BlockPos(0, 2, 0), 5);
        if (Automata.duty(g).orElse(null) != Duty.GUARD) { h.fail("An iron golem should be a guard (tag automata/guard)"); return; }
        if (!Automata.powered(g)) { h.fail("A golem with a charged cell should be powered"); return; }
        for (int i = 0; i < Automaton.TICKS_PER_R / AutomataWork.STEP; i++) AutomataWork.step(g, Duty.GUARD, h.getLevel());
        int left = Automata.charge(Automata.cell(g));
        if (left != 4) { h.fail("A minute of work should spend 1 R of 5, left " + left); return; }
        Automata.setCharge(Automata.cell(g), 0);
        if (Automata.powered(g)) { h.fail("A golem with a flat cell should not be powered"); return; }
        h.succeed();
    }

    /**
     * A villager's summon (MOB_SUMMONED) spawns nothing, a /summon (COMMAND) beside it does. Both land within 3 blocks
     * of the spot, past the template, so the ground is loaded first ({@link Arena}); the control golem is checked by
     * itself, since a neighbouring test's golems may stand near, and the summon by its mark.
     */
    @GameTest(template = "empty")
    public static void villagersCannotSummonIronGolems(GameTestHelper h) {
        Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(8, 6, 8), () -> {
            floor(h, 9);
            BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
            Optional<IronGolem> summoned = SpawnUtil.trySpawnMob(EntityType.IRON_GOLEM, MobSpawnType.MOB_SUMMONED, h.getLevel(),
                    at, 10, 3, 3, SpawnUtil.Strategy.LEGACY_IRON_GOLEM);
            Optional<IronGolem> built = SpawnUtil.trySpawnMob(EntityType.IRON_GOLEM, MobSpawnType.COMMAND, h.getLevel(),
                    at, 10, 3, 3, SpawnUtil.Strategy.LEGACY_IRON_GOLEM);
            if (built.isEmpty() || h.getLevel().getEntity(built.get().getUUID()) == null) {
                h.fail("The control spawn (COMMAND) did not join the level, so the test proves nothing");
                return;
            }
            if (summoned.isPresent()) { h.fail("A villager-style summon spawned an iron golem"); return; }
            h.runAfterDelay(2, () -> {
                int marked = h.getLevel().getEntitiesOfClass(IronGolem.class, new net.minecraft.world.phys.AABB(at).inflate(8),
                        g -> g.getPersistentData().getBoolean(NoVillagerGolems.MARK)).size();
                built.get().discard();
                if (marked > 0) h.fail(marked + " villager-summoned iron golem(s) joined the level");
                else h.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void aPoweredGolemsPressCarriesPower(GameTestHelper h) {
        floor(h, 6);
        BlockPos button = new BlockPos(3, 2, 3), lamp = new BlockPos(4, 2, 3);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        h.setBlock(button, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.FLOOR)
                .setValue(ButtonBlock.POWERED, true));
        h.runAfterDelay(2, () -> {
            if (h.getBlockState(lamp).getValue(RedstoneLampBlock.LIT)) { h.fail("A pressed button with no power lit the lamp"); return; }
            GolemPresses.press(h.getLevel(), h.absolutePos(button));
            h.runAfterDelay(2, () -> {
                if (!h.getBlockState(lamp).getValue(RedstoneLampBlock.LIT)) h.fail("A golem's powered press did not light the lamp");
                else h.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void aCarrierHaulsLooseItemsIntoTheStockpileAtItsPost(GameTestHelper h) {
        floor(h, 5);
        BlockPos post = new BlockPos(2, 2, 2), chest = new BlockPos(3, 2, 2);
        h.setBlock(chest, Blocks.CHEST);
        IronGolem g = golem(h, post, Automaton.CAPACITY);
        g.getPersistentData().putLong(CellSlot.POST, h.absolutePos(post).asLong());
        BlockPos drop = h.absolutePos(post);
        ItemEntity bones = new ItemEntity(h.getLevel(), drop.getX() + 0.5, drop.getY() + 0.1, drop.getZ() + 0.5, new ItemStack(Items.BONE, 7));
        bones.setNoPickUpDelay();
        h.getLevel().addFreshEntity(bones);
        Porter.step(g, GolemBody.PLAIN, h.getLevel());
        if (!g.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BONE)) { h.fail("The carrier did not pick up the loose bones"); return; }
        Porter.step(g, GolemBody.PLAIN, h.getLevel());
        if (!g.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) { h.fail("The carrier is still holding its cargo at its post"); return; }
        if (!(h.getBlockEntity(chest) instanceof Container c) || c.countItem(Items.BONE) != 7) {
            h.fail("The chest at the post should hold the 7 bones");
            return;
        }
        h.succeed();
    }
}
