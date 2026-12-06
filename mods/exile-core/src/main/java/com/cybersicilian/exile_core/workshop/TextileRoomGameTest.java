package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The textile room (#1188): the room joins by tag around the loom (storage through a block touching it); dyeing at a
 * dye vat in the room pays Tailoring XP, and a vat out of the room, or a plain water cauldron in it, pays nothing. The
 * vat case needs Amendments ({@code -PwithAmendments}); without it, it logs and passes. It calls the hook
 * {@code mixin/DyeVatMixin} reaches; the mixin itself is seen working only in the pack.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TextileRoomGameTest {
    private TextileRoomGameTest() {}

    private static final BlockPos LOOM = new BlockPos(2, 1, 2);

    /** Chipped's loom table, the room's hub (#2413); air without Chipped. */
    private static Block loomTable() {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("chipped", "loom_table"));
    }

    private static boolean noLoomTable(GameTestHelper h) {
        if (loomTable() != Blocks.AIR) return false;
        ExileCore.LOGGER.info("TextileRoomGameTest: no loom table without Chipped; run with -PwithChipped");
        h.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void theRoomJoinsByTagAroundTheLoom(GameTestHelper h) {
        if (noLoomTable(h)) return;
        h.setBlock(LOOM, loomTable());
        h.setBlock(LOOM.east(), Blocks.BARREL);
        h.setBlock(LOOM.east(2), Blocks.CHEST);   // touches the barrel, not the loom
        Workshop.Layout room = TextileRoom.room(h.getLevel(), h.absolutePos(LOOM.east(2)));
        h.assertTrue(room.has(TextileRoom.LOOM), "from the far shelf, the room has its loom: " + room.kinds());
        h.assertTrue(room.has(WorkshopScanner.STORAGE), "the shelves join the room: " + room.kinds());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void dyeingAtAVatInTheRoomPaysTailoring(GameTestHelper h) {
        Block vat = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("amendments", "dye_cauldron"));
        if (noLoomTable(h)) return;
        if (vat == Blocks.AIR) {
            ExileCore.LOGGER.info("TextileRoomGameTest: no dye vat without Amendments; run with -PwithAmendments");
            h.succeed();
            return;
        }
        ServerPlayer p = MockPlayers.join(h, "exile_dyer");
        try {
            h.setBlock(LOOM.above(3), vat);   // no loom touches it
            BlockPos out = h.absolutePos(LOOM.above(3));
            h.assertFalse(TextileRoom.dyed(p, h.getLevel(), out, h.getLevel().getBlockState(out)), "a vat with no loom pays nothing");

            h.setBlock(LOOM, loomTable());
            h.setBlock(LOOM.west(), Blocks.WATER_CAULDRON);
            BlockPos water = h.absolutePos(LOOM.west());
            h.assertFalse(TextileRoom.dyed(p, h.getLevel(), water, h.getLevel().getBlockState(water)), "a water cauldron is no dye vat");

            h.setBlock(LOOM.east(), vat);
            BlockPos in = h.absolutePos(LOOM.east());
            long before = ExileXp.of(p).xp(Skill.TAILORING);
            h.assertTrue(TextileRoom.dyed(p, h.getLevel(), in, h.getLevel().getBlockState(in)), "the room's vat pays");
            h.assertTrue(ExileXp.of(p).xp(Skill.TAILORING) > before, "dyeing in the textile room trains Tailoring");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
