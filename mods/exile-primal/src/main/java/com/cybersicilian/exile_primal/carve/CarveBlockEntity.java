package com.cybersicilian.exile_primal.carve;

import com.cybersicilian.exile_primal.PrimalRegistry;
import com.cybersicilian.exile_primal.Worksite;
import com.cybersicilian.exile_primal.api.PrimalHooks;
import com.cybersicilian.exile_primal.data.PrimalTables;
import com.cybersicilian.primal.rules.Carve;
import com.cybersicilian.primal.rules.Grid;
import com.cybersicilian.primal.rules.Voxels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A piece being carved ({@link Carve}): which surface (knapping, whittling, stone carving), the voxels left, the stock
 * it was laid from, its material, the block it is drawn with, and the pattern being worked. The voxels, the display
 * block and the pattern's shape go to the client for the renderer and the ghost.
 */
public class CarveBlockEntity extends BlockEntity {
    private ResourceLocation surface = PrimalTables.FORGING;
    private long[] work = Carve.full(1);
    private ItemStack source = ItemStack.EMPTY;
    private String material = "";
    private Block display = Blocks.STONE;
    @Nullable
    private ResourceLocation pattern;
    /** The chosen pattern's layers (empty when none is chosen): the client draws its ghost. */
    private long[] patternLayers = new long[0];
    /** Set when the piece is done or spoiled, so removing the block gives nothing back. */
    boolean spent;

    public CarveBlockEntity(BlockPos pos, BlockState state) {
        super(PrimalRegistry.CARVING_BE.get(), pos, state);
    }

    public long[] work() {
        return work;
    }

    public long[] patternLayers() {
        return patternLayers;
    }

    public Block display() {
        return display;
    }

    public ResourceLocation surfaceId() {
        return surface;
    }

    ItemStack source() {
        return source.copy();
    }

    boolean untouched() {
        return Carve.untouched(work);
    }

    /** The piece's height in layers (its tallest column, at least 1). */
    public int height() {
        int h = 1;
        for (int y = 0; y < work.length; y++) {
            if (work[y] != 0) {
                h = y + 1;
            }
        }
        return h;
    }

    /** Sets up a freshly laid piece. */
    void lay(ItemStack stock, PrimalTables.Stock row, PrimalTables.Surface s) {
        this.surface = s.id();
        this.source = stock.copyWithCount(1);
        this.material = row.material();
        this.display = row.display();
        this.work = Carve.full(s.layers());
        this.pattern = null;
        this.patternLayers = new long[0];
        sync();
    }

    @Nullable
    private PrimalTables.Surface surfaceRow() {
        return PrimalTables.surface(surface);
    }

    /** Sneak-use: turns to the next pattern this piece can still become, and shows its ghost. */
    void cycle(ServerPlayer player) {
        List<PrimalTables.Pattern> patterns = PrimalTables.patterns(surface, material);
        int current = indexOf(patterns, pattern);
        int next = Carve.next(work, shapes(patterns), current);
        if (next < 0) {
            PrimalHooks.feedback().no(player, worldPosition);
            return;
        }
        choose(patterns.get(next));
        PrimalHooks.feedback().show(player, worldPosition, preview(patterns.get(next)));
        level.playSound(null, worldPosition, display.defaultBlockState().getSoundType().getStepSound(),
                SoundSource.BLOCKS, 0.4F, 1.4F);
    }

    private ItemStack preview(PrimalTables.Pattern p) {
        return p.result().preview(level.registryAccess(), material);
    }

    /** A stroke at column (x, z); true when it took something (and so the tool wears). */
    boolean strike(ServerPlayer player, int x, int z) {
        ServerLevel server = (ServerLevel) level;
        PrimalTables.Surface s = surfaceRow();
        if (s == null) {
            PrimalHooks.feedback().no(player, worldPosition);
            return false;
        }
        List<PrimalTables.Pattern> patterns = PrimalTables.patterns(surface, material);
        PrimalTables.Pattern chosen = pattern == null ? null : PrimalTables.pattern(pattern);
        if (chosen == null || !chosen.surface().equals(surface)) {
            // The first stroke picks the pattern: the first on the wheel that does not keep what it takes.
            int i = Carve.choose(work, shapes(patterns), x, z);
            if (i < 0) {
                PrimalHooks.feedback().no(player, worldPosition);
                return false;
            }
            chosen = patterns.get(i);
            choose(chosen);
        }
        Carve.Stroke stroke = Carve.strike(work, chosen.shape(), x, z);
        if (stroke.outcome() == Carve.Outcome.EMPTY) {
            return false;
        }
        double v = 1.0 / Grid.SIZE;
        double cx = worldPosition.getX() + (x + 0.5) * v;
        double cy = worldPosition.getY() + (stroke.y() + 1) * v;
        double cz = worldPosition.getZ() + (z + 0.5) * v;
        ParticleOptions dust = particle(s);
        switch (stroke.outcome()) {
            case CARVED -> {
                work = stroke.work();
                Worksite.play(server, worldPosition, s.sounds().hit(), 0.7F, 0.9F + server.random.nextFloat() * 0.4F);
                server.sendParticles(dust, cx, cy, cz, 5, 0.03, 0.02, 0.03, 0.05);
                fling(server, dust, cx, cy, cz);
                sync();
            }
            case RUINED -> {
                spent = true;
                Worksite.play(server, worldPosition, s.sounds().ruin(), 1.0F, 0.6F);
                server.sendParticles(dust, worldPosition.getX() + 0.5, cy, worldPosition.getZ() + 0.5, 30,
                        0.3, 0.05, 0.3, 0.1);
                server.removeBlock(worldPosition, false);
            }
            case DONE -> {
                spent = true;
                ItemStack out = chosen.result().make(server.registryAccess(), material);
                Worksite.play(server, worldPosition, s.sounds().done(), 0.8F, 1.5F);
                server.sendParticles(dust, worldPosition.getX() + 0.5, cy, worldPosition.getZ() + 0.5, 12,
                        0.25, 0.03, 0.25, 0.05);
                server.removeBlock(worldPosition, false);
                if (!out.isEmpty()) {
                    Worksite.give(player, out);
                    PrimalHooks.feedback().done(server, worldPosition);
                    Worksite.finished(player, surface, chosen.id(), out, s.effort() * Math.max(1, chosen.shape().height()),
                            s.skill());
                }
            }
            default -> {
            }
        }
        return true;
    }

    /** What flies off: the stock's own block, or (whittling) shavings of it. */
    private ParticleOptions particle(PrimalTables.Surface s) {
        BlockState look = display.defaultBlockState();
        return switch (s.particle()) {
            case "item" -> new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, source.isEmpty()
                    ? new ItemStack(display) : source.copyWithCount(1));
            default -> new BlockParticleOption(ParticleTypes.BLOCK, look);
        };
    }

    /** A few chips flung up and away from the piece's centre (the renderer draws the taken voxel flying). */
    private void fling(ServerLevel server, ParticleOptions dust, double cx, double cy, double cz) {
        double ox = cx - (worldPosition.getX() + 0.5);
        double oz = cz - (worldPosition.getZ() + 0.5);
        for (int i = 0; i < 3; i++) {
            server.sendParticles(dust, cx, cy, cz, 0, ox * 0.6 + (server.random.nextDouble() - 0.5) * 0.12,
                    0.18 + server.random.nextDouble() * 0.1, oz * 0.6 + (server.random.nextDouble() - 0.5) * 0.12, 1.0);
        }
    }

    private void choose(PrimalTables.Pattern p) {
        pattern = p.id();
        patternLayers = p.shape().layers();
        sync();
    }

    private static int indexOf(List<PrimalTables.Pattern> patterns, @Nullable ResourceLocation id) {
        for (int i = 0; i < patterns.size(); i++) {
            if (patterns.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static List<Voxels> shapes(List<PrimalTables.Pattern> patterns) {
        List<Voxels> out = new ArrayList<>(patterns.size());
        for (PrimalTables.Pattern p : patterns) {
            out.add(p.shape());
        }
        return out;
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeShared(tag);
        tag.putString("material", material);
        if (pattern != null) {
            tag.putString("pattern", pattern.toString());
        }
        if (!source.isEmpty()) {
            tag.put("source", source.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("surface")) {
            surface = ResourceLocation.parse(tag.getString("surface"));
        }
        long[] w = tag.getLongArray("work");
        work = w.length > 0 ? w : Carve.full(1);
        patternLayers = tag.getLongArray("pattern_layers");
        display = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(
                tag.contains("display") ? tag.getString("display") : "minecraft:stone"));
        if (tag.contains("material")) {
            material = tag.getString("material");
        }
        if (tag.contains("pattern")) {
            pattern = ResourceLocation.tryParse(tag.getString("pattern"));
        }
        if (tag.contains("source")) {
            source = ItemStack.parse(registries, tag.getCompound("source")).orElse(ItemStack.EMPTY);
        }
    }

    /** What the client needs to draw the piece. */
    private void writeShared(CompoundTag tag) {
        tag.putString("surface", surface.toString());
        tag.putLongArray("work", work);
        tag.putLongArray("pattern_layers", patternLayers);
        tag.putString("display", BuiltInRegistries.BLOCK.getKey(display).toString());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
