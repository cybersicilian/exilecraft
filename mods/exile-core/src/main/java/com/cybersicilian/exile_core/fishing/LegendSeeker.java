package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Legend Seeker (Fishing 90, Angler, #1153): legendary fish leave signs. Ian (30 Nov): the two biome legendaries
 * (coelacanth and shooting starfish, Tide's deep-ocean fish) are a vanilla map mark; the other five show as ripples and
 * a glint on their water. Crouch with a filled map to look for these signs. Legend Seeker spots them in passing.
 * <ul>
 *   <li>Mark: whenever such an angler lands a catch in the Overworld, each filled map they carry without it gets the
 *       {@code exile_core:legend} mark on the nearest deep ocean ({@code #minecraft:is_deep_ocean}, as Tide's data
 *       binds both fish). The atlas (#520) shows it for maps it holds once they have it.</li>
 *   <li>Signs: every {@value #SIGN_TICKS} ticks a few water columns near the angler are looked at; where one of the
 *       five bites ({@link #SIGNS}, mirroring Tide's fish data: their depth and dimension, none keeps an hour) a splash
 *       and a glint are sent to that angler alone. Midas fish also needs luck 5, which the sign doesn't show.</li>
 * </ul>
 */
public final class LegendSeeker {
    public static final String NODE = "fishing.legend_seeker";
    /** The map mark's key on a map: one mark for the deep ocean both biome legendaries share. */
    public static final String MARK = ExileCore.MODID + ":legend/deep_ocean";
    static final int SIGN_TICKS = 40, SIGN_REACH = 16, SIGN_TRIES = 4, SEARCH_RADIUS = 2400;

    public static final DeferredRegister<MapDecorationType> DECORATIONS = DeferredRegister.create(Registries.MAP_DECORATION_TYPE, ExileCore.MODID);
    public static final DeferredHolder<MapDecorationType, MapDecorationType> LEGEND = DECORATIONS.register("legend",
            () -> new MapDecorationType(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "legend"), true,
                    MapDecorationType.NO_MAP_COLOR, false, false));

    /**
     * Where one of the five shows: water in {@code dim} with its surface between {@code minY} and {@code maxY}, or
     * (for void fish) a column open down to the void, whose surface is {@code voidAbove} blocks over the world's
     * floor (Tide's default fishable void heights: Overworld -6, End 50).
     */
    record Sign(ResourceKey<Level> dim, int minY, int maxY, @Nullable Integer voidAbove) {}

    static final List<Sign> SIGNS = List.of(
            new Sign(Level.OVERWORLD, 20, 30, null),                          // devil's hole pupfish
            new Sign(Level.OVERWORLD, Integer.MIN_VALUE, 40, null),           // midas fish
            new Sign(Level.OVERWORLD, 0, 0, -6),                              // alpha fish
            new Sign(Level.END, 0, 0, 50));                                   // voidseeker, dragon fish

    private LegendSeeker() {}

    public static void init(IEventBus modBus) {
        DECORATIONS.register(modBus);
        NeoForge.EVENT_BUS.addListener(LegendSeeker::onFished);
        NeoForge.EVENT_BUS.addListener(LegendSeeker::onTick);
    }

    private static void onFished(ItemFishedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) mark(p);
    }

    private static boolean watching(ServerPlayer p) {
        return p.isShiftKeyDown() && p.isHolding(Items.FILLED_MAP) || ExileSkills.has(p, NODE);
    }

    /** Mark each blank map with the nearest deep ocean. */
    public static int mark(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD || !watching(p)) return 0;
        List<ItemStack> maps = Stream.concat(p.getInventory().items.stream(), p.getInventory().offhand.stream())
                .filter(LegendSeeker::lacksMark).toList();
        if (maps.isEmpty()) return 0;
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(b -> b.is(BiomeTags.IS_DEEP_OCEAN), p.blockPosition(),
                SEARCH_RADIUS, 32, 64);
        if (found == null) return 0;
        BlockPos at = found.getFirst();
        MapDecorations.Entry entry = new MapDecorations.Entry(LEGEND, at.getX(), at.getZ(), 0f);
        maps.forEach(m -> m.update(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY, d -> d.withDecoration(MARK, entry)));
        return maps.size();
    }

    static boolean lacksMark(ItemStack stack) {
        return stack.is(Items.FILLED_MAP) && !stack.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY).decorations().containsKey(MARK);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % SIGN_TICKS != 0 || !watching(p)) return;
        ServerLevel level = p.serverLevel();
        for (Sign sign : SIGNS) {
            if (sign.dim() != level.dimension()) continue;
            for (int i = 0; i < SIGN_TRIES; i++) {
                BlockPos column = p.blockPosition().offset(p.getRandom().nextIntBetweenInclusive(-SIGN_REACH, SIGN_REACH), 0,
                        p.getRandom().nextIntBetweenInclusive(-SIGN_REACH, SIGN_REACH));
                if (!level.hasChunkAt(column)) continue;
                BlockPos at = signAt(level, column, sign);
                if (at != null) {
                    show(level, p, at, sign.voidAbove() == null ? ParticleTypes.FISHING : ParticleTypes.REVERSE_PORTAL);
                    chart(p, level, at, sign);
                    break;
                }
            }
        }
    }

    /** One stable mark per habitat per chart. Never chart a different dimension or change a locked map. */
    private static void chart(ServerPlayer p, ServerLevel level, BlockPos at, Sign sign) {
        String key = ExileCore.MODID + ":legend/sign_" + SIGNS.indexOf(sign);
        for (ItemStack stack : p.getHandSlots()) {
            if (!stack.is(Items.FILLED_MAP) || stack.getOrDefault(DataComponents.MAP_DECORATIONS,
                    MapDecorations.EMPTY).decorations().containsKey(key)) continue;
            var map = net.minecraft.world.item.MapItem.getSavedData(stack,level);
            if (map == null || map.locked || map.dimension != level.dimension()) continue;
            int bound = 63 << map.scale;
            if (Math.abs(at.getX()-map.centerX)>bound || Math.abs(at.getZ()-map.centerZ)>bound) continue;
            var entry = new MapDecorations.Entry(LEGEND, at.getX(), at.getZ(), 0f);
            stack.update(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY, d -> d.withDecoration(key, entry));
        }
    }

    /** Where {@code sign} shows in {@code column} (from the angler's height down), or null. */
    static @Nullable BlockPos signAt(ServerLevel level, BlockPos column, Sign sign) {
        if (sign.voidAbove() != null) {
            int surface = level.getMinBuildHeight() + sign.voidAbove();
            for (BlockPos q = column; q.getY() >= level.getMinBuildHeight(); q = q.below()) if (!level.getBlockState(q).isAir()) return null;
            return new BlockPos(column.getX(), surface, column.getZ());
        }
        for (BlockPos q = column.above(8); q.getY() > column.getY() - 24; q = q.below()) {
            if (level.getFluidState(q).is(FluidTags.WATER) && !level.getFluidState(q.above()).is(FluidTags.WATER)) {
                return q.getY() >= sign.minY() && q.getY() <= sign.maxY() ? q : null;
            }
        }
        return null;
    }

    private static void show(ServerLevel level, ServerPlayer p, BlockPos at, ParticleOptions ripple) {
        double x = at.getX() + 0.5, y = at.getY() + 1.0, z = at.getZ() + 0.5;
        level.sendParticles(p, ripple, true, x, y, z, 8, 0.4, 0.0, 0.4, 0.02);
        level.sendParticles(p, ParticleTypes.END_ROD, true, x, y + 0.2, z, 1, 0.1, 0.1, 0.1, 0.0);
    }
}
