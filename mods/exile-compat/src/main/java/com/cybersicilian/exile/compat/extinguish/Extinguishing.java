package com.cybersicilian.exile.compat.extinguish;

import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Optional;

/**
 * Flames die where the air will not feed them. A burning block ({@link #BURNS}) placed in a biome tagged
 * {@link #SNUFFS_FLAMES} (the Aether's {@code #aether:ultracold}) is put out at once ({@link Snuffed#unlit}); one with no
 * unlit form will not place. The Aether's own recipes handle vanilla's candles, campfire and jack o'lantern, and
 * Enhanced Extinguishing its torch, wall torch and lantern; this covers every other mod's. Igniters ({@link #IGNITERS})
 * are banned there by the Aether's item ban recipe ({@code data/exile_compat/recipe/aether/igniters_ban.json}) and
 * cannot relight a {@link SnuffedBlock}.
 */
public final class Extinguishing {
    public static final TagKey<Block> BURNS = TagKey.create(Registries.BLOCK, id("burns"));
    public static final TagKey<Biome> SNUFFS_FLAMES = TagKey.create(Registries.BIOME, id("snuffs_flames"));
    public static final TagKey<Item> IGNITERS = TagKey.create(Registries.ITEM, id("igniters"));

    public enum Outcome { NONE, PUT_OUT, REFUSED }

    private Extinguishing() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, path);
    }

    public static boolean snuffsFlames(LevelReader level, BlockPos pos) {
        return level.getBiome(pos).is(SNUFFS_FLAMES);
    }

    /** Puts out the burning block at {@code pos}, wherever it is; REFUSED when it has no unlit form. */
    public static Outcome putOut(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(BURNS)) return Outcome.NONE;
        Optional<BlockState> unlit = Snuffed.unlit(state);
        if (unlit.isEmpty()) return Outcome.REFUSED;
        if (unlit.get() == state) return Outcome.NONE;
        level.setBlock(pos, unlit.get(), Block.UPDATE_ALL);
        return Outcome.PUT_OUT;
    }

    /** NeoForge bus: a placement in a flameless biome. */
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !snuffsFlames(level, event.getPos())) return;
        if (putOut(level, event.getPos()) == Outcome.REFUSED) {
            event.setCanceled(true);
            if (event.getEntity() instanceof Player player) {
                player.displayClientMessage(Component.translatable("exile_compat.extinguish.too_thin"), true);
            }
        }
    }
}
