package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A hub's chain lift (#2757): where it stands in the hall (beside the buildings, on open floor, its landing a block over
 * the seam rock), how it is laid (an open, lined shaft to a pocket; Create's car, pulley, contacts in one column, drive
 * and glue; a ladder without Create), and, with Create loaded, the ride: the spring turns the pulley, a right-click
 * assembles the car, the landing's button sends it down to the pocket and the hall's brings it back.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class HubLiftGameTest {
    private HubLiftGameTest() {
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aHubsLiftStandsBesideItsBuildingsOverTheSeam(GameTestHelper h) {
        HubHollow hall = new HubHollow(0, 40, 0, 12345L);
        int bottom = HubLift.bottomOver(-64);
        h.assertTrue(bottom - 2 == -64 + HubLift.SEAM_ROWS - 1, "the car does not land on the top row of the seam band");
        Optional<HubLift> lift = HubLift.site(hall, -20, 20, -20, 20, bottom);
        h.assertTrue(lift.isPresent(), "no lift found room in a hall with a 41-block chamber");
        HubLift l = lift.get();
        h.assertTrue(l.floor() == 40 && l.drop() == 40 - bottom, "the lift does not run from the hall's floor to the landing");
        for (int x = l.x() - HubLift.REACH; x <= l.x() + HubLift.REACH; x++) {
            for (int z = l.z() - HubLift.REACH; z <= l.z() + HubLift.REACH; z++) {
                h.assertFalse(x >= -20 - HubLift.CLEAR && x <= 20 + HubLift.CLEAR && z >= -20 - HubLift.CLEAR && z <= 20 + HubLift.CLEAR,
                        "the lift stands on the buildings' chamber at " + x + ", " + z);
                h.assertTrue(hall.open(x, 40, z) && hall.open(x, 40 + HubLift.HEAD, z), "the lift stands in rock at " + x + ", " + z);
            }
        }
        HubLift.Fitting top = l.fittings().stream().filter(f -> f.part() == HubLift.Part.WALL_CONTACT && f.y() == l.floor()).findFirst().orElseThrow();
        HubLift.Fitting low = l.fittings().stream().filter(f -> f.part() == HubLift.Part.WALL_CONTACT && f.y() == l.bottom()).findFirst().orElseThrow();
        h.assertTrue(top.x() == low.x() && top.z() == low.z(), "the two landings' contacts are not in one column");
        HubLift.Fitting car = l.find(HubLift.Part.CAR_CONTACT).orElseThrow();
        h.assertTrue(car.x() + 1 == top.x() && car.y() == top.y() && car.z() == top.z(), "the car's contact does not face the hall's");
        HubLift.Fitting pulley = l.find(HubLift.Part.PULLEY).orElseThrow();
        h.assertTrue(pulley.x() == l.x() && pulley.z() == l.z() && pulley.y() == l.floor() + 3, "the pulley is not over the car's roof");
        h.assertFalse(HubLift.site(hall, -70, 70, -70, 70, bottom).isPresent(), "a lift was put in a hall the buildings fill");
        h.assertFalse(HubLift.site(new HubHollow(0, bottom + 4, 0, 1L), -20, 20, -20, 20, bottom).isPresent(),
                "a lift was cut where the seam is a short dig from the hall");
        h.succeed();
    }

    /**
     * #2780: the lift's how-to card. The place a town keeps (the boarding spot) finds the pulley and the lift's top at
     * the hall, not the shaft or the pocket below; the card is a {@code place:exile_command:hub_lift} look hint.
     */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void theLiftsCardStandsByItsPulley(GameTestHelper h) {
        HubLift l = HubLift.site(new HubHollow(0, 40, 0, 12345L), -20, 20, -20, 20, HubLift.bottomOver(-64)).orElseThrow();
        int[] b = l.landing();
        HubLift.Fitting pulley = l.find(HubLift.Part.PULLEY).orElseThrow();
        int[] p = HubLift.pulleyFrom(b[0], b[1], b[2]);
        h.assertTrue(p[0] == pulley.x() && p[1] == pulley.y() && p[2] == pulley.z(), "the card's anchor is not the pulley");
        for (HubLift.Part part : new HubLift.Part[] {HubLift.Part.PULLEY, HubLift.Part.GATE, HubLift.Part.CONTROLS, HubLift.Part.WHEEL}) {
            HubLift.Fitting f = l.find(part).orElseThrow();
            h.assertTrue(HubLift.atTop(b[0], b[1], b[2], f.x(), f.y(), f.z()), "looking at the lift's " + part + " shows no card");
        }
        h.assertTrue(HubLift.atTop(b[0], b[1], b[2], b[0], b[1], b[2]), "the boarding spot is not on the lift's top");
        h.assertFalse(HubLift.atTop(b[0], b[1], b[2], l.x(), l.bottom(), l.z()), "the bottom landing counts as the lift's top");
        h.assertFalse(HubLift.atTop(b[0], b[1], b[2], l.x() + 10, l.floor(), l.z()), "the hall 10 blocks off counts as the lift");
        com.cybersicilian.exile.rules.hints.Hint card =
                com.cybersicilian.exile_core.hints.HintTable.INSTANCE.book().byId("exile_command:hub_lift");
        h.assertTrue(card != null && card.tooltip() && "look".equals(card.trigger())
                && "place:exile_command:hub_lift".equals(card.match()), "the lift's how-to card is not declared: " + card);
        h.succeed();
    }

    /** Rock round a small lift in the test's field (drop 10), laid by {@link HubLiftBlocks}; returns it. */
    private static HubLift laid(GameTestHelper h) {
        BlockPos o = h.absolutePos(new BlockPos(5, 1, 5));
        HubLift l = new HubLift(o.getX(), o.getZ(), o.getY() + 2 + HubLift.MIN_DROP + 2, o.getY() + 2);
        var level = h.getLevel();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = l.x() - HubLift.REACH; x <= l.x() + HubLift.REACH; x++) {
            for (int z = l.z() - HubLift.REACH; z <= l.z() + HubLift.REACH; z++) {
                for (int y = l.bottom() - 2; y <= l.floor() + HubLift.HEAD; y++) {
                    level.setBlockAndUpdate(p.set(x, y, z), y < l.floor() ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
        int[] b = l.box();
        HubLiftBlocks.lay(level, l, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(),
                new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
        return l;
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aHubsLiftIsAnOpenLinedShaftToAPocketOverTheSeam(GameTestHelper h) {
        HubLift l = laid(h);
        var level = h.getLevel();
        boolean car = HubLiftBlocks.riding(HubLiftBlocks.states());
        for (int y = l.bottom() - 1; y <= l.floor() - 2; y++) {
            BlockState s = level.getBlockState(new BlockPos(l.x(), y, l.z()));
            h.assertTrue(s.isAir(), "the shaft is shut at y " + y + ": " + s);
            h.assertTrue(level.getBlockState(new BlockPos(l.x() - 2, Math.max(y, l.bottom() + 4), l.z())).is(Blocks.STONE),
                    "the shaft is not lined at y " + y);
        }
        h.assertTrue(level.getBlockState(new BlockPos(l.x(), l.bottom() - 2, l.z())).isSolid(), "the car has nothing to land on");
        h.assertTrue(level.getBlockState(new BlockPos(l.x() - 3, l.bottom() - 1, l.z() + 3)).is(Blocks.COBBLESTONE), "the pocket has no floor");
        h.assertTrue(level.getBlockState(new BlockPos(l.x() - 2, l.bottom() + 1, l.z() + 3)).isAir(), "the pocket is not open");
        h.assertTrue(level.getBlockState(new BlockPos(l.x(), l.floor(), l.z() + 2)).is(Blocks.SPRUCE_FENCE_GATE), "the rail has no gate");
        if (!car) {
            h.assertTrue(level.getBlockState(new BlockPos(l.x() + 1, l.floor() - 1, l.z())).is(Blocks.LADDER), "without Create the shaft has no ladder");
            h.succeed();
            return;
        }
        h.assertTrue(level.getBlockState(new BlockPos(l.x(), l.floor() - 1, l.z())).is(Blocks.SPRUCE_PLANKS), "the car's deck is not at the hall's floor");
        h.assertTrue(id(level.getBlockState(new BlockPos(l.x(), l.floor() + 3, l.z()))).equals("create:elevator_pulley"), "no elevator pulley over the car");
        h.assertTrue(id(level.getBlockState(new BlockPos(l.x() + 2, l.floor(), l.z()))).equals("create:redstone_contact"), "no contact at the hall");
        h.assertTrue(id(level.getBlockState(new BlockPos(l.x() + 2, l.bottom(), l.z()))).equals("create:redstone_contact"), "no contact at the landing");
        h.assertTrue(id(level.getBlockState(new BlockPos(l.x() - 3, l.floor() + 5, l.z() + 2))).equals("create:water_wheel"), "no water wheel");
        h.assertTrue(level.getFluidState(new BlockPos(l.x() - 3, l.floor() + 5, l.z() + 3)).isSource() == false
                && !level.getFluidState(new BlockPos(l.x() - 3, l.floor() + 5, l.z() + 3)).isEmpty(), "no spring falls past the wheel");
        AABB carBox = new AABB(l.x() - 1, l.floor() - 1, l.z() - 1, l.x() + 2, l.floor() + 3, l.z() + 2);
        h.assertTrue(!level.getEntities((net.minecraft.world.entity.Entity) null, carBox.inflate(0.5),
                e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("create:super_glue")).isEmpty(), "the car is not glued");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 1600)
    public static void aHubsLiftCarriesItsCarToTheSeamAndBack(GameTestHelper h) {
        if (!HubLiftBlocks.riding(HubLiftBlocks.states())) {
            h.succeed();   // without Create there is no car to ride
            return;
        }
        HubLift l = laid(h);
        var level = h.getLevel();
        BlockPos pulley = new BlockPos(l.x(), l.floor() + 3, l.z());
        BlockPos roof = pulley.below(), high = new BlockPos(l.x() + 2, l.floor(), l.z()), low = new BlockPos(l.x() + 2, l.bottom(), l.z());
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(KineticSpeed.at(level, pulley) >= 16, "the spring does not turn the pulley"))
                .thenExecute(() -> press(h, pulley, Direction.NORTH))
                .thenWaitUntil(() -> h.assertTrue(level.getBlockState(roof).isAir(), "the pulley did not assemble the car"))
                .thenExecute(() -> press(h, low.above(), Direction.UP))
                .thenWaitUntil(() -> h.assertTrue(flag(level.getBlockState(low), "powering")
                        && !flag(level.getBlockState(high), "powering"), "the car did not reach the landing"))
                .thenExecute(() -> press(h, high.above(), Direction.UP))
                .thenWaitUntil(() -> h.assertTrue(flag(level.getBlockState(high), "powering")
                        && !flag(level.getBlockState(low), "powering"), "the car did not come back to the hall"))
                .thenSucceed();
    }

    /** Stand beside the actual fitting. These positions are already in world coordinates. */
    private static void press(GameTestHelper h, BlockPos at, Direction face) {
        var player = MockPlayers.join(h, "LiftRider");
        try {
            var level = h.getLevel();
            boolean button = face == Direction.UP;
            if (button) h.assertTrue(level.getBlockState(at).is(Blocks.STONE_BUTTON), "no button at " + at);
            player.moveTo(Vec3.atBottomCenterOf(button ? at.south(2).below() : at.north(2).below(2)));
            player.getInventory().clearContent();
            Vec3 aim = button ? at.getBottomCenter().add(0, .125, 0) : at.getCenter().relative(face, .499);
            var hit = new BlockHitResult(aim, face, at, false);
            h.assertTrue(player.mayBuild() && player.canInteractWithBlock(at, 0), "out of reach at " + at);
            var result = player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(result.consumesAction(), "empty hand refused at " + at + ": " + result);
        } finally {
            MockPlayers.leave(player);
        }
    }

    private static String id(BlockState s) {
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
    }

    /** A boolean property by name (Create's elevator contact says {@code powering} while the car stands at its floor). */
    private static boolean flag(BlockState s, String name) {
        for (Property<?> prop : s.getProperties()) {
            if (prop.getName().equals(name)) return Boolean.TRUE.equals(s.getValue(prop));
        }
        return false;
    }
}
