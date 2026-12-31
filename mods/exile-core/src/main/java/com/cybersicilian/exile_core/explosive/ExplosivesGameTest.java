package com.cybersicilian.exile_core.explosive;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The thrown charges (#1957, docs/explosives.md): each burst's block rule staged in a few cells beside a 1-block
 * template (the runner's barrier wall is opened first, as {@link Arena#open} says), the casings' flight, the smoke's
 * cover and a snuff. Bursts are called at small sizes so nothing reaches the next test, 6 blocks off.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ExplosivesGameTest {
    private ExplosivesGameTest() {}

    private static ThrownCharge charge(GameTestHelper h, ChargeKind kind, Casing casing, BlockPos rel) {
        Vec3 at = h.absoluteVec(Vec3.atCenterOf(rel));
        return new ThrownCharge(h.getLevel(), at.x, at.y, at.z, Explosives.stack(kind, casing));
    }

    private static Vec3 centre(GameTestHelper h, BlockPos rel) {
        return h.absoluteVec(Vec3.atCenterOf(rel));
    }

    private static void fill(GameTestHelper h, BlockPos a, BlockPos b, Block block) {
        for (BlockPos p : BlockPos.betweenClosed(a, b)) h.setBlock(p, block);
    }

    /** Black powder heaves stone and cobble, not deepslate; dynamite takes deepslate and its ores, not obsidian. */
    @GameTest(template = "empty")
    public static void capsBreakByHardness(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        // Other mods ask the event about its source even for a resistance query. No explosion is executed.
        Explosion event = new Explosion(l, null, null, null, at.getX(), at.getY(), at.getZ(), 1F, false,
                Explosion.BlockInteraction.DESTROY, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE);
        Blasts.Cap heave = new Blasts.Cap(Blasts.HEAVE_HARDNESS, false), shatter = new Blasts.Cap(Blasts.SHATTER_HARDNESS, true);
        BlockState deep = Blocks.DEEPSLATE.defaultBlockState();
        h.assertTrue(heave.shouldBlockExplode(event, l, at, Blocks.STONE.defaultBlockState(), 1), "powder heaves stone");
        h.assertTrue(heave.shouldBlockExplode(event, l, at, Blocks.COBBLESTONE.defaultBlockState(), 1), "powder heaves cobble");
        h.assertFalse(heave.shouldBlockExplode(event, l, at, deep, 1), "powder leaves deepslate");
        h.assertTrue(shatter.shouldBlockExplode(event, l, at, deep, 1), "dynamite takes deepslate");
        h.assertTrue(shatter.shouldBlockExplode(event, l, at, Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), 1), "dynamite takes ore");
        h.assertFalse(shatter.shouldBlockExplode(event, l, at, Blocks.OBSIDIAN.defaultBlockState(), 1), "dynamite leaves obsidian");
        float resist = shatter.getBlockExplosionResistance(event, l, at, deep, deep.getFluidState()).orElse(99F);
        h.assertTrue(resist <= 1.5F, "deepslate stops dynamite no more than stone (" + resist + ")");
        h.succeed();
    }

    /** The bore cuts two high on into a stone face and stops at water. */
    @GameTest(template = "empty")
    public static void boreCutsUntilWater(GameTestHelper h) {
        Arena.open(h, new BlockPos(0, 1, 0), new BlockPos(4, 2, 0));
        fill(h, new BlockPos(1, 1, 0), new BlockPos(4, 2, 0), Blocks.STONE);
        h.setBlock(new BlockPos(3, 1, 0), Blocks.WATER);
        ThrownCharge c = charge(h, ChargeKind.BORE_CHARGE, Casing.STICKY, new BlockPos(0, 1, 0));
        Blasts.bore(h.getLevel(), c, null, centre(h, new BlockPos(0, 1, 0)), Direction.EAST, 4);
        for (BlockPos p : new BlockPos[] {new BlockPos(1, 1, 0), new BlockPos(1, 2, 0), new BlockPos(2, 2, 0)}) {
            h.assertBlockNotPresent(Blocks.STONE, p);
        }
        for (BlockPos p : new BlockPos[] {new BlockPos(3, 2, 0), new BlockPos(4, 1, 0), new BlockPos(4, 2, 0)}) {
            h.assertBlockPresent(Blocks.STONE, p);
        }
        h.succeed();
    }

    /** The fill bomb packs dirt round a zombie's feet but leaves its head clear. */
    @GameTest(template = "empty")
    public static void fillLeavesHeadsClear(GameTestHelper h) {
        Arena.open(h, new BlockPos(-1, 1, -1), new BlockPos(1, 3, 1));
        h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(0, 1, 0));
        h.runAfterDelay(1, () -> {
            ThrownCharge c = charge(h, ChargeKind.FILL_BOMB, Casing.PLAIN, new BlockPos(0, 2, 0));
            Blasts.fill(h.getLevel(), c, null, centre(h, new BlockPos(0, 2, 0)), 1.5F);
            h.assertBlockPresent(Blocks.AIR, new BlockPos(0, 2, 0));
            h.assertBlockPresent(Blocks.DIRT, new BlockPos(0, 3, 0));
            h.assertBlockPresent(Blocks.DIRT, new BlockPos(1, 2, 0));
            h.succeed();
        });
    }

    /** Water: a lava source quenches to obsidian, fire goes out, farmland is soaked. */
    @GameTest(template = "empty")
    public static void wetQuenchesAndSoaks(GameTestHelper h) {
        Arena.open(h, new BlockPos(-1, 1, -1), new BlockPos(1, 2, 1));
        fill(h, new BlockPos(-1, 1, -1), new BlockPos(1, 1, 1), Blocks.STONE);
        h.setBlock(new BlockPos(0, 2, 0), Blocks.LAVA);
        h.setBlock(new BlockPos(1, 2, 0), Blocks.FIRE);
        h.setBlock(new BlockPos(-1, 1, 0), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 0));
        ThrownCharge c = charge(h, ChargeKind.WET_BOMB, Casing.PLAIN, new BlockPos(0, 2, 0));
        Blasts.wet(h.getLevel(), c, null, centre(h, new BlockPos(0, 2, 0)), 2.0F);
        h.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(0, 2, 0));
        h.assertBlockNotPresent(Blocks.FIRE, new BlockPos(1, 2, 0));
        h.assertBlockProperty(new BlockPos(-1, 1, 0), FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE);
        h.succeed();
    }

    /** Quicklime drinks a water source and dries a waterlogged slab. */
    @GameTest(template = "empty")
    public static void dryDrinksWater(GameTestHelper h) {
        Arena.open(h, new BlockPos(-1, 1, -1), new BlockPos(1, 2, 1));
        fill(h, new BlockPos(-1, 1, -1), new BlockPos(1, 1, 1), Blocks.STONE);
        h.setBlock(new BlockPos(0, 2, 0), Blocks.WATER);
        h.setBlock(new BlockPos(1, 2, 0), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true));
        ThrownCharge c = charge(h, ChargeKind.DRY_BOMB, Casing.PLAIN, new BlockPos(0, 2, 0));
        Blasts.dry(h.getLevel(), c, null, centre(h, new BlockPos(0, 2, 0)), 2.0F);
        h.assertBlockPresent(Blocks.AIR, new BlockPos(0, 2, 0));
        h.assertBlockProperty(new BlockPos(1, 2, 0), BlockStateProperties.WATERLOGGED, false);
        h.succeed();
    }

    /** The magma bomb's lava, shut in a stone pocket so it can't run, cools to stone after ten seconds. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void magmaCoolsToStone(GameTestHelper h) {
        Arena.open(h, new BlockPos(-1, 1, -1), new BlockPos(1, 3, 1));
        fill(h, new BlockPos(-1, 1, -1), new BlockPos(1, 3, 1), Blocks.STONE);
        BlockPos pocket = new BlockPos(0, 2, 0);
        h.setBlock(pocket, Blocks.AIR);
        ThrownCharge c = charge(h, ChargeKind.MAGMA_BOMB, Casing.PLAIN, pocket);
        Blasts.magma(h.getLevel(), c, null, centre(h, pocket), 0.6F);
        h.assertBlockPresent(Blocks.LAVA, pocket);
        h.runAfterDelay(210, () -> {
            h.assertBlockPresent(Blocks.STONE, pocket);
            h.succeed();
        });
    }

    /** A smoke cloud hides a sight line through it, not one beside it, and is gone when it runs out. */
    @GameTest(template = "empty")
    public static void smokeHidesThenClears(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        Vec3 at = centre(h, new BlockPos(0, 2, 0));
        Lingering.smoke(l, at, 2.0, l.getGameTime() + 20);
        h.assertTrue(Lingering.hides(l, at.add(-4, 0, 0), at.add(4, 0, 0)), "a line through the cloud is hidden");
        h.assertFalse(Lingering.hides(l, at.add(-4, 0, 5), at.add(4, 0, 5)), "a line beside it is not");
        h.runAfterDelay(30, () -> {
            h.assertFalse(Lingering.hides(l, at.add(-4, 0, 0), at.add(4, 0, 0)), "the cloud has cleared");
            h.succeed();
        });
    }

    /** A sticky charge thrown at a wall holds there; a bouncy one comes back off it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void casingsStickAndBounce(GameTestHelper h) {
        BlockPos a = new BlockPos(-1, 1, -2), b = new BlockPos(3, 4, 2);
        Arena.open(h, a, b);
        fill(h, new BlockPos(-1, 1, -2), new BlockPos(3, 1, 2), Blocks.STONE);
        fill(h, new BlockPos(3, 2, -2), new BlockPos(3, 4, 2), Blocks.STONE);
        Arena.whenLoaded(h, a, b, () -> {
            ThrownCharge sticky = charge(h, ChargeKind.CONFETTI_POPPER, Casing.STICKY, new BlockPos(0, 3, -1));
            ThrownCharge bouncy = charge(h, ChargeKind.CONFETTI_POPPER, Casing.BOUNCY, new BlockPos(0, 3, 1));
            for (ThrownCharge c : new ThrownCharge[] {sticky, bouncy}) {
                c.setFuse(200);
                c.setDeltaMovement(0.5, 0, 0);
                h.getLevel().addFreshEntity(c);
            }
            h.runAfterDelay(12, () -> {
                h.assertTrue(sticky.stuck(), "the sticky charge holds on the wall");
                h.assertTrue(bouncy.getDeltaMovement().x < 0 || bouncy.getX() < h.absoluteVec(new Vec3(2.5, 0, 0)).x,
                        "the bouncy charge came back off the wall");
                sticky.discard();
                bouncy.discard();
                h.succeed();
            });
        });
    }

    /** An empty hand snuffs a lit charge: it goes out, comes back to the hand, and trains Bomb Squad. */
    @GameTest(template = "empty")
    public static void snuffGivesTheChargeBack(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "ex_snuff");
        // An empty hand snuffs; a held item passes. Mods may hand a joining player something (a guide book with the
        // magic mods loaded), so the hand is emptied first (#2922).
        p.getInventory().clearContent();
        Skill squad = Skill.require("bomb_squad");
        long before = ExileXp.of(p).xp(squad);
        ThrownCharge c = charge(h, ChargeKind.CONFETTI_POPPER, Casing.STICKY, new BlockPos(0, 1, 0));
        c.setFuse(200);
        h.getLevel().addFreshEntity(c);
        h.runAfterDelay(1, () -> {
            Defusing.use(c, p, InteractionHand.MAIN_HAND);
            boolean back = p.getInventory().contains(Explosives.stack(ChargeKind.CONFETTI_POPPER, Casing.STICKY));
            long after = ExileXp.of(p).xp(squad);
            MockPlayers.leave(p);
            h.assertFalse(c.isAlive(), "the charge went out");
            h.assertTrue(back, "the sticky popper came back to the hand");
            h.assertTrue(after > before, "Bomb Squad gained no XP (" + before + " -> " + after + ")");
            h.succeed();
        });
    }
}
