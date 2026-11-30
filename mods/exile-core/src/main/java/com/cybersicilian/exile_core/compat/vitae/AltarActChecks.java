package com.cybersicilian.exile_core.compat.vitae;

import com.breakinblocks.neovitae.common.blockentity.AraVitaeTile;
import com.breakinblocks.neovitae.common.event.AraVitaeCraftEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Blood altar body of {@code StationXpGameTest} (#1030); only loaded when Neo Vitae is. The altar's own craft event is
 * posted for a real altar with the tender standing by: filling one with blood headless is not what is under test.
 */
public final class AltarActChecks {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private AltarActChecks() {}

    public static void placeAltar(GameTestHelper helper) {
        helper.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("neovitae", "ara_vitae")));
    }

    public static void craft(GameTestHelper helper, ServerPlayer p) {
        if (!(helper.getBlockEntity(AT) instanceof AraVitaeTile altar)) throw new GameTestAssertException("No blood altar");
        BlockPos abs = helper.absolutePos(AT);
        p.teleportTo(abs.getX() + 2.5, abs.getY(), abs.getZ() + 0.5);
        NeoForge.EVENT_BUS.post(new AraVitaeCraftEvent.Crafting(altar, null, new ItemStack(Items.STONE), new ItemStack(Items.STONE)));
    }
}
