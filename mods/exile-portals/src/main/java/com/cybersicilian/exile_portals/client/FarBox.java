package com.cybersicilian.exile_portals.client;

import com.cybersicilian.exile_portals.far.BoxPlan;
import com.cybersicilian.exile_portals.net.Payloads;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * The client's copy of a far box: sections and their light, readable as a {@link BlockAndTintGetter} so vanilla's
 * block renderer can mesh it. No ClientLevel, no chunk manager: outside the box is air in the dark.
 */
public final class FarBox implements BlockAndTintGetter {
    public final Payloads.Open open;
    final LevelChunkSection[] sections;
    final DataLayer[] sky, block;
    int received;
    private final Registry<Biome> biomes;

    FarBox(Payloads.Open open) {
        this.open = open;
        int n = open.plan().sectionCount();
        sections = new LevelChunkSection[n];
        sky = new DataLayer[n];
        block = new DataLayer[n];
        biomes = Minecraft.getInstance().level.registryAccess().registryOrThrow(Registries.BIOME);
    }

    /** The section index of section coordinates, or -1 outside the box. */
    int index(int sx, int sy, int sz) {
        return open.plan().index(sx, sy, sz);
    }

    void accept(Payloads.Section s) {
        int i = index(s.x(), s.y(), s.z());
        if (i < 0) return;
        LevelChunkSection sec = new LevelChunkSection(biomes);
        sec.read(new FriendlyByteBuf(Unpooled.wrappedBuffer(s.states())));
        if (sections[i] == null) received++;
        sections[i] = sec;
        sky[i] = s.sky().length == 0 ? null : new DataLayer(s.sky());
        block[i] = s.block().length == 0 ? null : new DataLayer(s.block());
    }

    /** New light for a section already here (a block change moved it); its blocks are untouched. */
    void light(Payloads.Light l) {
        int i = index(l.x(), l.y(), l.z());
        if (i < 0) return;
        sky[i] = l.sky().length == 0 ? null : new DataLayer(l.sky());
        block[i] = l.block().length == 0 ? null : new DataLayer(l.block());
    }

    boolean complete() { return received == sections.length; }

    void set(BlockPos pos, BlockState state) {
        int i = index(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ()));
        if (i >= 0 && sections[i] != null) sections[i].setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state, false);
    }

    private int at(BlockPos pos) {
        return index(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        int i = at(pos);
        return i < 0 || sections[i] == null ? Blocks.AIR.defaultBlockState()
                : sections[i].getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
    }

    @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }

    @Override public @Nullable BlockEntity getBlockEntity(BlockPos pos) { return null; }

    @Override public int getHeight() { return 384; }

    @Override public int getMinBuildHeight() { return -64; }

    /** Vanilla's ClientLevel shade for a dimension without constant ambient light. */
    @Override
    public float getShade(Direction d, boolean shade) {
        if (!shade) return 1.0F;
        return switch (d) {
            case DOWN -> 0.5F;
            case UP -> 1.0F;
            case NORTH, SOUTH -> 0.8F;
            case WEST, EAST -> 0.6F;
        };
    }

    @Override public LevelLightEngine getLightEngine() { return Minecraft.getInstance().level.getLightEngine(); }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        int i = at(pos);
        DataLayer d = i < 0 ? null : (layer == LightLayer.SKY ? sky[i] : block[i]);
        if (d == null) return layer == LightLayer.SKY && open.sky() && i < 0 ? 15 : 0;
        return d.get(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
    }

    @Override
    public int getRawBrightness(BlockPos pos, int amount) {
        return Math.max(getBrightness(LightLayer.SKY, pos) - amount, getBrightness(LightLayer.BLOCK, pos));
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        int i = at(pos);
        if (i < 0 || sections[i] == null) return resolver.getColor(biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS), pos.getX(), pos.getZ());
        Biome b = sections[i].getNoiseBiome((pos.getX() & 15) >> 2, (pos.getY() & 15) >> 2, (pos.getZ() & 15) >> 2).value();
        return resolver.getColor(b, pos.getX(), pos.getZ());
    }
}
