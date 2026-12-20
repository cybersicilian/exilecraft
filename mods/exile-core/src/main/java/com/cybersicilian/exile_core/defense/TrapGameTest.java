package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_core.world.structure.PieceStages;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Structure traps (#1197): the dart trap shoots a player after its tell, never a mob, stops when its store is empty,
 * and drops nothing. Laid out as {@link TurretGameTest} is (each in a batch of its own, the shot's chunks force-loaded),
 * the trap facing south at the player five blocks before its face.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TrapGameTest {
    private static final BlockPos TRAP = new BlockPos(3, 1, 0), FRONT = new BlockPos(3, 1, 5);
    private static final int REACH = (int) Turrets.ARROW.range() + 2;

    private TrapGameTest() {}

    @GameTest(template = "empty", batch = "trap_swap")
    public static void templateTrapsKeepFacingAndAmmunition(GameTestHelper helper) {
        CompoundTag ammo = new CompoundTag();
        NonNullList<ItemStack> store = NonNullList.withSize(9, ItemStack.EMPTY);
        store.set(2, new ItemStack(Items.ARROW, 7));
        ContainerHelper.saveAllItems(ammo, store, helper.getLevel().registryAccess());
        CompoundTag loot = new CompoundTag();
        loot.putString("LootTable", "minecraft:chests/desert_pyramid");
        loot.putLong("LootTableSeed", 1197);
        var dispenser = Blocks.DISPENSER.defaultBlockState();
        var piece = List.of(
                new StructureBlockInfo(TRAP, dispenser.setValue(DispenserBlock.FACING, Direction.SOUTH), ammo.copy()),
                new StructureBlockInfo(TRAP.east(), dispenser.setValue(DispenserBlock.FACING, Direction.WEST), loot.copy()),
                new StructureBlockInfo(TRAP.west(), dispenser.setValue(DispenserBlock.FACING, Direction.UP), null));
        // Wilderness rewrites all dispensers before Core's horizontal-only fallback (#1878).
        var packTrap = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_wilderness:dart_trap"));
        var expected = packTrap.orElse(DefenseRegistry.DART_TRAP.get());
        for (Rotation turn : Rotation.values()) {
            var out = PieceStages.run(helper.getLevel(), piece, new StructurePlaceSettings().setRotation(turn));
            for (int i = 0; i < piece.size(); i++) {
                var original = piece.get(i);
                var swapped = out.get(i);
                if (i == 2 && packTrap.isEmpty()) {
                    helper.assertTrue(original.equals(swapped), "vertical dispenser changed at " + turn);
                    continue;
                }
                var facing = original.state().getValue(DispenserBlock.FACING);
                var property = packTrap.isPresent() ? DispenserBlock.FACING : FacingEntityBlock.FACING;
                if (!swapped.state().is(expected) || swapped.state().getValue(property) != facing
                        || !Objects.equals(i == 0 ? ammo : i == 1 ? loot : null, swapped.nbt())) {
                    helper.fail("trap lost facing or store at " + turn + ": " + swapped);
                    return;
                }
            }
        }
        helper.succeed();
    }

    private static void armed(GameTestHelper helper, Runnable test) {
        Arena.whenLoaded(helper, TRAP, FRONT, () -> {
            Arena.clear(helper, TRAP, REACH);
            // The template declares bounds only. Underground tests need an unobstructed firing lane.
            for (int z = 0; z <= 6; z++) {
                for (int x = 2; x <= 4; x++) {
                    helper.setBlock(x, 0, z, Blocks.STONE);
                    for (int y = 1; y <= 3; y++) helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
            test.run();
        });
    }

    private static TurretBlockEntity trap(GameTestHelper helper, int darts) {
        helper.setBlock(TRAP, DefenseRegistry.DART_TRAP.get().defaultBlockState().setValue(FacingEntityBlock.FACING, Direction.SOUTH));
        TurretBlockEntity be = (TurretBlockEntity) helper.getBlockEntity(TRAP);
        if (darts > 0) be.trap().stock(new ItemStack(Items.ARROW, darts));
        return be;
    }

    private static ServerPlayer walker(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, "trap_walker");
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(FRONT)));
        return player;
    }

    private static int rounds(GameTestHelper helper) {
        return TurretBlock.rounds(helper.getLevel(), helper.absolutePos(TRAP));
    }

    @GameTest(template = "room7", batch = "trap_wire", timeoutTicks = 400)
    public static void aWiredTrapReadsLoadedNeighboursAndFiresOnce(GameTestHelper helper) {
        armed(helper, () -> {
            BlockPos cold = new BlockPos(-24_000_001, 64, 0);
            helper.assertFalse(Trap.signalReady(helper.getLevel(), cold), "a cold boundary must defer");
            helper.assertFalse(TurretBlockEntity.hasRound(helper.getLevel(), cold, DefenseRegistry.DART_TRAP.get().launcher()),
                    "unloaded stores must not supply rounds");
            helper.assertFalse(TurretBlockEntity.loaded(helper.getLevel(), cold), "the chain search loaded its origin");
            helper.assertTrue(helper.getLevel().getChunkSource().getChunkNow(-1_500_000, 0) == null,
                    "the probe loaded its neighbour");
            TurretBlockEntity be = trap(helper, 4);
            BlockPos plate = TRAP.east();
            helper.setBlock(plate, Blocks.STONE_PRESSURE_PLATE);
            ServerPlayer walker = MockPlayers.join(helper, "wire_walker");
            BlockPos at = helper.absolutePos(plate);
            walker.moveTo(Vec3.atBottomCenterOf(at));
            // A mock connection sends no movement packets. Dispatch the contact with the
            // real plate on the server thread. The block computes its own strength.
            helper.runAfterDelay(2, () -> helper.getLevel().getBlockState(at).entityInside(helper.getLevel(), at, walker));
            helper.runAfterDelay(80, () -> {
                try {
                    helper.assertTrue(rounds(helper) == 3, "a step should loose one dart, rounds=" + rounds(helper)
                            + " plate=" + helper.getBlockState(plate) + " at=" + at + " player=" + walker.position());
                    helper.assertTrue(be.trap().shotAt() - be.trap().toldAt() >= Turrets.TRAP_TELL, "the wire skipped the tell");
                    helper.assertTrue(helper.getBlockState(plate).getValue(net.minecraft.world.level.block.PressurePlateBlock.POWERED),
                            "the plate must remain pressed across the tell");
                } finally {
                    MockPlayers.leave(walker);
                }
                helper.setBlock(plate, Blocks.AIR);
                helper.setBlock(TRAP, Blocks.AIR);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "room7", batch = "trap_player", timeoutTicks = 400)
    public static void aTrapShootsAPlayerAfterItsTell(GameTestHelper helper) {
        armed(helper, () -> {
            TurretBlockEntity be = trap(helper, 4);
            ServerPlayer player = walker(helper);
            helper.succeedWhen(() -> {
                Trap t = be.trap();
                helper.assertTrue(rounds(helper) < 4, "the trap loosed no dart at the player before it");
                helper.assertTrue(t.shotAt() - t.toldAt() >= Turrets.TRAP_TELL,
                        "it shot " + (t.shotAt() - t.toldAt()) + " ticks after its tell, not " + Turrets.TRAP_TELL);
                helper.assertTrue(player.getHealth() < player.getMaxHealth(), "the dart missed the player");
                MockPlayers.leave(player);
                helper.setBlock(TRAP, Blocks.AIR);
            });
        });
    }

    @GameTest(template = "room7", batch = "trap_mob", timeoutTicks = 200)
    public static void aTrapNeverShootsAMob(GameTestHelper helper) {
        armed(helper, () -> {
            trap(helper, 4);
            Spider spider = helper.spawn(EntityType.SPIDER, FRONT);
            spider.setNoAi(true);
            helper.runAfterDelay(60, () -> {
                if (rounds(helper) != 4) helper.fail("the trap spent a dart with only a spider before it");
                else if (spider.getHealth() < spider.getMaxHealth()) helper.fail("the spider was hurt");
                else helper.succeed();
                helper.setBlock(TRAP, Blocks.AIR);
            });
        });
    }

    @GameTest(template = "room7", batch = "trap_spent", timeoutTicks = 400)
    public static void anEmptyTrapIsSpent(GameTestHelper helper) {
        armed(helper, () -> {
            TurretBlockEntity be = trap(helper, 1);
            ServerPlayer player = walker(helper);
            helper.runAfterDelay(80, () -> {
                long told = be.trap().toldAt(), shot = be.trap().shotAt();
                if (rounds(helper) != 0) {
                    MockPlayers.leave(player);
                    helper.fail("the trap never loosed its one dart");
                    return;
                }
                player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(FRONT)));   // back before it after the dart's knock
                helper.runAfterDelay(60, () -> {
                    MockPlayers.leave(player);
                    helper.setBlock(TRAP, Blocks.AIR);
                    if (be.trap().toldAt() != told || be.trap().shotAt() != shot) helper.fail("a spent trap clicked or shot again");
                    else helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "room7", batch = "trap_drops", timeoutTicks = 40)
    public static void aBrokenTrapDropsNothing(GameTestHelper helper) {
        trap(helper, 8);
        BlockPos at = helper.absolutePos(TRAP);
        helper.getLevel().destroyBlock(at, true);
        helper.runAfterDelay(2, () -> {
            if (!helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3)).isEmpty()) {
                helper.fail("a broken trap dropped something");
            } else {
                helper.succeed();
            }
        });
    }
}
