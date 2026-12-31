package com.cybersicilian.exile_core.spellcraft.deck;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expect;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.Check;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile.rules.spellcraft.Stain;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.Stains;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LogicComponentsGameTest {
    private static final BlockPos TARGET = new BlockPos(2, 2, 2);

    private LogicComponentsGameTest() {}

    @GameTest(template = "empty")
    public static void oldAndNewLogicCardsKeepTheirChoices(GameTestHelper h) {
        var bytes = Unpooled.buffer();
        try {
            int seen = 0;
            for (var kind : LogicCard.Kind.values()) {
                for (var check : Check.values()) {
                    var original = LogicCard.blank(kind).withCheck(check);
                    var current = original;
                    do {
                        var encoded = DeckItems.LOGIC_CODEC.encodeStart(JsonOps.INSTANCE, current).getOrThrow();
                        expectTrue(DeckItems.LOGIC_CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow().equals(current),
                                "persisted " + current);
                        var choice = new LogicChoice(4, 2, original, current);
                        LogicChoice.CODEC.encode(bytes, choice);
                        expectTrue(choice.equals(LogicChoice.CODEC.decode(bytes)) && !bytes.isReadable(), "wire " + current);
                        bytes.clear();
                        current = current.nextSetting();
                        expectTrue(++seen <= 336, "settings must wrap");
                    } while (!current.equals(original));
                }
            }
            expect(336, seen, "24 tests with two choices on Branch, When and Seek, and eight on Repeat");
        } finally {
            bytes.release();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void writingNeedsTheSameHandCardAndBench(GameTestHelper h) {
        var player = caster(h, "logic-picker");
        var hand = InteractionHand.MAIN_HAND;
        var branch = LogicCard.blank(LogicCard.Kind.BRANCH);
        var when = LogicCard.blank(LogicCard.Kind.WHEN).withCheck(Check.WET);
        var stack = DeckItems.logicCard(branch);
        stack.setCount(2);
        player.setItemInHand(hand, stack);
        int slot = LogicChoice.heldSlot(player, hand);
        var choose = new LogicChoice(slot, 2, branch, when);
        h.setBlock(TARGET, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        expectTrue(!new LogicChoice(slot, 1, branch, when).apply(player), "stack size changed");
        expectTrue(!new LogicChoice(slot + 1, 2, branch, when).apply(player), "hotbar changed");
        expectTrue(!new LogicChoice(slot, 2, branch, LogicCard.blank(LogicCard.Kind.REPEAT)).apply(player), "wrong family");
        expectTrue(choose.apply(player), "choose When Wet");
        expectTrue(!choose.apply(player) && when.equals(stack.get(DeckItems.LOGIC.get())), "stale choice");
        expectTrue(ExileXp.of(player).progress().seen("write:logic_card:branch:wet")
                && !ExileXp.of(player).progress().seen("write:logic_card:when:wet"), "one credit for both Branch modes");
        expect(2, stack.getCount(), "the stack keeps its size");
        player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        var back = new LogicChoice(LogicChoice.heldSlot(player, InteractionHand.OFF_HAND), 2, when, branch);
        expectTrue(back.apply(player), "write in the other hand");
        h.setBlock(TARGET, Blocks.AIR);
        player.moveTo(player.getX(), player.getY() + 15, player.getZ());
        expectTrue(!new LogicChoice(back.slot(), 2, branch, when).apply(player), "no bench in reach");
        expectTrue(branch.equals(stack.get(DeckItems.LOGIC.get())), "failed write leaves the stack alone");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void testTheActualCropLiquidAndSwitch(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(TARGET);
        h.setBlock(TARGET.below(), Blocks.FARMLAND);
        h.setBlock(TARGET, Blocks.WHEAT);
        var young = Logic.read(level, pos);
        expectTrue(Check.GROWING_CROP.passes(young, false) && !Check.RIPE_CROP.passes(young, false), "young wheat");
        h.setBlock(TARGET, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        var ripe = Logic.read(level, pos);
        expectTrue(!Check.GROWING_CROP.passes(ripe, false) && Check.RIPE_CROP.passes(ripe, false), "ripe wheat");
        h.setBlock(TARGET, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        var water = Logic.read(level, pos);
        expectTrue(Check.WATER.passes(water, false) && Check.LIQUID.passes(water, false)
                && !Check.LAVA.passes(water, false), "waterlogged slab");
        h.setBlock(TARGET, Blocks.LAVA);
        var lava = Logic.read(level, pos);
        expectTrue(Check.LAVA.passes(lava, false) && Check.LIQUID.passes(lava, false)
                && !Check.WATER.passes(lava, false), "lava");
        h.setBlock(TARGET, Blocks.STONE);
        expectTrue(!Check.POWERED.passes(Logic.read(level, pos), true), "stone has no switch");
        h.setBlock(TARGET.below(), Blocks.STONE);
        for (boolean state : new boolean[]{false, true}) {
            h.setBlock(TARGET, Blocks.STONE_PRESSURE_PLATE.defaultBlockState().setValue(BlockStateProperties.POWERED, state));
            var plate = Logic.read(level, pos);
            expectTrue(Check.POWERED.passes(plate, !state) && !Check.POWERED.passes(plate, state), "plate " + state);
        }
        h.setBlock(TARGET, Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(BlockStateProperties.POWER, 5));
        expectTrue(Check.POWERED.passes(Logic.read(level, pos), false), "analog level");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void readTheActualAnimalAndEachStain(GameTestHelper h) {
        var player = caster(h, "logic-stains");
        var sheep = h.spawnWithNoFreeWill(EntityType.SHEEP, 1, 2, 3);
        expectTrue(Check.ANIMAL.passes(Logic.read(player, sheep), false), "a sheep is an animal");
        expectTrue(!Check.ANIMAL.passes(Logic.read(player, player), false), "a player is not an animal");
        for (var stain : Stain.values()) {
            var test = Check.valueOf(stain.name());
            Stains.put(sheep, stain);
            var subject = Logic.read(player, sheep);
            expectTrue(Check.STAINED.passes(subject, false) && test.passes(subject, false), "present " + stain);
            Stains.remove(sheep, stain);
            expectTrue(test.passes(Logic.read(player, sheep), true), "removed " + stain);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theCrosshairReadsTheCropAndTheSwitch(GameTestHelper h) {
        var player = caster(h, "logic-sight");
        var target = new BlockPos(1, 3, 4);
        player.moveTo(player.getX(), h.absolutePos(target).getY() + 0.04 - player.getEyeHeight(), player.getZ(), 0, 0);
        h.setBlock(target.below(), Blocks.FARMLAND);
        h.setBlock(target, Blocks.WHEAT);
        expectTrue(Check.GROWING_CROP.passes(Logic.subject(player, Origin.caster(player)), false), "aim at seedling");
        h.setBlock(target, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        expectTrue(Check.RIPE_CROP.passes(Logic.subject(player, Origin.caster(player)), false), "aim at wheat");
        h.setBlock(target.below(), Blocks.STONE);
        h.setBlock(target, Blocks.STONE_PRESSURE_PLATE);
        expectTrue(Check.POWERED.passes(Logic.subject(player, Origin.caster(player)), true), "aim at idle plate");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void seekMeasuresFromTheActualOrigin(GameTestHelper h) {
        var player = caster(h, "logic-distance");
        var log = LogicCard.blank(LogicCard.Kind.SEEK).withCheck(Check.LOG);
        var centre = new BlockPos(1, 2, 1);
        var axis = centre.offset(0, 0, 3);
        var diagonal = centre.offset(2, 0, 2);
        var point = net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(centre));
        var origin = Origin.at(point, player.getLookAngle(), java.util.Optional.empty());
        h.setBlock(axis, Blocks.OAK_LOG);
        h.setBlock(diagonal, Blocks.OAK_LOG);
        var chosen = Logic.mark(player, log, origin).orElseThrow().target();
        expectTrue(chosen instanceof net.minecraft.world.phys.BlockHitResult b
                && b.getBlockPos().equals(h.absolutePos(diagonal)), "diagonal is closer than the first axis match");
        var edge = Origin.at(point.add(0, 0, -13), player.getLookAngle(), java.util.Optional.empty());
        h.setBlock(diagonal, Blocks.AIR);
        expectTrue(Logic.mark(player, log, edge).isPresent(), "exactly sixteen blocks");
        var outside = Origin.at(edge.pos().add(0, 0, -0.1), player.getLookAngle(), java.util.Optional.empty());
        expectTrue(Logic.mark(player, log, outside).isEmpty(), "beyond sixteen blocks");
        h.succeed();
    }
}
