package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.core.SectionPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Perks that sense what lies near (#2421). Glints and nudges are shown to the perk's holder alone ({@link BlockSense}
 * finds the blocks):
 * <ul>
 *   <li><b>Mining's Gossan</b>: grass over an ore within 16 blocks down shows a rust stain, within 10 blocks of you.</li>
 *   <li><b>Digging's Clay Nose</b>: clay and dig sites (suspicious sand and gravel) glint within 16 blocks.</li>
 *   <li><b>Gemcutting's Geode Sense</b>: budding crystal (a geode's heart) glints within 16 blocks, through stone.</li>
 *   <li><b>Rummaging's Nose for It</b>: every ten seconds a soft rustle comes from the nearest unopened loot within 16
 *       blocks.</li>
 *   <li><b>Trapfinding's Light Fingers</b>: you open a trapped chest without setting it off.</li>
 * </ul>
 */
public final class SensePerks {
    public static final String GOSSAN = "mining.gossan", CLAY_NOSE = "digging.clay_nose", GEODE_SENSE = "gemcutting.geode_sense",
            NOSE_FOR_IT = "rummaging.nose_for_it", LIGHT_FINGERS = "trapfinding.light_fingers";
    static final int GOSSAN_REACH = 10, GOSSAN_DEPTH = 16, SENSE = 16, MOST = 24, EVERY = 60, NOSE_EVERY = 200;
    private static final DustParticleOptions RUST = new DustParticleOptions(new Vector3f(0.62F, 0.3F, 0.12F), 1.4F);

    private SensePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SensePerks::onTick);
        NeoForge.EVENT_BUS.addListener(SensePerks::onUseBlock);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        int t = p.tickCount % EVERY;
        if (t == 0 && ExileSkills.has(p, GOSSAN)) gossan(p);
        if (t == 20 && ExileSkills.has(p, CLAY_NOSE)) {
            glint(p, BlockSense.near(p.serverLevel(), p.blockPosition(), SENSE,
                    s -> s.is(Blocks.CLAY) || s.is(Blocks.SUSPICIOUS_SAND) || s.is(Blocks.SUSPICIOUS_GRAVEL), MOST), ParticleTypes.WAX_ON);
        }
        if (t == 40) Rockhounding.sense(p, SENSE, MOST);
        if (p.tickCount % NOSE_EVERY == 10 && ExileSkills.has(p, NOSE_FOR_IT)) nose(p);
    }

    static boolean budding(BlockState s) {
        return s.is(Blocks.BUDDING_AMETHYST) || BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().startsWith("budding_");
    }

    private static void glint(ServerPlayer p, List<BlockPos> at, ParticleOptions kind) {
        for (BlockPos b : at) p.serverLevel().sendParticles(p, kind, true, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0);
    }

    /** Gossan: one stain a column, on the grass above the ore. */
    private static void gossan(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        Set<Long> columns = new HashSet<>();
        for (BlockPos ore : BlockSense.near(level, at.below(GOSSAN_DEPTH / 2), Math.max(GOSSAN_REACH, GOSSAN_DEPTH / 2) + 2,
                s -> s.is(Tags.Blocks.ORES), 256)) {
            if (Math.abs(ore.getX() - at.getX()) > GOSSAN_REACH || Math.abs(ore.getZ() - at.getZ()) > GOSSAN_REACH) continue;
            if (!columns.add(BlockPos.asLong(ore.getX(), 0, ore.getZ()))) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, ore).below();
            if (top.getY() - ore.getY() > GOSSAN_DEPTH || !level.getBlockState(top).is(Blocks.GRASS_BLOCK)) continue;
            level.sendParticles(p, RUST, true, top.getX() + 0.5, top.getY() + 1.05, top.getZ() + 0.5, 3, 0.3, 0, 0.3, 0);
        }
    }

    /** Nose for It: a rustle from the nearest container whose loot hasn't been rolled. */
    private static void nose(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        BlockPos best = null;
        for (int cx = SectionPos.blockToSectionCoord(at.getX() - SENSE); cx <= SectionPos.blockToSectionCoord(at.getX() + SENSE); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(at.getZ() - SENSE); cz <= SectionPos.blockToSectionCoord(at.getZ() + SENSE); cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    boolean unrolled = be instanceof com.cybersicilian.exile_core.loot.find.FindBlockEntity find
                            ? find.unsearchedBy(p.getUUID())   // a find rolls per player (docs/loot-finds.md)
                            : be instanceof RandomizableContainerBlockEntity box && box.getLootTable() != null;
                    if (!unrolled) continue;
                    BlockPos b = be.getBlockPos();
                    if (b.distSqr(at) > SENSE * SENSE || (best != null && b.distSqr(at) >= best.distSqr(at))) continue;
                    best = b;
                }
            }
        }
        if (best == null) return;
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BUNDLE_INSERT), SoundSource.PLAYERS,
                best.getX() + 0.5, best.getY() + 0.5, best.getZ() + 0.5, 0.6F, 0.7F, p.getRandom().nextLong()));
    }

    /** Light Fingers: a trapped chest opened through a view that never counts its opener, so it sends no signal. */
    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || p.isShiftKeyDown()) return;
        BlockState state = e.getLevel().getBlockState(e.getPos());
        if (!state.is(Blocks.TRAPPED_CHEST) || !(state.getBlock() instanceof ChestBlock chest) || !ExileSkills.has(p, LIGHT_FINGERS)
                || !NicheActs.real(p)) return;
        Container box = ChestBlock.getContainer(chest, state, e.getLevel(), e.getPos(), false);
        if (box == null || !(e.getLevel().getBlockEntity(e.getPos()) instanceof RandomizableContainerBlockEntity first)
                || !first.canOpen(p)) return;
        // Check both locks before rolling either half's loot.
        if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = e.getPos().relative(ChestBlock.getConnectedDirection(state));
            if (!(box instanceof CompoundContainer pair) || !pair.contains(first)
                    || !(e.getLevel().getBlockEntity(other) instanceof RandomizableContainerBlockEntity second)
                    || !pair.contains(second) || !second.canOpen(p)) return;
            second.unpackLootTable(p);
        }
        first.unpackLootTable(p);
        Container quiet = new Quiet(box);
        int rows = box.getContainerSize() / 9;
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> rows >= 6 ? ChestMenu.sixRows(id, inv, quiet) : ChestMenu.threeRows(id, inv, quiet),
                state.getBlock().getName()));
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** A container seen through without being opened: every call but opening and closing goes to the real one. */
    private record Quiet(Container real) implements Container {
        @Override public int getContainerSize() { return real.getContainerSize(); }
        @Override public boolean isEmpty() { return real.isEmpty(); }
        @Override public ItemStack getItem(int slot) { return real.getItem(slot); }
        @Override public ItemStack removeItem(int slot, int n) { return real.removeItem(slot, n); }
        @Override public ItemStack removeItemNoUpdate(int slot) { return real.removeItemNoUpdate(slot); }
        @Override public void setItem(int slot, ItemStack stack) { real.setItem(slot, stack); }
        @Override public int getMaxStackSize() { return real.getMaxStackSize(); }
        @Override public void setChanged() { real.setChanged(); }
        @Override public boolean stillValid(Player player) { return real.stillValid(player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return real.canPlaceItem(slot, stack); }
        @Override public void clearContent() { real.clearContent(); }
    }
}
