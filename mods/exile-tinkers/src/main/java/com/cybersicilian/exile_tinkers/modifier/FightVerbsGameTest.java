package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.gametest.BorderTicks;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.GameEventTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.entity.SculkSensorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Act 3, 6 and 8 fight verbs (#1073): the amethyst broadhead's shards burst on the next hit, a Hushed kill sends no
 * vibration to a sculk sensor (and the same kill without Hushed does), and a Displace lunge lands behind the target.
 * The two sculk tests run in batches of their own, so no other test's noise reaches the sensor.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class FightVerbsGameTest {
    private static final GameProfile HUNTER = new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-000000001073"), "verb_test");

    private FightVerbsGameTest() {
    }

    @GameTest(template = "empty")
    public static void amethystBronzeArrowsCarryTheBroadhead(GameTestHelper helper) {
        ItemStack arrow = build(helper, "tconstruct:arrow", "tconstruct:amethyst_bronze", "tconstruct:wood", "tconstruct:feather");
        helper.assertTrue(ToolStack.from(arrow).getModifierLevel(TinkersModifiers.BROADHEAD) == 1,
                "an amethyst bronze arrow head gives Broadhead");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void theNextHitBurstsTheShards(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        ServerPlayer hunter = FakePlayerFactory.get(helper.getLevel(), HUNTER);
        BroadheadModifier.lodge(pig, hunter);
        float full = pig.getHealth();
        pig.hurt(hunter.damageSources().playerAttack(hunter), 1.0F);
        helper.assertTrue(full - pig.getHealth() == 1.0F, "the hit that lodges the shards doesn't burst them");
        helper.assertTrue(BroadheadModifier.lodged(pig, hunter), "the shards stay in");
        helper.runAfterDelay(2, () -> {
            float before = pig.getHealth();
            pig.invulnerableTime = 0;
            pig.hurt(hunter.damageSources().playerAttack(hunter), 1.0F);
            helper.assertTrue(before - pig.getHealth() == 1.0F + BroadheadModifier.BURST, "the next hit bursts them");
            helper.assertFalse(BroadheadModifier.lodged(pig, hunter), "and they are spent");
            pig.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "exile_tinkers_hushed_quiet", timeoutTicks = 300)
    public static void aHushedKillSendsNoVibration(GameTestHelper helper) {
        BlockPos sensor = new BlockPos(3, 1, 0);
        // The test asks what the sensor heard, not whether it woke: other noise near the kill (a drop landing, a step)
        // may wake it, but never the kill's own wound or death cry.
        sculkKill(helper, true, sensor)
                .thenExecuteAfter(50, () -> helper.assertFalse(heardTheKill(helper, sensor),
                        "the sensor heard the hushed kill (" + probe(helper, sensor) + ")"))
                .thenWaitUntil(() -> helper.assertFalse(awake(helper, sensor), "the sensor settles (" + probe(helper, sensor) + ")"))
                // Then a plain death cry at the same spot, to show the sensor was listening all along.
                .thenExecute(() -> helper.getLevel().gameEvent(GameEvent.ENTITY_DIE, helper.absoluteVec(new Vec3(0.5, 1, 0.5)),
                        GameEvent.Context.of((Entity) null)))
                .thenWaitUntil(() -> helper.assertTrue(awake(helper, sensor) && lastFrequency(helper, sensor) == DEATH_CRY,
                        "the sensor still hears other deaths (" + probe(helper, sensor) + ")"))
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "exile_tinkers_hushed_heard", timeoutTicks = 300)
    public static void anUnhushedKillIsHeard(GameTestHelper helper) {
        BlockPos sensor = new BlockPos(3, 1, 0);
        sculkKill(helper, false, sensor)
                .thenWaitUntil(() -> helper.assertTrue(heardTheKill(helper, sensor),
                        "the sensor hears the kill (" + probe(helper, sensor) + ")"))
                .thenSucceed();
    }

    /** Vanilla's vibration frequencies for {@code entity_damage} and {@code entity_die} (VibrationSystem). */
    private static final int WOUND = 7, DEATH_CRY = 15;

    private static boolean awake(GameTestHelper helper, BlockPos sensor) {
        return helper.getBlockState(sensor).is(Blocks.SCULK_SENSOR)
                && SculkSensorBlock.getPhase(helper.getBlockState(sensor)) != SculkSensorPhase.INACTIVE;
    }

    /** The frequency of the last vibration the sensor took, 0 before its first; -1 when there is no sensor. */
    private static int lastFrequency(GameTestHelper helper, BlockPos sensor) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(sensor)) instanceof SculkSensorBlockEntity s
                ? s.getLastVibrationFrequency() : -1;
    }

    /** Whether the last thing the sensor took was the kill's wound or death cry. */
    private static boolean heardTheKill(GameTestHelper helper, BlockPos sensor) {
        int f = lastFrequency(helper, sensor);
        return f == WOUND || f == DEATH_CRY;
    }

    /** What the sensor is doing, for failure messages. */
    private static String probe(GameTestHelper helper, BlockPos sensor) {
        BlockState state = helper.getBlockState(sensor);
        if (!state.is(Blocks.SCULK_SENSOR)) {
            return "no sensor: " + state;
        }
        // The first run on the Mac (2026-12-14) ended both sculk tests with an idle sensor that had taken nothing,
        // even the plain death cry. What follows tells the three ways that can happen apart: the death cry has lost
        // its frequency (NeoForge's vibration_frequencies data map; 15 in vanilla) or its place in #vibrations, a
        // listener on the game bus cancels a death cry nobody caused, or the sensor's chunks stopped ticking.
        Vec3 at = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        boolean cancelled = NeoForge.EVENT_BUS.post(new VanillaGameEvent(helper.getLevel(), GameEvent.ENTITY_DIE, at,
                GameEvent.Context.of((Entity) null))).isCanceled();
        return "phase " + SculkSensorBlock.getPhase(state) + ", last frequency " + lastFrequency(helper, sensor)
                + ", death cry frequency " + VibrationSystem.getGameEventFrequency(GameEvent.ENTITY_DIE)
                + ", in #vibrations " + GameEvent.ENTITY_DIE.is(GameEventTags.VIBRATIONS)
                + ", cancelled on the bus " + cancelled
                + ", chunks ticking " + listening(helper, sensor)
                + ", past the world border " + BorderTicks.leftOut(helper, sensor);
    }

    /**
     * Whether the sensor can take a vibration now. Vanilla's sculk sensor holds a vibration until the 3x3 chunks
     * round it tick ({@code requiresAdjacentChunksToBeTicking}); a GameTest forces only its own chunks, and in a run's
     * first batch on a loaded machine the neighbours can take longer than the test's timeout to load (#1149). A forced
     * chunk's neighbours block-tick but the ring past them doesn't, so when the sensor, three blocks east of the
     * one-block template, falls in the next chunk, it would never listen: {@link #forceRound} forces its 3x3.
     */
    private static boolean listening(GameTestHelper helper, BlockPos sensor) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(sensor);
        if (!(level.getBlockEntity(at) instanceof SculkSensorBlockEntity)) return false;
        ChunkPos c = new ChunkPos(at);
        for (int x = c.x - 1; x <= c.x + 1; x++) {
            for (int z = c.z - 1; z <= c.z + 1; z++) {
                if (!level.shouldTickBlocksAt(ChunkPos.asLong(x, z)) || level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** A ticket of this test's own, so letting go of it never unloads another test's chunks (#2565). */
    private static final TicketType<ChunkPos> SENSOR_ROUND = TicketType.create("exile_tinkers_sensor_round",
            Comparator.comparingLong(ChunkPos::toLong));
    /** Ticket distance: level 30 on the sensor's chunk and 31 on the ring round it, so all 3x3 tick entities. */
    private static final int ROUND = 3;

    /**
     * Keeps the 3x3 chunks round the sensor ticking for the test with a region ticket of its own, and drops that ticket
     * when the test ends. It used to force them with {@code setChunkForced} and unforce them at the end, but a forced
     * chunk is a flag, not a count: this test is alone in its batch, so its end starts the next batch, whose templates
     * (laid on in the same grid, right past this one) are forced first and only then does the end's cleanup run. The
     * unforce took those chunks from under defaultBatch's tests, which then waited for their chunks for ever, neither
     * starting nor timing out (#2565).
     */
    private static void forceRound(GameTestHelper helper, BlockPos sensor) {
        ServerLevel level = helper.getLevel();
        ChunkPos c = new ChunkPos(helper.absolutePos(sensor));
        level.getChunkSource().addRegionTicket(SENSOR_ROUND, c, ROUND, c, true);
        TestEnd.then(helper, () -> level.getChunkSource().removeRegionTicket(SENSOR_ROUND, c, ROUND, c, true));
    }

    /**
     * A still silverfish on a stone strip; a sensor is set beside it once it has settled and, once the sensor is
     * listening, a player kills it. The sequence goes on from the kill.
     */
    private static GameTestSequence sculkKill(GameTestHelper helper, boolean hushed, BlockPos sensor) {
        helper.getLevel().getEntitiesOfClass(
                        Entity.class,
                        new AABB(helper.absolutePos(sensor)).inflate(16.0),
                        e -> !(e instanceof Player))
                .forEach(Entity::discard);
        for (int x = 0; x < 4; x++) {
            helper.setBlock(new BlockPos(x, 0, 0), Blocks.STONE);
        }
        Silverfish silverfish = helper.spawnWithNoFreeWill(EntityType.SILVERFISH, new BlockPos(0, 1, 0));
        silverfish.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        silverfish.skipDropExperience();
        ItemStack blade = build(helper, "tconstruct:pickaxe", "tconstruct:iron", "tconstruct:wood", "tconstruct:wood");
        if (hushed) {
            ToolStack.from(blade).addModifier(Hushed.HUSHED, 1);
            helper.assertTrue(Hushed.hushed(blade), "the blade is hushed");
        }
        forceRound(helper, sensor);
        // Rerun pass 4 (2026-12-14) ruled out the frequency, the tag, the bus and the chunks, and the sensor still took
        // nothing, not even a plain death cry. What is left is the sensor's own tick: a vibration is picked and
        // delivered by its block-entity ticker, and the level ticks no block entity past the world border, where the
        // runner's grid lies when Wilderness is on the runtime (BorderTicks). Out there the test ticks it.
        BorderTicks.keep(helper, sensor);
        long placedAt = helper.getTick() + 10;
        return helper.startSequence()
                .thenExecuteAfter(10, () -> helper.setBlock(sensor, Blocks.SCULK_SENSOR))
                .thenWaitUntil(() -> helper.assertTrue(listening(helper, sensor), "the sensor's chunks tick"))
                // Idle when the blow lands, so the kill (not earlier noise) is what it can take next.
                .thenWaitUntil(() -> helper.assertFalse(awake(helper, sensor), "the sensor is idle before the kill (" + probe(helper, sensor) + ")"))
                .thenExecuteAfter(4, () -> {
                    ExileTinkers.LOGGER.info("Sculk sensor listening {} ticks after it was set (hushed: {})",
                            helper.getTick() - placedAt - 4, hushed);
                    ServerPlayer killer = FakePlayerFactory.get(helper.getLevel(), HUNTER);
                    killer.setItemInHand(InteractionHand.MAIN_HAND, blade);
                    silverfish.hurt(killer.damageSources().playerAttack(killer), 100.0F);
                    killer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    helper.assertTrue(silverfish.isDeadOrDying(), "the silverfish dies");
                });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aLungeLandsBehindTheTarget(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            helper.setBlock(new BlockPos(x, 0, 0), Blocks.STONE);
        }
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))), "displace_test");
        Zombie target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 0));
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        ItemStack stack = build(helper, "tconstruct:pickaxe", "tconstruct:iron", "tconstruct:wood", "tconstruct:wood");
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(TinkersModifiers.DISPLACE, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        double start = player.getX();

        ToolAttackUtil.attackEntity(tool, player, InteractionHand.MAIN_HAND, target, ToolAttackUtil.NO_COOLDOWN, false);
        helper.assertTrue(player.getX() == start, "a standing hit is no lunge");
        target.invulnerableTime = 0;
        player.setSprinting(true);
        ToolAttackUtil.attackEntity(tool, player, InteractionHand.MAIN_HAND, target, ToolAttackUtil.NO_COOLDOWN, false);
        helper.assertTrue(player.getX() > target.getX(), "the lunge ends past the target");
        helper.assertTrue(player.distanceTo(target) < 1.5F, "right at its back");
        target.discard();
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aDisplacingArrowPullsTheTargetIn(GameTestHelper helper) {
        Zombie target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 0));
        Vec3 shooter = target.position().add(-6, 0, 0);
        Zombie archer = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 0));
        archer.moveTo(shooter.x, shooter.y, shooter.z);
        DisplaceModifier.markPull(target, archer);
        target.setDeltaMovement(Vec3.ZERO);
        // What an arrow's hit does next: knock the target away from the arrow, which flew in from the shooter's side.
        target.knockback(0.4, archer.getX() - target.getX(), archer.getZ() - target.getZ());
        helper.assertTrue(target.getDeltaMovement().x < 0, "the target moves toward the shooter, not away");
        helper.assertTrue(DisplaceModifier.pullStrength(30) == DisplaceModifier.MAX_PULL, "a far target is hauled, within reason");
        target.discard();
        archer.discard();
        helper.succeed();
    }

    public static ItemStack build(GameTestHelper helper, String item, String... materials) {
        ResourceLocation id = ResourceLocation.parse(item);
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, item + " is a Tinkers tool");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id), new MaterialNBT(
                Arrays.stream(materials).map(m -> MaterialVariant.of(MaterialVariantId.parse(m))).toList()));
    }
}
