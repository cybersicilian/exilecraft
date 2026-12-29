package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile_core.api.WorkPreview;
import com.cybersicilian.exile_core.hints.ScenePose;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_tinkers.act0.WorkTarget;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A knapping surface's work: which chips are left ({@link KnapGrid}), the stone it was laid from, the Tinkers
 * material its heads are made of, and the head being worked. The chips, the display block and the chosen head's
 * mask go to the client for the renderer; the pattern table itself stays on the server.
 * Wood and bone are cut at the pixel instead, on a carving ({@code act0/carving}).
 */
@KeepsState.Exempt("A worksite: a stone laid down to knap; breaking it returns the stone.")
public class KnapSurfaceBlockEntity extends BlockEntity implements ScenePose, WorkPreview {
    /** Smithing XP for a finished head (five times for the first of each kind, Core's "first" rule). */
    static final double XP_PER_HEAD = 6.0;
    /** Knapping trains Smithing only at its lowest levels; past this it gives nothing. */
    static final int XP_LEVEL_CAP = 10;

    private long chips = KnapGrid.FULL;
    private ItemStack source = ItemStack.EMPTY;
    private String material = "";
    private Block display = Blocks.STONE;
    @Nullable
    private ResourceLocation pattern;
    /** The chosen head's kept chips (0 when none is chosen): the client draws its outline. */
    private long patternMask;
    private final WorkTarget target = new WorkTarget();

    public KnapSurfaceBlockEntity(BlockPos pos, BlockState state) {
        super(Act0.KNAP_SURFACE_ENTITY.get(), pos, state);
    }

    public long chips() {
        return chips;
    }

    /** Client side: the head being knapped, in the stone, for the renderer to show; empty before one is chosen. */
    @Override
    public ItemStack target() {
        return target.stack();
    }

    public long patternMask() {
        return patternMask;
    }

    public Block display() {
        return display;
    }

    ItemStack source() {
        return source.copy();
    }

    boolean untouched() {
        return chips == KnapGrid.FULL;
    }

    /** Sets up a freshly laid surface. */
    void lay(ItemStack stone, KnapTable.Stone row) {
        lay(stone, row, KnapTable.materialOf(row, stone));
    }

    /** As {@link #lay(ItemStack, KnapTable.Stone)}, of a material already read ({@link KnapTable#materialOf}). */
    void lay(ItemStack stone, KnapTable.Stone row, String material) {
        this.source = stone.copyWithCount(1);
        this.material = material;
        this.display = row.display();
        this.chips = KnapGrid.FULL;
        this.pattern = null;
        this.target.clear();
        this.patternMask = 0;
        sync();
    }

    /**
     * Ponder (#2544): a stone laid as a sneak-use lays it, then a hammerstone's beat shows the first head this stone
     * makes struck free, every chip outside it gone.
     */
    @Override
    public boolean pose(ItemStack used) {
        if (source.isEmpty()) {
            Optional<KnapTable.Stone> row = KnapTable.stoneFor(used).filter(KnapTable.Stone::knappable);
            row.ifPresent(r -> lay(used, r));
            return row.isPresent();
        }
        if (!used.is(Act0.HAMMERSTONES)) {
            return false;
        }
        List<KnapTable.Pattern> patterns = KnapTable.patternsFor(material, Medium.STONE);
        if (patterns.isEmpty()) {
            return false;
        }
        choose(patterns.getFirst());
        chips = patterns.getFirst().mask();
        sync();
        return true;
    }

    /** Sneak-use: turns to the next head this stone can still become, and shows its outline. */
    void cycle(ServerPlayer player) {
        List<KnapTable.Pattern> patterns = KnapTable.patternsFor(material, Medium.STONE);
        if (patterns.isEmpty()) {
            Cue.no(player, worldPosition, Why.WRONG_TOOL);
            return;
        }
        int current = indexOf(patterns, pattern);
        int next = KnapGrid.next(chips, masks(patterns), current);
        if (next < 0) {
            Cue.no(player, worldPosition, Why.DONE);   // no other head fits the chips left
            return;
        }
        choose(patterns.get(next));   // the new head's outline appears on the stone
        level.playSound(null, worldPosition, display.defaultBlockState().getSoundType().getStepSound(),
                SoundSource.BLOCKS, 0.4F, 1.4F);
    }

    /** Strikes the chip at (x, y) with a stone; true when the stone hit stone (and so wears, {@link HammerWear}). */
    boolean strike(ServerPlayer player, int x, int y) {
        ServerLevel server = (ServerLevel) level;
        // A doped shard (the shard bath, #1123) can't be cut before its school's act.
        if (!player.isCreative() && com.cybersicilian.exile_core.chemistry.ShardBath.school(source)
                .filter(school -> school.openAct() > com.cybersicilian.exile_core.progress.Acts.of(player)).isPresent()) {
            Cue.no(player, worldPosition, Why.UNSKILLED);
            return false;
        }
        List<KnapTable.Pattern> patterns = KnapTable.patternsFor(material, Medium.STONE);
        KnapTable.Pattern chosen = pattern == null ? null : KnapTable.pattern(pattern);
        if (chosen == null || !chosen.accepts(material, Medium.STONE)) {
            // The first chip struck picks the head: the first on the wheel that does not keep it.
            int i = KnapGrid.choose(chips, masks(patterns), x, y);
            if (i < 0) {
                Cue.no(player, worldPosition, Why.PLACE);
                return false;
            }
            chosen = patterns.get(i);
            choose(chosen);   // its outline appears on the stone
        }
        BlockState look = display.defaultBlockState();
        KnapGrid.Strike strike = KnapGrid.strike(chips, chosen.mask(), x, y);
        if (strike.outcome() != KnapGrid.Outcome.EMPTY) Beats.beat(player, WorkBeat.STRIKE, "knapping");   // the body's beat (#2884)
        double cx = worldPosition.getX() + (x + 0.5) / KnapGrid.SIZE;
        double cz = worldPosition.getZ() + (y + 0.5) / KnapGrid.SIZE;
        double cy = worldPosition.getY() + KnapSurfaceBlock.HEIGHT;
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, look);
        switch (strike.outcome()) {
            case EMPTY -> {
                return false;
            }
            case CHIPPED -> {
                boolean opened = !KnapGrid.cracked(chips, chosen.mask()) && KnapGrid.cracked(strike.chips(), chosen.mask());
                chips = strike.chips();
                play(look.getSoundType().getHitSound(), 0.7F, 0.9F + server.random.nextFloat() * 0.4F);
                server.sendParticles(dust, cx, cy, cz, 5, 0.03, 0.02, 0.03, 0.05);
                crack(server, dust, look, cx, cy, cz);
                if (opened) {
                    // One nick from breaking (#2677): a deep split through the stone and grit from its middle; the
                    // renderer draws the crack across the bed until the piece is done or broken.
                    play(look.getSoundType().getBreakSound(), 0.9F, 0.55F);
                    server.sendParticles(dust, worldPosition.getX() + 0.5, cy, worldPosition.getZ() + 0.5, 10,
                            0.2, 0.02, 0.2, 0.02);
                }
                sync();
            }
            case RUINED -> {
                play(look.getSoundType().getBreakSound(), 1.0F, 0.6F);
                server.sendParticles(dust, worldPosition.getX() + 0.5, cy, worldPosition.getZ() + 0.5, 30,
                        0.3, 0.05, 0.3, 0.1);
                server.removeBlock(worldPosition, false);
            }
            case DONE -> {
                ItemStack head = TinkersParts.part(chosen.result(), material);
                play(look.getSoundType().getBreakSound(), 0.8F, 1.5F);
                server.sendParticles(dust, worldPosition.getX() + 0.5, cy, worldPosition.getZ() + 0.5, 12,
                        0.25, 0.03, 0.25, 0.05);
                server.removeBlock(worldPosition, false);
                if (!head.isEmpty()) {
                    // graded by its nicks, as a whittled piece is ("Plain, knapped by Ian")
                    Medium.STONE.stamp(player, head, material, KnapGrid.nicks(strike.chips(), chosen.mask()), true);
                    // a crystal cut from a doped shard keeps its element and school, and the cut pays Arcana (#1123)
                    if (com.cybersicilian.exile_core.chemistry.ShardBath.carry(source, head)) {
                        com.cybersicilian.exile_core.data.ActXpTable.award(player,
                                com.cybersicilian.exile_core.chemistry.ShardBath.CUT, null, 0);
                    }
                    com.cybersicilian.exile_core.hints.ExileHints.acquiredHint(player, head);
                    if (!player.getInventory().add(head)) {
                        player.drop(head, false);
                    }
                    train(player, chosen);
                }
            }
        }
        return true;
    }

    /**
     * The strike's crack (Ian, 2026-11-29: skeuomorphic actions are animated): a sharp high snap of the stone over the
     * dull hit, and a few chips flung up and away from the stone's centre. The renderer draws the struck flake flying.
     */
    private void crack(ServerLevel server, BlockParticleOption dust, BlockState look, double cx, double cy, double cz) {
        play(look.getSoundType().getBreakSound(), 0.35F, 1.7F + server.random.nextFloat() * 0.2F);
        double ox = cx - (worldPosition.getX() + 0.5);
        double oz = cz - (worldPosition.getZ() + 0.5);
        for (int i = 0; i < 3; i++) {
            // count 0: the spread arguments are the particle's velocity
            server.sendParticles(dust, cx, cy, cz, 0, ox * 0.6 + (server.random.nextDouble() - 0.5) * 0.12,
                    0.18 + server.random.nextDouble() * 0.1, oz * 0.6 + (server.random.nextDouble() - 0.5) * 0.12, 1.0);
        }
    }

    private void train(ServerPlayer player, KnapTable.Pattern pattern) {
        if (ExileXp.of(player).progress().level(Skill.SMITHING) >= XP_LEVEL_CAP) {
            return;
        }
        ExileXp.awardFirst(player, Skill.SMITHING, XP_PER_HEAD,
                "knap:" + BuiltInRegistries.ITEM.getKey(pattern.result()));
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void choose(KnapTable.Pattern p) {
        pattern = p.id();
        patternMask = p.mask();
        target.set(p.result(), material);
        sync();
    }

    /** The chosen head's own name ("Knife Blade"), for the look-at panel; empty before one is chosen. */
    @Override
    public Component patternName() {
        if (pattern == null) return Component.empty();
        String key = "exile_tinkers.knapping.pattern." + pattern.getNamespace() + "." + pattern.getPath();
        return Component.translatableWithFallback(key, "");
    }

    private static int indexOf(List<KnapTable.Pattern> patterns, @Nullable ResourceLocation id) {
        for (int i = 0; i < patterns.size(); i++) {
            if (patterns.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static List<Long> masks(List<KnapTable.Pattern> patterns) {
        List<Long> out = new ArrayList<>(patterns.size());
        for (KnapTable.Pattern p : patterns) {
            out.add(p.mask());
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
        tag.putString("Material", material);
        if (!source.isEmpty()) {
            tag.put("Source", source.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        chips = tag.contains("Chips") ? tag.getLong("Chips") : KnapGrid.FULL;
        patternMask = tag.getLong("PatternMask");
        target.read(tag);
        display = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(
                tag.contains("Display") ? tag.getString("Display") : "minecraft:stone"));
        if (tag.contains("Material")) {
            material = tag.getString("Material");
        }
        pattern = tag.contains("Pattern") ? ResourceLocation.tryParse(tag.getString("Pattern")) : null;
        if (tag.contains("Source")) {
            source = ItemStack.parse(registries, tag.getCompound("Source")).orElse(ItemStack.EMPTY);
        }
    }

    /** What the client needs to draw the surface. */
    private void writeShared(CompoundTag tag) {
        tag.putLong("Chips", chips);
        tag.putLong("PatternMask", patternMask);
        if (pattern != null) {
            tag.putString("Pattern", pattern.toString());   // the look-at panel distinguishes similar heads
        }
        tag.putString("Display", BuiltInRegistries.BLOCK.getKey(display).toString());
        target.write(tag);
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
