package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchGameTest.Shelf;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Shelf's verbs, headless (#2425): in Hollow it braces over a third of the Lip it has fallen from twice; a fight block crumbles on its time and a charge runs through it, the Terminator
 * splits the Shelf into a lit and a shaded side, and on the real Shelf (its template, set down turned a quarter) the
 * fight finds its tether and turn, the First Ring slumps the southern tors, Perigee breaks the bowl, and the end puts
 * every block back.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SelenarchShelfGameTest {
    private SelenarchShelfGameTest() {
    }

    /** The Shelf template's tether stone, in template cells (tools/structures/selenarch_shelf.py: C, TOP, C). */
    private static final BlockPos TETHER = new BlockPos(SelenarchShelf.CRATER_R + 1, SelenarchShelf.DROP,
            SelenarchShelf.CRATER_R + 1);
    /** How far over the test the Shelf is set down, clear of the other tests' ground. */
    private static final int HIGH = 120;

    @GameTest(template = "empty", timeoutTicks = 200, batch = "selenarch_hollow")
    public static void hollowBracesWhereItFellTwice(GameTestHelper helper) {
        Shelf shelf = Shelf.open(helper, 0.0);
        MinecraftServer server = shelf.level().getServer();
        Resonance.Mode was = Resonance.mode(server);
        TestEnd.then(helper, () -> Resonance.set(server, was));
        helper.startSequence()
                .thenWaitUntil(shelf::standing)
                .thenExecute(() -> {
                    SelenarchFall fall = shelf.ram().fall();
                    CompoundTag falls = new CompoundTag();
                    falls.putIntArray("SelenarchFalls", new int[] {SelenarchFall.HOLLOW_FALLS, 1, 0});
                    fall.load(falls);
                    Vec3 c = shelf.ram().centre();
                    Vec3 twice = c.add(Math.cos(Math.toRadians(60.0)) * 20.0, 0.0, Math.sin(Math.toRadians(60.0)) * 20.0);
                    Vec3 once = c.add(-20.0, 0.0, 0.0); // bearing 180: the second third
                    helper.assertFalse(Resonance.mode(server) != Resonance.Mode.HOLLOW && fall.bracedAt(twice),
                            "it braced outside Hollow");
                    helper.assertTrue(Resonance.set(server, Resonance.Mode.HOLLOW), "Hollow could not be set");
                    helper.assertTrue(fall.bracedAt(twice), "in Hollow, it did not brace where it fell twice");
                    helper.assertFalse(fall.bracedAt(once), "in Hollow, it braced where it fell once");
                })
                .thenSucceed();
    }

    /**
     * A fight block stands {@link SelenarchGuard#CRUMBLE} ticks, longer than the ram waits on an empty Shelf
     * ({@link SelenarchEntity#RESET}) before it goes back to its star, so somebody has to be on the Shelf for the
     * wait: a survival player it counts as present but can't take as a target (invulnerable), so it starts no blow.
     */
    @GameTest(template = "empty", timeoutTicks = SelenarchGuard.CRUMBLE + 120, batch = "selenarch_fight_block")
    public static void fightBlockCrumblesOnItsTime(GameTestHelper helper) {
        Shelf shelf = Shelf.open(helper, 0.0);
        BlockPos block = helper.absolutePos(new BlockPos(8, 1, 8));
        TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(-4, 0, -4))), "shelf_stander")
                .setInvulnerable(true);
        helper.startSequence()
                .thenWaitUntil(shelf::standing)
                .thenExecute(() -> {
                    shelf.level().setBlock(block, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                    shelf.ram().guard().note(block);
                    helper.assertTrue(shelf.ram().guard().placed(block), "the set block is not a fight block");
                })
                .thenIdle(SelenarchGuard.CRUMBLE + 2)
                .thenExecute(() -> {
                    helper.assertTrue(shelf.level().getBlockState(block).isAir(), "the fight block outlived its time");
                    helper.assertTrue(shelf.ram().guard().count() == 0, "the crumbled block is still held");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "selenarch_through")
    public static void chargeRunsThroughFightBlocks(GameTestHelper helper) {
        Shelf shelf = Shelf.open(helper, 0.0);
        BlockPos laid = helper.absolutePos(new BlockPos(8, 1, 8)), own = laid.east();
        helper.startSequence()
                .thenWaitUntil(shelf::standing)
                .thenExecute(() -> {
                    ServerLevel level = shelf.level();
                    level.setBlock(laid, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(own, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                    SelenarchGuard guard = shelf.ram().guard();
                    guard.note(laid);
                    guard.smash(level, new AABB(laid).minmax(new AABB(own)).inflate(0.1));
                    helper.assertTrue(level.getBlockState(laid).isAir(), "the charge did not go through the fight block");
                    helper.assertFalse(level.getBlockState(own).isAir(), "the charge broke a block nobody set in the fight");
                    helper.assertTrue(guard.count() == 0, "the smashed block is still held");
                    level.setBlock(own, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "selenarch_terminator")
    public static void terminatorSplitsLitFromShade(GameTestHelper helper) {
        Shelf shelf = Shelf.open(helper, 0.0);
        helper.startSequence()
                .thenWaitUntil(shelf::standing)
                .thenExecute(() -> {
                    SelenarchTerminator line = shelf.ram().terminator();
                    helper.assertTrue(line.lit(shelf.ram().centre()), "before the Wane, the Shelf is not all lit");
                    line.start();
                    Vec3 c = shelf.ram().centre(), n = line.normal();
                    double off = line.offset();
                    helper.assertTrue(line.lit(c.add(n.scale(off + 2.0))), "past the line, it is not lit");
                    helper.assertFalse(line.lit(c.add(n.scale(off - 2.0))), "short of the line, it is not shaded");
                    line.stop();
                    helper.assertTrue(line.lit(c.add(n.scale(off - 2.0))), "with the line out, the shade stayed");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "selenarch_shelf")
    public static void shelfSlumpsBowlsAndRestores(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1)).above(HIGH);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90);
        StructureTemplate template = level.getStructureManager().get(ExileFrontier.id("selenarch_shelf")).orElse(null);
        helper.assertTrue(template != null, "no selenarch_shelf template");
        BlockPos tether = origin.offset(StructureTemplate.calculateRelativePosition(settings, TETHER));
        BoundingBox box = template.getBoundingBox(settings, origin);
        ChunkHold hold = ChunkHold.box(level, new ChunkPos(new BlockPos(box.minX(), 0, box.minZ())),
                new ChunkPos(new BlockPos(box.maxX(), 0, box.maxZ())));
        AABB around = AABB.of(box).inflate(4.0);
        TestEnd.then(helper, () -> {
            level.getEntitiesOfClass(SelenarchEntity.class, around).forEach(Entity::discard);
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            hold.release();
        });
        template.placeInWorld(level, origin, origin, settings, level.getRandom(), Block.UPDATE_CLIENTS);
        helper.assertTrue(level.getBlockState(tether).is(Blocks.LODESTONE), "no tether stone where the template puts it");
        helper.assertTrue(tether.equals(SelenarchShelf.tetherNear(level, tether.above())), "the Air Lure's search misses the tether");
        helper.assertTrue(SelenarchShelf.turnAt(level, tether) == Rotation.CLOCKWISE_90, "the Shelf's turn reads wrong");

        SelenarchEntity ram = FrontierRegistries.SELENARCH.get().create(level);
        helper.assertTrue(ram != null, "no Selenarch made");
        ram.moveTo(tether.getX() + 0.5, tether.getY() + 1.0, tether.getZ() + 0.5, 0.0F, 0.0F);
        ram.setCentre(tether);
        level.addFreshEntity(ram);
        SelenarchShelf shelf = ram.shelf();
        helper.assertTrue(shelf.present(), "the fight did not bind to the Shelf");

        int[] tor = SelenarchShelf.TORS[0];
        BlockPos cap = shelf.at(tor[0], tor[2], tor[1]);
        helper.assertTrue(level.getBlockState(cap).is(Blocks.POLISHED_BASALT), "the southern tor's cap is not where the plan has it");
        shelf.slump(level);
        helper.assertTrue(level.getBlockState(cap).isAir(), "the First Ring left the southern tor standing");
        shelf.bowl(level);
        helper.assertTrue(level.getBlockState(tether).isAir(), "Perigee's bowl did not break the centre");
        shelf.restore(level);
        helper.assertTrue(level.getBlockState(cap).is(Blocks.POLISHED_BASALT), "the tor was not put back");
        helper.assertTrue(level.getBlockState(tether).is(Blocks.LODESTONE), "the bowl was not filled back in");
        helper.succeed();
    }
}
