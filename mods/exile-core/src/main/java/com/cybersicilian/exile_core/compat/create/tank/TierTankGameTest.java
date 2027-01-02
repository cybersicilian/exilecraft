package com.cybersicilian.exile_core.compat.create.tank;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.compat.create.tank.TierTankBlock.Glazing;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.cybersicilian.exile_core.crafting.rules.LargeGridRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The pack's pipe, split, loot, re-placement and reload paths with the optional mod loaded. */
@PrefixGameTestTemplate(false)
public final class TierTankGameTest {
    private TierTankGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void steelTowerKeepsUpperShare(GameTestHelper h) {
        split(h, TankTiers.REINFORCED, TankTiers.LAMINATED, false);
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void laminateKeepsControllerShare(GameTestHelper h) {
        split(h, TankTiers.LAMINATED, TankTiers.REINFORCED, true);
    }

    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "exile_tank_shares", timeoutTicks = 240)
    public static void reinforcedFiveAcross(GameTestHelper h) {
        rated(h, TankTiers.REINFORCED, 5, false);
    }

    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "exile_tank_shares", timeoutTicks = 240)
    public static void laminatedSevenAcross(GameTestHelper h) {
        rated(h, TankTiers.LAMINATED, 7, true);
    }

    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "exile_tank_shares", timeoutTicks = 240)
    public static void fourAcrossHasOneOpening(GameTestHelper h) {
        rated(h, TankTiers.REINFORCED, 4, true);
    }

    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "exile_tank_shares", timeoutTicks = 240)
    public static void sixAcrossHasThreeCenteredPanes(GameTestHelper h) {
        rated(h, TankTiers.LAMINATED, 6, false);
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void vacantCornerCannotMixTwoPaidFluids(GameTestHelper h) {
        var grade = TankTiers.LAMINATED;
        if (grade.width() < 2) {
            h.succeed();
            return;
        }
        var low = new BlockPos(1, 1, 1);
        var far = low.offset(1, 0, 1);
        for (var at : BlockPos.betweenClosed(low, far)) h.setBlock(at.immutable(), grade.block());
        TierTankEntity root = h.getBlockEntity(low);
        TierTankEntity a = h.getBlockEntity(low.east());
        TierTankEntity b = h.getBlockEntity(low.south());
        a.getTankInventory().fill(new FluidStack(Fluids.WATER, 417), FluidAction.EXECUTE);
        b.getTankInventory().fill(new FluidStack(Fluids.LAVA, 283), FluidAction.EXECUTE);
        h.assertTrue(!TankFormation.accepts(root, 2, 4), "empty corner accepted water and lava together");
        h.runAfterDelay(14, () -> {
            h.assertTrue(root.getWidth() == 1 && root.getTankInventory().isEmpty()
                    && a.getTankInventory().getFluidAmount() == 417 && b.getTankInventory().getFluidAmount() == 283,
                    "a refused join consumed one of its inputs");
            b.getTankInventory().drain(283, FluidAction.EXECUTE);
            b.getTankInventory().fill(new FluidStack(Fluids.WATER, 283), FluidAction.EXECUTE);
            h.assertTrue(TankFormation.accepts(root, 2, 4), "matching donors were refused");
            com.simibubi.create.api.connectivity.ConnectivityHandler.formMulti(root);
            h.runAfterDelay(8, () -> {
                h.assertTrue(root.getWidth() == 2 && root.getTankInventory().getFluidAmount() == 700,
                        "same-fluid recovery did not pool the exact paid amounts");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void reinforcedLegacyReloadTwice(GameTestHelper h) { legacyReload(h, TankTiers.REINFORCED); }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void laminatedLegacyReloadTwice(GameTestHelper h) { legacyReload(h, TankTiers.LAMINATED); }

    /** A .10.2-shaped controller tag, including stock above a reduced rating. */
    private static void legacyReload(GameTestHelper h, TankTiers grade) {
        h.setBlock(new BlockPos(1, 1, 1), grade.block());
        TierTankEntity tank = h.getBlockEntity(new BlockPos(1, 1, 1));
        var access = h.getLevel().registryAccess();
        int capacity = grade.perBlock();
        int amount = capacity + 17;
        var old = new FluidTank(amount);
        old.setFluid(new FluidStack(Fluids.WATER, amount));
        var tag = tank.saveWithoutMetadata(access);
        tag.putInt("Size", 1);
        tag.putInt("Height", 1);
        tag.put("TankContent", old.writeToNBT(access, new CompoundTag()));
        for (int cycle = 0; cycle < 2; cycle++) {
            tank.loadWithComponents(tag, access);
            h.assertTrue(tank.getTankInventory().getCapacity() == capacity
                    && tank.getTankInventory().getFluidAmount() == amount
                    && tank.getTankInventory().getFluid().is(Fluids.WATER)
                    && tank.getTankInventory().getSpace() == 0,
                    "legacy tank changed on reload " + cycle);
            tag = tank.saveWithoutMetadata(access);
        }
        h.succeed();
    }

    private static void rated(GameTestHelper h, TankTiers grade, int requested, boolean controller) {
        int side = Math.min(requested, grade.width());
        int layers = Math.min(2, grade.height());
        var corner = new BlockPos(0, 1, 0);
        var far = corner.offset(side - 1, layers - 1, side - 1);
        int blocks = side * side * layers;
        int full = grade.perBlock() * blocks;
        Arena.whenLoaded(h, corner, far, () -> {
            for (var at : BlockPos.betweenClosed(corner, far)) h.setBlock(at.immutable(), grade.block());
            h.runAfterDelay(30, () -> {
                var level = h.getLevel();
                TierTankEntity owner = h.getBlockEntity(corner);
                h.assertTrue(owner.getMaxWidth() == grade.width()
                        && owner.getMaxLength(Direction.Axis.Y, side) == grade.height()
                        && owner.getWidth() == side && owner.getHeight() == layers, "wrong rated footprint");
                for (var at : BlockPos.betweenClosed(corner, far)) {
                    TierTankEntity part = h.getBlockEntity(at);
                    h.assertTrue(part.getControllerBE() == owner, "separate pool at " + at);
                }
                if (side > 3) {
                    checkWindow(h, owner, corner, far, false);
                    checkWindow(h, owner, corner, far, true);
                }
                var inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(corner), Direction.DOWN);
                var out = level.getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(far), Direction.UP);
                var water = new FluidStack(Fluids.WATER, full + 1);
                h.assertTrue(inlet != null && out != null && inlet.getTankCapacity(0) == full
                        && inlet.fill(water, FluidAction.SIMULATE) == full && out.drain(1, FluidAction.SIMULATE).isEmpty()
                        && inlet.fill(water, FluidAction.EXECUTE) == full && out.drain(1, FluidAction.EXECUTE).getAmount() == 1
                        && owner.getTankInventory().getFluidAmount() == full - 1, "opposite endpoints disagree");
                var registries = level.registryAccess();
                var tag = owner.saveWithoutMetadata(registries);
                owner.loadWithComponents(tag, registries);
                h.assertTrue(owner.getTankInventory().getCapacity() == full &&
                        owner.getTankInventory().getFluidAmount() == full - 1, "wide reload changed quantity");
                var hole = (controller ? corner : far).immutable();
                var broken = h.absolutePos(hole);
                level.destroyBlock(broken, true);
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(broken).inflate(1.25),
                        e -> e.getItem().is(grade.block().asItem()));
                h.assertTrue(drops.size() == 1, "wide split lost or doubled its shell");
                var kept = drops.getFirst().getItem().get(DataComponents.BLOCK_ENTITY_DATA);
                h.assertTrue(kept != null && kept.copyTag().getInt("ExileTankShare") == grade.perBlock() - 1
                        && FluidStack.parseOptional(registries, kept.copyTag().getCompound("TankContent"))
                                .getAmount() == grade.perBlock() - 1, "bad split share");
                drops.getFirst().discard();
                h.runAfterDelay(18, () -> {
                    long stored = 0;
                    for (var at : BlockPos.betweenClosed(corner, far)) {
                        if (at.equals(hole)) continue;
                        TierTankEntity part = h.getBlockEntity(at);
                        if (part.isController()) stored += part.getTankInventory().getFluidAmount();
                        var root = part.getControllerBE();
                        h.assertTrue(root != null, "split lost a controller");
                        if (root.getWidth() <= 3)
                            h.assertTrue(part.getBlockState().getValue(TierTankBlock.GLAZING) == Glazing.NATIVE,
                                    "split left a wide pane in a native tank");
                    }
                    h.assertTrue(stored + grade.perBlock() - 1 == full - 1, "split changed combined volume");
                    h.succeed();
                });
            });
        });
    }

    private static void checkWindow(GameTestHelper h, TierTankEntity owner, BlockPos lo, BlockPos hi, boolean glass) {
        owner.setWindows(glass);
        int width = owner.getWidth(), seen = 0;
        for (var at : BlockPos.betweenClosed(lo, hi)) {
            int x = at.getX() - lo.getX(), z = at.getZ() - lo.getZ();
            var state = h.getLevel().getBlockState(h.absolutePos(at));
            var shape = state.getValue(FluidTankBlock.SHAPE);
            var band = state.getValue(TierTankBlock.GLAZING);
            boolean edgeX = x == 0 || x == width - 1, edgeZ = z == 0 || z == width - 1;
            boolean middle = glass && edgeX != edgeZ;
            h.assertTrue(shape == (middle ? FluidTankBlock.Shape.WINDOW : FluidTankBlock.Shape.PLAIN),
                    "window on wrong cell " + at);
            if (!middle) {
                h.assertTrue(band == Glazing.NATIVE, "glazing continued past the window " + at);
                continue;
            }
            int pos = edgeX ? z : x;
            if (z == 0 || x == width - 1) pos = width - 1 - pos;
            var left = width == 6 ? Glazing.HALF_LEFT : Glazing.LEFT;
            var right = width == 6 ? Glazing.HALF_RIGHT : Glazing.RIGHT;
            var expected = pos == 1 ? left : pos == width - 2 ? right : Glazing.FULL;
            h.assertTrue(band == expected, "wrong outside edge " + at);
            h.assertTrue(state.mirror(Mirror.FRONT_BACK).getValue(TierTankBlock.GLAZING)
                    == (band == left ? right : band == right ? left : band), "incorrect mirror " + at);
            h.assertTrue(state.rotate(Rotation.CLOCKWISE_90).getValue(TierTankBlock.GLAZING) == band,
                    "rotation flipped the glazing " + at);
            seen += band == Glazing.HALF_LEFT || band == Glazing.HALF_RIGHT ? 1 : 2;
        }
        int columns = switch (width) { case 4 -> 2; case 5, 6 -> 3; case 7 -> 5; default -> throw new AssertionError(width); };
        h.assertTrue(seen == (glass ? 8 * columns * owner.getHeight() : 0), "wrong clear span");
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void smallerFootprintAfterRestartKeepsDrainAccess(GameTestHelper h) {
        var at = new BlockPos(1, 1, 1);
        var grade = TankTiers.REINFORCED;
        h.setBlock(at, grade.block());
        TierTankEntity tower = h.getBlockEntity(at);
        var registries = h.getLevel().registryAccess();
        var saved = tower.saveWithoutMetadata(registries);
        int unit = grade.perBlock();
        var held = new FluidTank(unit);
        held.setFluid(new FluidStack(Fluids.WATER, unit));
        saved.put("TankContent", held.writeToNBT(registries, new CompoundTag()));
        saved.putInt("Size", grade.width() + 1);
        saved.putInt("Height", 1);
        tower.loadWithComponents(saved, registries);
        var tank = tower.getTankInventory();
        h.assertTrue(tower.isolated() && !tower.overfull() && tank.getFluidAmount() == unit
                && tank.fill(new FluidStack(Fluids.WATER, 1), FluidAction.EXECUTE) == 0
                && tank.drain(1, FluidAction.EXECUTE).getAmount() == 1, "footprint reduction needs drain-only access");
        saved.putInt("Size", 1);
        saved.putInt("Height", grade.height() + 1);
        saved.put("TankContent", tank.writeToNBT(registries, new CompoundTag()));
        tower.loadWithComponents(saved, registries);
        h.assertTrue(tower.isolated() && tank.getSpace() == 0 && tank.getFluidAmount() == unit - 1,
                "height reduction lost stock or accepted a new fill");
        saved.putInt("Height", 1);
        tower.loadWithComponents(saved, registries);
        h.assertTrue(!tower.isolated() && tank.getSpace() == 1, "a legal tower did not resume");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void wideTowerUsesOnePipeStore(GameTestHelper h) {
        var base = new BlockPos(1, 1, 1);
        var grade = TankTiers.LAMINATED;
        if (grade.width() < 2 || grade.height() < 2) {
            rated(h, grade, 2, false);
            return;
        }
        for (int i = 0; i < 8; i++)
            h.setBlock(base.offset(i & 1, i >> 2, i >> 1 & 1), grade.block());
        h.runAfterDelay(12, () -> {
            TierTankEntity owner = h.getBlockEntity(base);
            h.assertTrue(owner.getWidth() == 2 && owner.getHeight() == 2, "tank did not expand");
            var level = h.getLevel();
            var bottom = level.getCapability(Capabilities.FluidHandler.BLOCK, owner.getBlockPos(), Direction.DOWN);
            var top = level.getCapability(Capabilities.FluidHandler.BLOCK,
                    owner.getBlockPos().offset(1, 1, 1), Direction.UP);
            int full = 8 * grade.perBlock();
            h.assertTrue(bottom != null && top != null && top.getTankCapacity(0) == full
                    && bottom.fill(new FluidStack(Fluids.WATER, full), FluidAction.EXECUTE) == full
                    && top.drain(full, FluidAction.EXECUTE).getAmount() == full
                    && bottom.drain(1, FluidAction.EXECUTE).isEmpty(), "two endpoints duplicated stock");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void lowerRatingPreservesExcessAndBlocksJoin(GameTestHelper h) {
        var base = new BlockPos(1, 1, 1);
        var grade = TankTiers.REINFORCED;
        h.setBlock(base, grade.block());
        TierTankEntity tank = h.getBlockEntity(base);
        var access = h.getLevel().registryAccess();
        var save = tank.saveWithoutMetadata(access);
        int unit = grade.perBlock();
        var old = new FluidTank(unit * 2);
        old.setFluid(new FluidStack(Fluids.WATER, unit * 2));
        save.put("TankContent", old.writeToNBT(access, new CompoundTag()));
        tank.loadWithComponents(save, access);
        tank.applyFluidTankSize(1);
        tank.setTankSize(0, 1);
        h.assertTrue(tank.getTankInventory().getFluidAmount() == unit * 2,
                "ordinary resize discarded a previous rating's stock");
        h.setBlock(base.above(), grade.block());
        h.runAfterDelay(6, () -> {
            var fluid = tank.getTankInventory();
            h.assertTrue(tank.getHeight() == 1 && tank.overfull() && fluid.getSpace() == 0
                    && fluid.getFluidAmount() == unit * 2 && tank.getFillState() == 1f,
                    "a smaller server rating consumed stock");
            var water = new FluidStack(Fluids.WATER, 1);
            h.assertTrue(fluid.fill(water, FluidAction.SIMULATE) == 0
                    && fluid.fill(water, FluidAction.EXECUTE) == 0
                    && fluid.drain(unit, FluidAction.EXECUTE).getAmount() == unit, "excess drain failed");
            h.runAfterDelay(6, () -> {
                h.assertTrue(!tank.overfull() && tank.getHeight() == Math.min(2, grade.height())
                        && tank.getTankInventory().getFluidAmount() == unit, "joining did not resume");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_tank_shares")
    public static void bothRecipeRoutesRejectFilledOrNamedShells(GameTestHelper h) {
        if (ModList.get().isLoaded("tfmg")) {
            checkShell(h, TankTiers.REINFORCED, ResourceLocation.parse("create:fluid_tank"));
            if (ModList.get().isLoaded("cyberspace"))
                checkShell(h, TankTiers.LAMINATED, TankTiers.REINFORCED.id());
        }
        h.succeed();
    }

    private static void checkShell(GameTestHelper h, TankTiers grade, ResourceLocation previous) {
        var shell = new ItemStack(BuiltInRegistries.ITEM.get(previous));
        var full = shell.copy();
        var data = new CompoundTag();
        data.putInt("ExileTankShare", 1000);
        var contents = new FluidTank(1000);
        contents.setFluid(new FluidStack(Fluids.WATER, 1000));
        data.put("TankContent", contents.writeToNBT(h.getLevel().registryAccess(), new CompoundTag()));
        full.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(data));
        var label = shell.copy();
        label.set(DataComponents.CUSTOM_NAME, Component.literal("Reserve"));
        var id = "exile_core:tanks/" + grade.id().getPath();
        for (var key : java.util.List.of(id, LargeGridRecipes.poweredId(id))) {
            var recipe = h.getLevel().getRecipeManager().byKey(ResourceLocation.parse(key)).orElseThrow().value();
            var matches = recipe.getIngredients().stream().filter(i -> i.test(shell)).toList();
            h.assertTrue(!shell.isEmpty() && matches.size() == 1 && !matches.getFirst().test(full)
                    && !matches.getFirst().test(label), "unsafe tank ingredient " + key);
        }
    }

    private static void split(GameTestHelper h, TankTiers grade, TankTiers other, boolean controller) {
        if (grade.height() == 1) {
            rated(h, grade, 2, controller);
            return;
        }
        var low = new BlockPos(1, 1, 1);
        var high = low.above();
        var next = high.above();
        var again = new BlockPos(3, 1, 3);
        h.setBlock(low, grade.block());
        h.setBlock(high, grade.block());
        h.setBlock(next, other.block());
        h.setBlock(again.below(), Blocks.STONE);
        h.runAfterDelay(8, () -> {
            var level = h.getLevel();
            TierTankEntity a = h.getBlockEntity(low);
            TierTankEntity b = h.getBlockEntity(high);
            TierTankEntity c = h.getBlockEntity(next);
            h.assertTrue(a.getControllerBE() == a && b.getControllerBE() == a && a.getHeight() == 2,
                    "same grade did not form a two-block tank");
            h.assertTrue(c.getControllerBE() == c && c.getHeight() == 1, "two grades joined");
            int unit = grade.perBlock();
            h.assertTrue(unit > 0 && unit == a.getTankSize(0), "wrong configured volume");
            var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, b.getBlockPos(), Direction.EAST);
            h.assertTrue(pipe != null && pipe.getTankCapacity(0) == unit * 2, "wrong joined capability");
            var offer = new FluidStack(Fluids.WATER, 2 * unit + 1);
            h.assertTrue(pipe.fill(offer, FluidAction.SIMULATE) == 2 * unit
                    && a.getTankInventory().isEmpty(), "simulation filled or misquoted the tank");
            h.assertTrue(pipe.fill(offer, FluidAction.EXECUTE) == 2 * unit
                    && pipe.drain(1, FluidAction.EXECUTE).getAmount() == 1, "pipe changed volume");
            var saved = a.saveWithoutMetadata(level.registryAccess());
            a.loadWithComponents(saved, level.registryAccess());
            h.assertTrue(a.getTankInventory().getFluidAmount() == 2 * unit - 1, "reload trimmed the fill");
            var broken = h.absolutePos(controller ? low : high);
            level.destroyBlock(broken, true);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(broken).inflate(1),
                    e -> e.getItem().is(grade.block().asItem()));
            h.assertTrue(drops.size() == 1, "the removed shell did not drop exactly once");
            ItemStack kept = drops.getFirst().getItem().copy();
            drops.getFirst().discard();
            TierTankEntity remainder = h.getBlockEntity(controller ? high : low);
            h.assertTrue(remainder.getTankInventory().getFluidAmount() == unit, "wrong retained share");
            h.assertTrue(kept.has(DataComponents.BLOCK_ENTITY_DATA), "empty shell instead of stored share");
            var player = FakePlayerFactory.getMinecraft(level);
            var before = player.getMainHandItem();
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, kept);
                var target = h.absolutePos(again.below());
                var hit = new BlockHitResult(Vec3.atCenterOf(target).add(0, 0.5, 0), Direction.UP, target, false);
                var place = new BlockPlaceContext(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                h.assertTrue(((BlockItem) kept.getItem()).place(place).consumesAction(), "cannot replace tank");
                TierTankEntity placed = h.getBlockEntity(again);
                h.assertTrue(placed.getTankInventory().getFluidAmount() == unit - 1,
                        "Create item clamp lost the higher-grade share");
            } finally {
                player.setItemInHand(InteractionHand.MAIN_HAND, before);
            }
            h.succeed();
        });
    }
}
