package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedGlow;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The formed bloomery (#2306, {@link BloomeryForm}): a shaft three high built from {@code exile_core:bloomery_3} and
 * struck forms around its kept hearth; raw iron goes in at the throat, the bellows is pumped at the bellows ring, and
 * the metal is tapped at the taphole (the hearth). Breaking a wall unforms it, and the same shaft, walled again, reads
 * as a shaft and blows by hand as before ({@code SmeltingGameTest} smelts in one that was never formed).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BloomeryFormGameTest {
    private static final ResourceLocation BLOOMERY_3 = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bloomery_3");
    private static final GameProfile SMITH =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-00000000c0f4"), "bloomery_form_test");

    private BloomeryFormGameTest() {}

    @GameTest(template = "empty", batch = "exile_form_bloomery", timeoutTicks = 1800)
    public static void aFormedBloomeryChargesPumpsAndTaps(GameTestHelper h) {
        if (!FormGameTest.placeable(BLOOMERY_3)) {
            ExileCore.LOGGER.warn("BloomeryFormGameTest skipped: {} is not placeable here", BLOOMERY_3);
            h.succeed();
            return;
        }
        FormGameTest.Frame f = FormGameTest.build(h, BLOOMERY_3, FormGameTest.hammer());
        ServerLevel level = h.getLevel();
        ServerPlayer p = FakePlayerFactory.get(level, SMITH);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        // The helpers below put each tool in the main hand and empty it after, and handOn empties it before every tap.
        // What the hearth hands over goes to the first free slot, so with the hand on slot 0 each tapped ingot was
        // wiped by the next tick's tap and the count never passed 1. The hand works from the last hotbar slot instead.
        p.getInventory().selected = 8;
        BlockPos hearthAt = hearth(h, f);
        BlastFurnaceBlockEntity be = (BlastFurnaceBlockEntity) h.getBlockEntity(hearthAt);
        be.scan();
        h.assertTrue(be.height() == 3, "the built shaft reads " + be.height() + " high before forming");

        h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "a whole three-high bloomery did not form");
        if (!(h.getBlockEntity(f.controller()) instanceof FormedMasterBlockEntity master)) {
            h.fail("no master after forming the bloomery");
            return;
        }
        h.assertTrue(BloomeryPanel.hearth(master).orElse(null) == be, "the formed bloomery lost its kept hearth");
        h.assertTrue(FormedGlow.glows(master.definition()), "a formed bloomery's shaft doesn't glow");
        be.scan();
        h.assertTrue(be.height() == 3, "the formed shaft reads " + be.height() + " high: its walls no longer count");

        be.stoke(16 * 3200);   // fuel banked directly: a Core run may load no coke item (as SmeltingGameTest)
        FormGameTest.useOn(level, master.worldPos(first(master, BloomeryForm.THROAT)), p, new ItemStack(Items.RAW_IRON, 2));
        h.assertTrue(be.chargeCount() == 2, "the throat charged " + be.chargeCount() + " of 2 raw iron");
        h.assertTrue(be.chargeView().size() == 1, "the charge the shaft draws is " + be.chargeView());
        BlockPos bellows = master.worldPos(first(master, BloomeryForm.BELLOWS));
        BlockPos taphole = h.absolutePos(hearthAt);
        boolean[] pumping = {true};
        h.onEachTick(() -> {
            if (pumping[0] && h.getTick() % 50 == 0)
                FormGameTest.useOn(level, bellows, p, new ItemStack(AlchemyRegistry.BELLOWS.get()));
        });
        h.startSequence()
                .thenWaitUntil(() -> {
                    FormGameTest.handOn(level, taphole, p);   // tap whatever is done
                    int ingots = p.getInventory().countItem(Items.IRON_INGOT);
                    h.assertTrue(ingots == 2, "tapped " + ingots + " iron ingots at " + Math.round(be.celsius()) + " C");
                })
                .thenExecute(() -> {
                    pumping[0] = false;
                    // breaking a wall unforms it; walled again, it is a shaft and blows by hand as before
                    BlockState wall = f.placed().get(f.struck());
                    level.destroyBlock(h.absolutePos(f.struck()), true);
                    h.assertBlockNotPresent(FormRegistry.MASTER.get(), f.controller());
                    h.assertBlockPresent(SmeltingRegistry.BLAST_FURNACE.get(), hearthAt);
                    h.killAllEntitiesOfClass(ItemEntity.class);
                    h.setBlock(f.struck(), wall);
                    be.scan();
                    h.assertTrue(be.height() == 3, "the unformed shaft reads " + be.height() + " high");
                    h.assertTrue(be.pump(com.cybersicilian.exile_core.work.Worker.of(p)), "the unformed shaft would not take the bellows by hand");
                    FormGameTest.clear(h, f);
                })
                .thenSucceed();
    }

    /** The kept hearth in the frame's bounds. */
    private static BlockPos hearth(GameTestHelper h, FormGameTest.Frame f) {
        var b = f.bounds();
        for (int x = b.minX(); x <= b.maxX(); x++)
            for (int y = b.minY(); y <= b.maxY(); y++)
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    BlockPos at = f.controller().offset(x, y, z);
                    if (h.getBlockState(at).is(SmeltingRegistry.BLAST_FURNACE.get())) return at;
                }
        throw new IllegalStateException("bloomery_3 built no hearth");
    }

    private static FormLayout.PartCell first(FormedMasterBlockEntity master, String part) {
        return master.layout().cellsOf(part).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("the formed bloomery has no " + part));
    }
}
