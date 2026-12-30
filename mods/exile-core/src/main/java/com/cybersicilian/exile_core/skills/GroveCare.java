package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.compat.TreeWork;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Store only tended trees. Calendar work sleeps with the chunk and never generates neighbouring terrain. */
public final class GroveCare {
    private static final Set<LevelChunk> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private GroveCare() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            if (e.getLevel() instanceof ServerLevel && e.getChunk() instanceof LevelChunk c && c.hasData(ExileAttachments.GROVES))
                ACTIVE.add(c);
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel) ACTIVE.remove(e.getChunk());
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (!ACTIVE.isEmpty() && e.getServer().getTickCount() % 200 == 73)
                for (var c : List.copyOf(ACTIVE)) tend(c);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.EntityPlaceEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
            if (e.getPlacedBlock().is(BlockTags.SAPLINGS) && ExileSkills.has(p, LoggingPerks.WINDBREAK))
                row(p, e.getPos());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel l)) return;
            var state = e.getState();
            if (!wood(state) && !state.is(BlockTags.SAPLINGS) && !state.is(TreeFellPerks.ROOTY)) return;
            var c = l.getChunkAt(e.getPos());
            var tag = c.getExistingDataOrNull(ExileAttachments.GROVES.get());
            if (tag != null) {
                tag.remove(key(e.getPos()));
                c.setUnsaved(true);
            }
        });
    }

    private static String key(BlockPos at) { return Long.toString(at.asLong()); }

    private static CompoundTag record(ServerLevel level, BlockPos at) {
        var chunk = level.getChunkAt(at);
        var tag = chunk.getData(ExileAttachments.GROVES);
        String k = key(at);
        if (!tag.contains(k)) tag.put(k, new CompoundTag());
        ACTIVE.add(chunk);
        chunk.setUnsaved(true);
        return tag.getCompound(k);
    }

    private static CompoundTag existing(ServerLevel level, BlockPos at) {
        if (!level.hasChunkAt(at)) return null;
        var tag = level.getChunkAt(at).getExistingDataOrNull(ExileAttachments.GROVES.get());
        if (tag == null || !tag.contains(key(at))) return null;
        return tag.getCompound(key(at));
    }

    static void row(ServerPlayer p, BlockPos base) {
        record(p.serverLevel(), base).putUUID("planter", p.getUUID());
    }

    public static boolean nursery(ServerLevel level, BlockPos root) {
        var data = existing(level, root.above());
        return data != null && data.getBoolean("bed")
                && (level.getBlockState(root).is(Blocks.PODZOL) || level.getBlockState(root).is(TreeFellPerks.ROOTY));
    }

    private static boolean wood(BlockState s) { return s.is(BlockTags.LOGS) || s.is(TreeFellPerks.BRANCHES); }

    /** Only planted bases matter. Do not sample arbitrary leaf blocks on each tornado probe. */
    static boolean sheltered(ServerLevel level, BlockPos pos) {
        if (ACTIVE.isEmpty()) return false;
        var wind = Sky.wind(level, pos);
        var upwind = wind.horizontalDistanceSqr() < 1e-6 ? null : Direction.getNearest(-wind.x, 0, -wind.z);
        for (var d : Direction.Plane.HORIZONTAL) {
            if (upwind != null && d != upwind) continue;
            int[] rows = new int[LoggingPerks.WINDBREAK_RANGE + 1];
            int x0 = pos.getX(), z0 = pos.getZ();
            for (int x = (x0-8)>>4; x <= (x0+8)>>4; x++) for (int z = (z0-8)>>4; z <= (z0+8)>>4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x,z);
                if (chunk == null) continue;
                var tag = chunk.getExistingDataOrNull(ExileAttachments.GROVES.get());
                if (tag == null) continue;
                for (String key : tag.getAllKeys()) {
                    if (!tag.getCompound(key).hasUUID("planter")) continue;
                    var at = BlockPos.of(Long.parseLong(key));
                    int dx = at.getX() - x0, dz = at.getZ() - z0;
                    int depth = dx * d.getStepX() + dz * d.getStepZ();
                    int offset = dx * d.getStepZ() - dz * d.getStepX();
                    if (depth < 1 || depth >= rows.length || Math.abs(offset) > 4
                            || at.getY() > pos.getY()+1 || pos.getY()-at.getY() > 12) continue;
                    if (!wood(chunk.getBlockState(at)) || !wood(chunk.getBlockState(at.above()))
                            || !wood(chunk.getBlockState(at.atY(Math.max(pos.getY(), at.getY()))))) continue;
                    rows[depth] |= 1 << (offset + 4);
                    if (line(rows[depth])) return true;
                }
            }
        }
        return false;
    }

    static boolean line(int mask) {
        return Integer.bitCount(mask) >= 3 && (mask & 15) != 0 && (mask & 480) != 0;
    }

    private static boolean standing(ServerLevel l, BlockPos at) {
        var s = l.getBlockState(at);
        return wood(s) && wood(l.getBlockState(at.above())) && (l.getBlockState(at.below()).is(TreeFellPerks.ROOTY)
                || l.getBlockState(at.below()).is(BlockTags.DIRT));
    }

    private static List<BlockPos> survey(ServerLevel l, BlockPos pos) {
        var bases = new ArrayList<BlockPos>();
        for (var at : BlockPos.betweenClosed(pos.offset(-8,-3,-8), pos.offset(8,3,8)))
            if (l.hasChunkAt(at) && (standing(l, at) || l.getBlockState(at).is(BlockTags.SAPLINGS)))
                bases.add(at.immutable());
        return bases;
    }

    static boolean use(ServerPlayer p, BlockPos pos, BlockState state, ItemStack held) {
        var l = p.serverLevel();
        if (held.is(LoggingPerks.SEEDS) && state.is(Blocks.PODZOL) && ExileSkills.has(p, LoggingPerks.SEED_POCKET)) {
            BlockPos base = pos.above();
            if (!l.mayInteract(p, base) || !l.isEmptyBlock(base) || !TreeWork.plant(l, base, held)) return false;
            record(l, base).putBoolean("bed", true);
            if (ExileSkills.has(p, LoggingPerks.WINDBREAK)) row(p, base);
            held.consume(1, p);
            return true;
        }
        if (!wood(state) && !state.is(BlockTags.SAPLINGS) && !state.is(TreeFellPerks.ROOTY)) return false;
        if (held.isEmpty() && ExileSkills.has(p, LoggingPerks.GROVE_SENSE)) {
            var trees = survey(l, pos);
            report(p, trees);
            if (!trees.isEmpty() && trees.stream().anyMatch(q -> !mature(l,q))) {
                var data = record(l, pos);
                data.putUUID("watcher", p.getUUID());
                data.putLongArray("watch", trees.stream().mapToLong(BlockPos::asLong).toArray());
            }
            return true;
        }
        if (held.is(Items.HONEYCOMB) && ExileSkills.has(p, LoggingPerks.OLD_GROWTH)) {
            var trees = survey(l, pos).stream().filter(q -> standing(l,q)).toList();
            if (trees.size() < 4) return false;
            var giants = trees.stream().filter(q -> TreeWork.limit(l,q) > TreeFellPerks.GIANT).toList();
            if (giants.isEmpty()) return false;
            var data = record(l, giants.getFirst());
            if (data.contains("protected")) return true;
            data.putLong("protected", WorldCalendar.today(p.server));
            data.putLongArray("grove", trees.stream().mapToLong(BlockPos::asLong).toArray());
            held.consume(1, p);
            p.displayClientMessage(Component.translatable("exile_core.logging.reserve", trees.size()), true);
            return true;
        }
        if (!state.is(BlockTags.SAPLINGS) || !ExileSkills.has(p, LoggingPerks.LIVING_TIMBER)) return false;
        String form = held.is(Items.STICK) ? "beam" : held.is(Items.STRING) ? "bridge" : held.is(Items.VINE) ? "wall" : "";
        if (form.isEmpty() || l.getMaxLocalRawBrightness(pos.above()) < 9 || !state.canSurvive(l, pos)) return false;
        var block = LoggingPerks.logForSapling(state);
        var data = record(l, pos);
        var dir = p.getDirection();
        data.putString("shape", form);
        data.putString("wood", BuiltInRegistries.BLOCK.getKey(block).toString());
        data.putInt("dir", dir.get2DDataValue());
        data.putUUID("grower", p.getUUID());
        data.putInt("stage", 0);
        data.putLong("day", WorldCalendar.today(p.server));
        held.consume(1, p);
        motes(l,pos);
        return true;
    }

    public static boolean trained(ServerLevel level, BlockPos pos) {
        var data = existing(level,pos);
        return data != null && data.contains("shape");
    }

    private static boolean mature(ServerLevel level, BlockPos at) {
        if (!standing(level, at)) return false;
        var s = level.getBlockState(at);
        return !s.is(TreeFellPerks.BRANCHES) || TreeWork.radius(s) >= 5;
    }

    private static void report(ServerPlayer player, List<BlockPos> trees) {
        int n = 0;
        for (var q : trees) if (mature(player.serverLevel(), q)) {
            n++;
            motes(player.serverLevel(),q);
        }
        player.displayClientMessage(Component.translatable("exile_core.logging.regrowth", n, trees.size()), true);
    }

    private static void motes(ServerLevel l, BlockPos pos) {
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX()+.5, pos.getY()+1, pos.getZ()+.5, 4, .3,.3,.3,0);
    }

    private static void tend(LevelChunk c) {
        if (!(c.getLevel() instanceof ServerLevel l)) return;
        var tag = c.getExistingDataOrNull(ExileAttachments.GROVES.get());
        if (tag == null || tag.isEmpty()) { ACTIVE.remove(c); return; }
        long day = WorldCalendar.today(l.getServer());
        for (var key : List.copyOf(tag.getAllKeys())) {
            var pos = BlockPos.of(Long.parseLong(key));
            var data = tag.getCompound(key);
            var state = c.getBlockState(pos);
            if (!wood(state) && !state.is(BlockTags.SAPLINGS) && !state.is(TreeFellPerks.ROOTY)) {
                tag.remove(key);
                c.setUnsaved(true);
                continue;
            }
            if (data.hasUUID("watcher") && l.getPlayerByUUID(data.getUUID("watcher")) instanceof ServerPlayer p) {
                var trees = Arrays.stream(data.getLongArray("watch")).mapToObj(BlockPos::of).toList();
                if (trees.stream().allMatch(q -> l.hasChunkAt(q) && mature(l,q))) {
                    report(p, trees);
                    data.remove("watcher");
                    data.remove("watch");
                    c.setUnsaved(true);
                }
            }
            if (data.contains("protected") && day - data.getLong("protected") >= WorldCalendar.reckoning().yearDays()) {
                var trees = Arrays.stream(data.getLongArray("grove")).mapToObj(BlockPos::of).toList();
                if (trees.stream().allMatch(l::hasChunkAt)) {
                    if (trees.stream().anyMatch(q -> !standing(l,q))) {
                        data.remove("protected");
                        data.remove("grove");
                    } else {
                        for (var tree : trees) if (TreeWork.limit(l,tree) > TreeFellPerks.GIANT
                                && TreeWork.thicken(l, tree, Math.max(9, TreeWork.radius(l.getBlockState(tree))+1))) motes(l,tree);
                        data.putLong("protected", day);
                    }
                    c.setUnsaved(true);
                }
            }
            if (data.contains("shape") && day > data.getLong("day")
                    && l.getPlayerByUUID(data.getUUID("grower")) instanceof ServerPlayer grower) {
                grow(l, grower, pos, data, day);
                c.setUnsaved(true);
            }
            if (data.isEmpty()) tag.remove(key);
        }
    }

    static BlockPos segment(BlockPos start, Direction dir, String shape, int i) {
        return switch (shape) {
            case "wall" -> start.relative(dir, i % 4).above(i / 4);
            case "bridge" -> start.relative(dir, i / 2).relative(dir.getClockWise(), i % 2);
            default -> start.relative(dir,i);
        };
    }

    private static void grow(ServerLevel l, ServerPlayer p, BlockPos pos, CompoundTag data, long day) {
        var log = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(data.getString("wood"))).orElse(null);
        var dir = Direction.from2DDataValue(data.getInt("dir"));
        String shape = data.getString("shape");
        int i = data.getInt("stage");
        var at = segment(pos, dir, shape, i);
        if (log == null || !l.hasChunkAt(at) || !l.mayInteract(p,at) || !l.getBlockState(pos.below()).is(BlockTags.DIRT)
                || l.getMaxLocalRawBrightness(at.above()) < 9 || !l.isUnobstructed(log.defaultBlockState(),at,
                net.minecraft.world.phys.shapes.CollisionContext.empty())) return;
        if (i == 0 ? !l.getBlockState(pos).is(BlockTags.SAPLINGS)
                : !l.isEmptyBlock(at) || !l.getBlockState(segment(pos,dir,shape,i-1)).is(log)) return;
        var beam = log.defaultBlockState();
        if (beam.hasProperty(RotatedPillarBlock.AXIS)) beam = beam.setValue(RotatedPillarBlock.AXIS,
                shape.equals("wall") ? Direction.Axis.Y : dir.getAxis());
        if (!l.setBlockAndUpdate(at,beam)) return;
        motes(l,at);
        data.putLong("day",day);
        data.putInt("stage",i+1);
        if (i+1 >= (shape.equals("beam") ? 4 : 12)) {
            for (var k : List.of("shape","wood","dir","stage","grower","day")) data.remove(k);
        }
    }
}
