package com.cybersicilian.exile_core.vanity.dye;

import static net.minecraft.world.item.DyeColor.*;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Mordants on placed cloth and blocks (#985, docs/dyes.md § Mordants on blocks). A mordant used on a placed block of
 * one of the 16 colours shifts it within the 16, as the salt does to the dye in the cloth: alum lifts it (red to pink,
 * blue to light blue, grey to light grey), green vitriol saddens it (yellow to green, as weld and iron make olive;
 * pink to red; brown to black, as tannin and iron make ink), tannin browns it (yellow to orange, red to brown). One
 * mordant per block, the block keeps its state (a lit candle stays lit, a pane its sides), and it pays Dyeing
 * ({@link #ACT}). A colour the mordant does not move is left alone and the mordant is kept. Nacre has no block shift:
 * its sheen is drawn, and blocks take no drawn looks (paint's rule).
 *
 * <p>Colours stay the 16 (docs/dyes.md § Three layers of colour). The families are vanilla's {@code <colour>_<family>}
 * blocks; beds, banners and shulker boxes hold block entities or two halves and are left out.
 */
public final class Mordanting {
    private Mordanting() {}

    /** The act_xp row a mordanting pays (Dyeing). */
    public static final ResourceLocation ACT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mordant");

    /** Vanilla's families whose blocks come in the 16 colours as {@code minecraft:<colour>_<family>}. */
    private static final List<String> FAMILIES = List.of("wool", "carpet", "concrete", "concrete_powder", "terracotta",
            "glazed_terracotta", "stained_glass", "stained_glass_pane", "candle");

    /** The block mordants: the same salts as the wearable finishes (docs/progression/dyes.json "mordants"). */
    public enum Mordant {
        /** Alum fixes the dye and lifts it: lighter, cleaner. */
        BRIGHT("exile_core:alum", Map.ofEntries(
                Map.entry(BLACK, GRAY), Map.entry(GRAY, LIGHT_GRAY), Map.entry(LIGHT_GRAY, WHITE),
                Map.entry(BROWN, ORANGE), Map.entry(RED, PINK), Map.entry(PURPLE, MAGENTA), Map.entry(MAGENTA, PINK),
                Map.entry(BLUE, LIGHT_BLUE), Map.entry(CYAN, LIGHT_BLUE), Map.entry(GREEN, LIME))),
        /** Green vitriol saddens it: darker, duller. */
        DEEP("chemlib:iron_ii_sulfate_dust", Map.ofEntries(
                Map.entry(WHITE, LIGHT_GRAY), Map.entry(LIGHT_GRAY, GRAY), Map.entry(GRAY, BLACK),
                Map.entry(PINK, RED), Map.entry(MAGENTA, PURPLE), Map.entry(LIGHT_BLUE, BLUE), Map.entry(CYAN, BLUE),
                Map.entry(LIME, GREEN), Map.entry(YELLOW, GREEN), Map.entry(ORANGE, BROWN), Map.entry(RED, BROWN),
                Map.entry(BROWN, BLACK))),
        /** Tannin browns it: warm, tea-stained. */
        AGED("exile_core:tannin", Map.ofEntries(
                Map.entry(YELLOW, ORANGE), Map.entry(ORANGE, BROWN), Map.entry(RED, BROWN), Map.entry(PINK, ORANGE),
                Map.entry(LIME, GREEN)));

        private final ResourceLocation item;
        private final Map<DyeColor, DyeColor> shifts;

        Mordant(String item, Map<DyeColor, DyeColor> shifts) {
            this.item = ResourceLocation.parse(item);
            this.shifts = shifts;
        }

        /** The colour {@code c} becomes under this mordant ({@code c} itself when it does not move). */
        public DyeColor shift(DyeColor c) { return shifts.getOrDefault(c, c); }

        /** The mordant {@code stack} is, or null. */
        @Nullable
        public static Mordant of(ItemStack stack) {
            if (stack.isEmpty()) return null;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            for (Mordant m : values()) if (m.item.equals(id)) return m;
            return null;
        }
    }

    /** {@code state} shifted by {@code m}, with its properties kept; null when it is no coloured block or does not move. */
    @Nullable
    public static BlockState shifted(BlockState state, Mordant m) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) return null;
        for (DyeColor c : DyeColor.values()) {
            for (String family : FAMILIES) {
                if (!id.getPath().equals(c.getName() + "_" + family)) continue;
                DyeColor to = m.shift(c);
                if (to == c) return null;
                Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(to.getName() + "_" + family));
                return b == Blocks.AIR ? null : b.withPropertiesOf(state);
            }
        }
        return null;
    }

    /** A mordant used on a placed coloured block shifts it (server side; the client sends the use as usual). */
    static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !(e.getLevel() instanceof ServerLevel level)) return;
        ItemStack held = e.getItemStack();
        Mordant m = Mordant.of(held);
        if (m == null) return;
        BlockPos pos = e.getPos();
        BlockState to = shifted(level.getBlockState(pos), m);
        if (to == null) return;
        level.setBlock(pos, to, Block.UPDATE_ALL);
        held.consume(1, p);
        level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 0.9F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, to),
                pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0);
        ActXpTable.award(p, ACT, null, 0);
        p.swing(e.getHand(), true);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
