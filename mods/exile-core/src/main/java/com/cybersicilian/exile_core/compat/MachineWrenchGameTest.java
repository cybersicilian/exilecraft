package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Field Repair and Overclock on Create's own breaks (#1274), and Percussive Maintenance's thump on them (#1275) with
 * its unlocks and branch (#1280). The rig: a creative motor drives a large cogwheel, which
 * meshes with a small one; at 256 RPM the small cog would turn at 512, past Create's limit, and the pair pops. Needs
 * Create in the dev run ({@code -PwithIntegratedFarming}); registered by {@link CreateCompat} only when Create is
 * loaded (no {@code @GameTestHolder}, as {@code FishTrapsGameTest}).
 */
@PrefixGameTestTemplate(false)
public final class MachineWrenchGameTest {
    private static final String BATCH = "exile_machine_wrench";
    private static final BlockPos LARGE = new BlockPos(1, 2, 2);
    private static final BlockPos SMALL = LARGE.offset(1, 1, 0);
    private static final BlockPos MOTOR = LARGE.north();

    private MachineWrenchGameTest() {}

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", path)); }

    private static void rig(GameTestHelper h) {
        h.setBlock(LARGE, block("large_cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        h.setBlock(SMALL, block("cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        h.setBlock(MOTOR, block("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
    }

    private static void motor(GameTestHelper h, int rpm) {
        ((CreativeMotorBlockEntity) h.getBlockEntity(MOTOR)).generatedSpeed.setValue(rpm);
    }

    private static ServerPlayer mechanic(GameTestHelper h, String name, String... perks) {
        ServerPlayer p = MockPlayers.join(h, name);
        for (String perk : perks) ExileXp.of(p).progress().restorePerk(perk);
        return p;
    }

    /** Over-speed pops a cog; a wrench without Field Repair can't put it back, one with it can, and the spot pays once. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 100)
    public static void fieldRepairWrenchesAnOverSpeedPopBack(GameTestHelper h) {
        rig(h);
        h.startSequence().thenIdle(5).thenExecute(() -> motor(h, 256)).thenIdle(5).thenExecute(() -> {
            BlockPos gone = h.getBlockState(LARGE).isAir() ? LARGE : h.getBlockState(SMALL).isAir() ? SMALL : null;
            if (gone == null) { h.fail("256 RPM through a large-to-small mesh popped no cog"); return; }
            BlockPos abs = h.absolutePos(gone);
            if (CreateBreaks.get(h.getLevel()).broken(abs, h.getLevel().getGameTime()).isEmpty()) { h.fail("the pop was not recorded"); return; }
            motor(h, 64);
            ServerPlayer novice = mechanic(h, "wrench_novice");
            ServerPlayer fixer = mechanic(h, "wrench_fixer", MachineWrench.FIELD_REPAIR);
            try {
                if (MachineWrench.fieldRepair(novice, h.getLevel(), abs)) { h.fail("a wrench without Field Repair repaired"); return; }
                if (!h.getBlockState(gone).isAir()) { h.fail("the cog came back without Field Repair"); return; }
                if (!MachineWrench.fieldRepair(fixer, h.getLevel(), abs) || h.getBlockState(gone).isAir()) {
                    h.fail("Field Repair did not put the cog back"); return;
                }
                if (!MachineBuilding.ledger(fixer).paidPositions().contains(~MachineBuilding.positionKey(h.getLevel(), abs))) {
                    h.fail("the repair paid no Engineering"); return;
                }
            } finally {
                MockPlayers.leave(novice);
                MockPlayers.leave(fixer);
            }
        }).thenIdle(5).thenExecute(() -> {
            if (h.getBlockState(LARGE).isAir() || h.getBlockState(SMALL).isAir()) h.fail("the repaired cog popped again at 64 RPM");
        }).thenSucceed();
    }

    /** An overclocked small cog turns at 512 without popping; a marked machine's stress impact doubles, and unmarks. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 100)
    public static void overclockRunsPastTheLimitAtTwiceTheStress(GameTestHelper h) {
        rig(h);
        BlockPos mill = new BlockPos(0, 1, 0);
        h.setBlock(mill, block("millstone").defaultBlockState());
        ServerPlayer gears = mechanic(h, "overclock_gears", MachineWrench.OVERCLOCK);
        ServerPlayer miller = mechanic(h, "overclock_miller", MachineWrench.OVERCLOCK);
        ServerPlayer novice = mechanic(h, "overclock_novice");
        h.startSequence().thenIdle(5).thenExecute(() -> {
            if (MachineWrench.toggleOverclock(novice, h.getLevel(), h.absolutePos(SMALL))) { h.fail("overclocked without the perk"); return; }
            if (!MachineWrench.toggleOverclock(gears, h.getLevel(), h.absolutePos(SMALL))) { h.fail("Overclock did not mark the cog"); return; }
            motor(h, 256);
        }).thenIdle(5).thenExecute(() -> {
            try {
                if (h.getBlockState(LARGE).isAir() || h.getBlockState(SMALL).isAir()) { h.fail("the overclocked cog's mesh popped"); return; }
                float speed = Math.abs(((KineticBlockEntity) h.getBlockEntity(SMALL)).getSpeed());
                if (speed < 500) { h.fail("the overclocked cog turns at " + speed + ", not 512"); return; }
                KineticBlockEntity m = (KineticBlockEntity) h.getBlockEntity(mill);
                float base = m.calculateStressApplied();
                if (base <= 0) { h.fail("the millstone has no stress impact to double"); return; }
                MachineWrench.toggleOverclock(miller, h.getLevel(), h.absolutePos(mill));
                if (m.calculateStressApplied() != base * 2) { h.fail("an overclocked millstone's stress is not doubled"); return; }
                MachineWrench.toggleOverclock(miller, h.getLevel(), h.absolutePos(mill));
                if (m.calculateStressApplied() != base) h.fail("a second wrench did not clear the overclock");
            } finally {
                MockPlayers.leave(gears);
                MockPlayers.leave(miller);
                MockPlayers.leave(novice);
            }
        }).thenSucceed();
    }

    /** An overclocked cog shows its mark between toggles (#1303): past the limit at 512, turning at 128, still at 0; an unmarked one never. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 100)
    public static void anOverclockedMachineShowsItsStrain(GameTestHelper h) {
        rig(h);
        motor(h, 0);   // at rest first: a creative motor starts at 16 RPM
        ServerPlayer gears = mechanic(h, "strain_gears", MachineWrench.OVERCLOCK);
        BlockPos small = h.absolutePos(SMALL), large = h.absolutePos(LARGE);
        h.startSequence().thenIdle(5).thenExecute(() -> {
            MachineWrench.toggleOverclock(gears, h.getLevel(), small);
            if (MachineWrench.strain(h.getLevel(), small) != MachineWrench.Strain.STILL) { h.fail("a marked cog at rest is not still"); return; }
            motor(h, 256);
        }).thenIdle(5).thenExecute(() -> {
            if (MachineWrench.strain(h.getLevel(), small) != MachineWrench.Strain.OVER) { h.fail("the marked cog at 512 RPM shows no over-speed"); return; }
            if (MachineWrench.strain(h.getLevel(), large) != MachineWrench.Strain.NONE) { h.fail("the unmarked cog shows a mark"); return; }
            if (!CreateBreaks.get(h.getLevel()).marks().contains(small)) h.fail("the mark is not listed for its look");
            motor(h, 64);
        }).thenIdle(5).thenExecute(() -> {
            try {
                if (MachineWrench.strain(h.getLevel(), small) != MachineWrench.Strain.TURNING) h.fail("the marked cog at 128 RPM is not turning");
            } finally {
                MachineWrench.toggleOverclock(gears, h.getLevel(), small);
                MockPlayers.leave(gears);
            }
        }).thenSucceed();
    }

    /** A thump with a blunt weapon puts a popped cog back by chance, picking up its part, and trains the skill. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void aThumpPutsAPoppedMachineBack(GameTestHelper h) {
        h.setBlock(new BlockPos(1, 2, 1), net.minecraft.world.level.block.Blocks.AIR);   // on the runner's barrier wall
        BlockPos spot = h.absolutePos(new BlockPos(1, 2, 1));
        var cog = block("cogwheel").defaultBlockState();
        CreateBreaks.popped(h.getLevel(), spot, cog);
        h.getLevel().addFreshEntity(new ItemEntity(h.getLevel(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, new ItemStack(cog.getBlock())));
        ServerPlayer p = MockPlayers.join(h, "thumper");
        try {
            Skill pm = Skill.require(Thump.SKILL);
            ExileXp.of(p).progress().addXp(pm, XpCurve.xpForLevel(Thump.GOOD_THUMP_LEVEL));   // one in three: 40 misses is ~1e-7
            long before = ExileXp.of(p).xp(pm);
            boolean back = false;
            for (int i = 0; i < 40 && !back; i++) back = Thump.thump(p, h.getLevel(), spot, false);
            if (!back || !h.getLevel().getBlockState(spot).is(cog.getBlock())) { h.fail("thumping never put the cog back: " + parts(h, spot)); return; }
            if (!h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(spot).inflate(4)).isEmpty()) {
                h.fail("the thump left the dropped cog on the ground"); return;
            }
            if (ExileXp.of(p).xp(pm) <= before) { h.fail("a thump that worked trained no Percussive Maintenance"); return; }
            if (Thump.thump(p, h.getLevel(), spot, false)) { h.fail("a thump put back a machine that was not broken"); return; }
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    /** What a put-back at {@code spot} would see: the break, the block there, the parts it needs and the items near. */
    private static String parts(GameTestHelper h, BlockPos spot) {
        var broken = CreateBreaks.get(h.getLevel()).broken(spot, h.getLevel().getGameTime());
        var near = h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(spot).inflate(4), ItemEntity::isAlive)
                .stream().map(e -> e.getItem().toString()).toList();
        return "broken " + broken.map(b -> b.state() + (b.spite() ? " (spite)" : "")).orElse("no") + ", block "
                + h.getLevel().getBlockState(spot) + ", needs "
                + broken.map(b -> net.minecraft.world.level.block.Block.getDrops(b.state(), h.getLevel(), spot, null).toString()).orElse("-")
                + ", near " + near;
    }

    /** Pops a small cog at {@code rel} (as Create would) and drops its part beside it; returns the absolute spot. */
    private static BlockPos popCog(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, net.minecraft.world.level.block.Blocks.AIR);   // a popped machine leaves air (a barrier wall may stand there)
        BlockPos spot = h.absolutePos(rel);
        var cog = block("cogwheel").defaultBlockState();
        CreateBreaks.popped(h.getLevel(), spot, cog);
        h.getLevel().addFreshEntity(new ItemEntity(h.getLevel(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, new ItemStack(cog.getBlock())));
        return spot;
    }

    private static ServerPlayer thumper(GameTestHelper h, String name, int level, String... perks) {
        ServerPlayer p = mechanic(h, name, perks);
        ExileXp.of(p).progress().addXp(Skill.require(Thump.SKILL), XpCurve.xpForLevel(level));
        return p;
    }

    /** Hammer Time: a blunt thump always works. Sympathetic Tap: it mends both spots beside the block, not just one. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void sympatheticTapMendsEverySpotBeside(GameTestHelper h) {
        BlockPos hit = new BlockPos(2, 2, 2);
        List<BlockPos> rels = List.of(hit.east(), hit.west());
        List<BlockPos> one = rels.stream().map(r -> popCog(h, r)).toList();
        if (CreateBreaks.get(h.getLevel()).brokenNear(h.absolutePos(hit), 1, h.getLevel().getGameTime()).size() != 2) {
            h.fail("Sweet Spot's search missed a broken spot"); return;
        }
        ServerPlayer lone = thumper(h, "lone_tapper", 0, Thump.HAMMER_TIME);
        ServerPlayer tapper = thumper(h, "sympathetic_tapper", 0, Thump.HAMMER_TIME, Thump.SYMPATHETIC_TAP);
        try {
            if (Thump.thump(lone, h.getLevel(), Thump.brokenBeside(h.getLevel(), h.absolutePos(hit)), false) != 1) {
                h.fail("Hammer Time without Sympathetic Tap did not mend exactly one spot"); return;
            }
            // break the mended one again, so both spots wait; by its relative spot, since the helper's relativePos
            // does not round-trip absolutePos
            for (BlockPos r : rels) if (h.getBlockState(r).is(block("cogwheel"))) popCog(h, r);
            String waiting = parts(h, one.get(0)) + " / " + parts(h, one.get(1));
            int back = Thump.thump(tapper, h.getLevel(), Thump.brokenBeside(h.getLevel(), h.absolutePos(hit)), false);
            if (back != 2) { h.fail("Sympathetic Tap mended " + back + " spots, not 2; before: " + waiting); return; }
            for (BlockPos s : one) if (!h.getLevel().getBlockState(s).is(block("cogwheel"))) { h.fail("a spot beside stayed broken"); return; }
        } finally {
            MockPlayers.leave(lone);
            MockPlayers.leave(tapper);
        }
        h.succeed();
    }

    /** Spite Fix: a cog that popped twice in a day always takes a fist's thump, even at level 0. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void spiteFixMendsATwiceBrokenMachine(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 2, 1);
        BlockPos spot = popCog(h, rel);
        CreateBreaks.get(h.getLevel()).mend(spot);
        popCog(h, rel);
        if (!CreateBreaks.get(h.getLevel()).broken(spot, h.getLevel().getGameTime()).orElseThrow().spite()) {
            h.fail("a second pop in a day was not counted"); return;
        }
        ServerPlayer p = thumper(h, "spiteful", 0, Thump.SPITE_FIX);
        try {
            String before = parts(h, spot);
            if (!Thump.thump(p, h.getLevel(), spot, true)) h.fail("Spite Fix did not mend a machine that broke twice in a day: " + before);
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    /** Fixed It: at 99, a cog thumped back runs at 512 RPM without popping, as an overclocked one does. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 100)
    public static void fixedItGuardsAThumpedMachineFromOverSpeed(GameTestHelper h) {
        rig(h);
        ServerPlayer p = thumper(h, "fixer_99", 99, Thump.HAMMER_TIME);
        h.startSequence().thenIdle(5).thenExecute(() -> motor(h, 256)).thenIdle(5).thenExecute(() -> {
            BlockPos gone = h.getBlockState(LARGE).isAir() ? LARGE : h.getBlockState(SMALL).isAir() ? SMALL : null;
            if (gone == null) { h.fail("256 RPM through a large-to-small mesh popped no cog"); return; }
            if (!Thump.thump(p, h.getLevel(), h.absolutePos(gone), false)) h.fail("a hammer thump did not put the cog back");
            if (!CreateBreaks.speedExempt(h.getLevel(), h.absolutePos(gone))) h.fail("Fixed It did not guard the cog");
        }).thenIdle(10).thenExecute(() -> {
            try {
                if (h.getBlockState(LARGE).isAir() || h.getBlockState(SMALL).isAir()) h.fail("the fixed cog popped again");
            } finally {
                MockPlayers.leave(p);
            }
        }).thenSucceed();
    }

    /** Kick Start: a kicked network's members hear capacity at least their stress until the kick wears off. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 100)
    public static void kickStartKeepsAnOverstressedNetworkTurning(GameTestHelper h) {
        rig(h);
        ServerPlayer novice = thumper(h, "kicker_novice", 0);
        ServerPlayer kicker = thumper(h, "kicker_70", 70);
        h.startSequence().thenIdle(5).thenExecute(() -> motor(h, 64)).thenIdle(5).thenExecute(() -> {
            try {
                KineticBlockEntity cog = (KineticBlockEntity) h.getBlockEntity(LARGE);
                cog.updateFromNetwork(1, 10, 1);
                if (!cog.isOverStressed()) { h.fail("capacity 1 under stress 10 is not overstressed"); return; }
                if (Thump.kickStart(novice, h.getLevel(), cog)) { h.fail("a kick below 70 worked"); return; }
                cog.updateFromNetwork(1, 10, 1);
                if (!Thump.kickStart(kicker, h.getLevel(), cog)) { h.fail("Kick Start did not take"); return; }
                cog.updateFromNetwork(1, 10, 1);
                if (cog.isOverStressed()) { h.fail("a kicked network is still overstressed"); return; }
                CreateBreaks.get(h.getLevel()).wornOffKicks(Long.MAX_VALUE);
                cog.updateFromNetwork(1, 10, 1);
                if (!cog.isOverStressed()) h.fail("the network stayed kicked after the kick wore off");
            } finally {
                MockPlayers.leave(novice);
                MockPlayers.leave(kicker);
            }
        }).thenSucceed();
    }

    /** Jiggle the Handle: a thump clears the flicker tally a speed change leaves on a machine. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 100)
    public static void jiggleSettlesAFlickeringMachine(GameTestHelper h) {
        rig(h);
        ServerPlayer p = thumper(h, "jiggler", 0, Thump.JIGGLE);
        h.startSequence().thenIdle(5).thenExecute(() -> motor(h, 64)).thenIdle(2).thenExecute(() -> {
            try {
                KineticBlockEntity cog = (KineticBlockEntity) h.getBlockEntity(LARGE);
                cog.onSpeedChanged(0);   // a start from still adds to the tally
                if (cog.getFlickerScore() <= 0) { h.fail("a speed change left no flicker"); return; }
                Thump.machine(p, h.getLevel(), cog);
                if (cog.getFlickerScore() != 0) h.fail("Jiggle the Handle left a flicker tally of " + cog.getFlickerScore());
            } finally {
                MockPlayers.leave(p);
            }
        }).thenSucceed();
    }
}
