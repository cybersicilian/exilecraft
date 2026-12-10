package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedGlow;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The formed built kiln (#2305, {@link KilnForm}): a 3x3x3 kiln built from {@code exile_core:kiln_3} and struck forms;
 * a load goes in through the hatch, fuel, kindling and the igniter through the firebox, and the firing reads as working
 * on its panel (what makes the bricks glow, {@link FormedGlow}); the fired pieces come out through the hatch. Breaking a
 * wall unforms it, and the same kiln, walled again, fires by hand exactly as before ({@code KilnGameTest} fires one
 * that was never formed).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KilnFormGameTest {
    private static final ResourceLocation KILN_3 = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "kiln_3");
    private static final GameProfile POTTER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-00000000c0f3"), "kiln_form_test");

    private KilnFormGameTest() {}

    @GameTest(template = "empty", batch = "exile_form_kiln")
    public static void aFormedKilnFiresThroughItsParts(GameTestHelper h) {
        if (!FormGameTest.placeable(KILN_3)) {
            ExileCore.LOGGER.warn("KilnFormGameTest skipped: {} is not placeable here", KILN_3);
            h.succeed();
            return;
        }
        FormGameTest.Frame f = FormGameTest.build(h, KILN_3, FormGameTest.hammer());
        ServerLevel level = h.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, POTTER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        try {
            BlockPos hatchAt = hatch(h, f);
            KilnHatchBlockEntity kiln = (KilnHatchBlockEntity) h.getBlockEntity(hatchAt);
            h.assertTrue(kiln.scan() != null && kiln.box() != null && kiln.box().volume() == 27,
                    "the 3x3x3 chamber behind the built hatch didn't read as a kiln: " + kiln.scan());

            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "a whole 3x3x3 kiln did not form");
            if (!(h.getBlockEntity(f.controller()) instanceof FormedMasterBlockEntity master)) {
                h.fail("no master after forming the kiln");
                return;
            }
            h.assertTrue(master.definition().equals(KILN_3), "the kiln formed as " + master.definition() + ", not the largest that fits");
            h.assertTrue(KilnPanel.hatch(master).orElse(null) == kiln, "the formed kiln lost its kept hatch");
            h.assertTrue(FormedGlow.glows(master.definition()), "a formed kiln's bricks don't glow");

            // the load through the hatch, which forming kept exactly as it was
            use(level, h.absolutePos(hatchAt), p, new ItemStack(Items.SAND, 64));
            h.assertTrue(!kiln.pieces().isEmpty(), "the hatch of a formed kiln took no sand");
            // fuel, kindling and the igniter through the firebox
            BlockPos firebox = master.worldPos(first(master, KilnForm.FIREBOX));
            use(level, firebox, p, new ItemStack(Items.CHARCOAL, 64));
            use(level, firebox, p, new ItemStack(Items.WHEAT, 8));
            use(level, firebox, p, new ItemStack(Items.FLINT_AND_STEEL));
            h.assertTrue(kiln.lit(), "the firebox did not light the kiln: energy " + kiln.energy() + " of " + kiln.need()
                    + ", kindling " + kiln.kindling());
            h.assertTrue(KilnPanel.state(master).kind() == MachinePanel.Kind.WORKING, "a lit formed kiln reads "
                    + KilnPanel.state(master).kind() + ", so its bricks wouldn't glow");

            kiln.fire();
            h.assertTrue(kiln.fired(), "the formed kiln's firing did not finish");
            p.setShiftKeyDown(true);
            hand(level, h.absolutePos(hatchAt), p);
            p.setShiftKeyDown(false);
            int glass = p.getInventory().countItem(Items.GLASS);
            h.assertTrue(glass >= 64 && kiln.pieces().isEmpty(), "a sneaking empty hand at the hatch took " + glass + " glass out");

            // breaking a wall unforms it; walled again, the same kiln fires by hand as before
            BlockState wall = f.placed().get(f.struck());
            level.destroyBlock(h.absolutePos(f.struck()), true);
            h.assertBlockNotPresent(FormRegistry.MASTER.get(), f.controller());
            h.assertBlockPresent(PotteryRegistry.KILN_HATCH.get(), hatchAt);
            h.killAllEntitiesOfClass(ItemEntity.class);
            h.setBlock(f.struck(), wall);
            h.assertTrue(kiln.addPiece(p, new ItemStack(Items.SAND, 8)), "the unformed kiln took no sand");
            kiln.addFuel(p, new ItemStack(Items.CHARCOAL, 64));
            kiln.addFuel(p, new ItemStack(Items.WHEAT, 8));
            h.assertTrue(kiln.light(p) && kiln.lit(), "the unformed kiln did not light by hand");
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }

    /**
     * The kept hatch in the frame's bounds, turned to face out of its wall (the pattern matches the block, not its
     * facing; a player sets it facing out by placing it from outside).
     */
    private static BlockPos hatch(GameTestHelper h, FormGameTest.Frame f) {
        var b = f.bounds();
        for (int x = b.minX(); x <= b.maxX(); x++)
            for (int y = b.minY(); y <= b.maxY(); y++)
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    BlockPos at = f.controller().offset(x, y, z);
                    BlockState s = h.getBlockState(at);
                    if (!s.is(PotteryRegistry.KILN_HATCH.get())) continue;
                    Direction out = Direction.getNearest(at.getX() - f.controller().getX(), 0, at.getZ() - f.controller().getZ());
                    h.setBlock(at, s.setValue(KilnHatchBlock.FACING, out));
                    return at;
                }
        throw new IllegalStateException("kiln_3 built no hatch");
    }

    private static FormLayout.PartCell first(FormedMasterBlockEntity master, String part) {
        return master.layout().cellsOf(part).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("the formed kiln has no " + part));
    }

    /** {@code stack} used on the block at world {@code at}, as a player's click would. */
    static void use(ServerLevel level, BlockPos at, ServerPlayer p, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        level.getBlockState(at).useItemOn(stack, level, p, InteractionHand.MAIN_HAND, hit);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** An empty hand used on the block at world {@code at}. */
    static void hand(ServerLevel level, BlockPos at, ServerPlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.getBlockState(at).useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }
}
