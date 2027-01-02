package com.cybersicilian.exile_core.food.husbandry.parlour;

import com.cybersicilian.exile_core.food.husbandry.PenWork;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.TransferShelf;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The milking parlour's done criteria (#2350): the stall row built from its own file forms when a rail is struck with a
 * forming hammer; a round milks a cow that ate today into a pail from the rack, clips a fed sheep with the rack's shears,
 * leaves an unfed cow alone and puts a calf out past the creep gate; the post's plate shows the herd fed; breaking a rail
 * unforms it and leaves the rack standing with what it holds. Rounds are run directly, as the clock is the master's.
 * A fed mooshroom gives one bowl of stew a day from the rack's bowls (#2605). Without the definition, a forming hammer or
 * the feeding trough's mod, the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MilkingParlourGameTest {
    private MilkingParlourGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "milking_parlour", timeoutTicks = 100)
    public static void aParlourFormsMilksAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(MilkingParlour.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && TestMultiblocks.canBuild(pattern.get());
        if (!present || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Milking parlour GameTest skipped: definition {}, a hammer or a frame block missing", MilkingParlour.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            TestMultiblocks.build(level, p, controller);
            BlockPos rail = controller.offset(1, 0, 0);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, rail, player, hammer.get()) == FormService.Outcome.FORMED, "the parlour didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the post");

            IItemHandler rack = MilkingParlour.rack(master, level);
            h.assertTrue(rack != null, "the pail rack is a real container");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(rack, new ItemStack(Items.BUCKET, 2), false).isEmpty(), "pails go in the rack");
            var panel = MilkingParlour.INSTANCE;
            h.assertTrue(panel.instruments(master).stream().noneMatch(reading -> reading.key().equals("wear")), "no wear on an icon");
            var shears = new ItemStack(Items.SHEARS);
            shears.setDamageValue(shears.getMaxDamage() / 2);
            int uses = shears.getMaxDamage() - shears.getDamageValue();
            h.assertTrue(ItemHandlerHelper.insertItemStacked(rack, shears, false).isEmpty(), "shears go in the rack");
            h.assertTrue(panel.instruments(master).stream().anyMatch(reading -> reading.key().equals("wear") && reading.value() == uses),
                    "the working pair supplies the dial");

            AABB box = MilkingParlour.stalls(master);
            Vec3 stall = new Vec3(box.getCenter().x, box.minY, box.getCenter().z);
            Animal cow = spawn(level, EntityType.COW, stall, false);
            Animal hungry = spawn(level, EntityType.COW, stall, false);
            Animal sheep = spawn(level, EntityType.SHEEP, stall, false);
            Animal calf = spawn(level, EntityType.COW, stall, true);
            var exit=BlockPos.containing(MilkingParlour.beyondGate(master).orElseThrow());
            var gate = MilkingParlour.cell(master, MilkingParlour.GATE).orElseThrow();
            var closed = level.getBlockState(gate).setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN, false);
            level.setBlockAndUpdate(gate, closed);
            level.setBlockAndUpdate(exit.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            h.assertTrue(MilkingParlour.sortYoung(master, level) == 0 && MilkingParlour.stalls(master).contains(calf.position()),
                    "a closed creep gate holds the calf even with a safe exit");
            level.setBlockAndUpdate(gate, closed.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN, true));
            // Never move a calf onto a hazard, into a blocked space or over a drop.
            var ground=exit.below();
            level.setBlockAndUpdate(ground,net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState());
            h.assertTrue(MilkingParlour.sortYoung(master,level)==0,"hot exit must remain closed");
            level.setBlockAndUpdate(ground,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            h.assertTrue(MilkingParlour.sortYoung(master,level)==0,"no footing at exit");
            level.setBlockAndUpdate(ground,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(exit,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            h.assertTrue(MilkingParlour.sortYoung(master,level)==0,"blocked exit");
            level.setBlockAndUpdate(exit,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            Livestock.ate(cow);
            Livestock.ate(sheep);

            MilkingParlour.Round r = MilkingParlour.round(master, level, 1);
            h.assertTrue(r.milk() == 1, "the fed cow gives one pail; the hungry one none (got " + r.milk() + ")");
            h.assertTrue(r.wool() == 1, "the fed sheep is clipped");
            h.assertTrue(panel.instruments(master).stream().anyMatch(reading -> reading.key().equals("wear") && reading.value() == uses - 1),
                    "clipping one sheep costs one use");
            h.assertTrue(r.young() == 1, "the calf is put out");
            h.assertTrue(count(rack, Items.MILK_BUCKET) == 1 && count(rack, Items.BUCKET) == 1, "one pail came back full, one stays empty");
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(scene.inputs().size() == 1 && scene.inputs().getFirst().sample().is(Items.BUCKET)
                    && scene.inputs().getFirst().units() == 1 && scene.outputs().stream().filter(g -> g.sample().is(Items.MILK_BUCKET))
                    .mapToInt(ProcessWork.Goods::units).sum() == 1
                    && scene.legs().stream().anyMatch(l -> l.outward() && l.cargo().sample().is(Items.MILK_BUCKET)
                    && l.offset().equals(MachineActivity.local(master, cow.blockPosition()))), "one vessel arrives and returns from this stall");
            var actions = PenWork.actions(MachineActivity.state(master.data()));
            h.assertTrue(actions.stream().filter(a -> a.tool().equals("milk")).count() == 1
                    && actions.stream().anyMatch(a -> a.tool().equals("shear") && a.species().equals("minecraft:sheep"))
                    && actions.stream().anyMatch(a -> a.tool().equals("creep")
                            && a.toward().equals(MachineActivity.local(master, calf.blockPosition()))),
                    "real animal actions including confirmed young exit");
            h.assertTrue(countWool(rack) > 0, "the fleece is in the rack");
            h.assertFalse(MilkingParlour.stalls(master).contains(calf.position()), "the calf stands outside the stalls");
            h.assertTrue(MilkingParlour.beyondGate(master).map(v -> v.distanceTo(calf.position()) < 1.0).orElse(false), "past the creep gate");

            MilkingParlour.Round again = MilkingParlour.round(master, level, 1);
            h.assertTrue(again.milk() == 0, "a cow gives the parlour one pail a day");

            // #2605: a fed mooshroom gives a bowl of stew a day from a bowl in the rack
            h.assertTrue(ItemHandlerHelper.insertItemStacked(rack, new ItemStack(Items.BOWL, 2), false).isEmpty(), "bowls go in the rack");
            Animal mooshroom = spawn(level, EntityType.MOOSHROOM, stall, false);
            Livestock.ate(mooshroom);
            MilkingParlour.Round stewed = MilkingParlour.round(master, level, 1);
            h.assertTrue(stewed.milk() == 1 && count(rack, Items.MILK_BUCKET) == 2 && count(rack, Items.BUCKET) == 0, "a fed mooshroom fills the second pail");
            h.assertTrue(stewed.stew() == 1 && count(rack, Items.MUSHROOM_STEW) == 1 && count(rack, Items.BOWL) == 1, "the fed mooshroom gives one bowl of stew");
            var work = new TransferShelf(master);
            work.keep(cow.blockPosition(), new ItemStack(Items.EGG, 2));
            var retry = MilkingParlour.round(master, level, 1);
            h.assertTrue(retry.taken() == 0 && count(rack, Items.EGG) == 2 && !TransferShelf.queued(master)
                    && PenWork.actions(MachineActivity.state(master.data())).isEmpty(),
                    "settle an old rack return without an animal interaction");
            h.assertTrue(MilkingParlour.round(master, level, 1).stew() == 0, "a mooshroom gives the parlour one bowl a day");
            mooshroom.discard();

            master.data().putInt(MilkingParlour.HERD, 3);
            master.data().putInt(MilkingParlour.FED, 2);
            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(1).share() > 0f, "the post's plate shows the herd fed");

            BlockPos rackAt = MilkingParlour.cell(master, MilkingParlour.RACK).orElseThrow();
            level.destroyBlock(rail, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking a rail unforms the parlour");
            IItemHandler standing = level.getCapability(Capabilities.ItemHandler.BLOCK, rackAt, null);
            h.assertTrue(standing != null && count(standing, Items.MILK_BUCKET) == 2 && count(standing, Items.MUSHROOM_STEW) == 1, "the rack stands with both pails and the stew " + standing);
            for (Animal a : List.of(cow, hungry, sheep, calf)) a.discard();
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 2))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
            h.killAllEntitiesOfClass(Animal.class);
        }
    }

    private static Animal spawn(ServerLevel level, EntityType<? extends Animal> type, Vec3 at, boolean baby) {
        Animal a = type.create(level);
        if (a == null) throw new AssertionError("no " + type);
        a.moveTo(at.x, at.y, at.z, 0f, 0f);
        a.setNoAi(true);
        if (baby) a.setBaby(true);
        level.addFreshEntity(a);
        return a;
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    private static int countWool(IItemHandler h) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(ItemTags.WOOL)) n += h.getStackInSlot(i).getCount();
        return n;
    }
}
