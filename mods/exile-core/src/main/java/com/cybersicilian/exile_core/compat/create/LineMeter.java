package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.skills.EngineeringWavePerks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Jade samples only watched sections. A pipe reports the delivered volume of its connected line. */
public final class LineMeter {
    private static final String CHANNEL = "exile_channel", LABEL = "exile_cargo";
    private static final Map<Level, Map<BlockPos, Sample>> watched = new WeakHashMap<>();

    private LineMeter() {}

    static final class Sample {
        final long[] ticks = new long[20];
        final long[] totals = new long[20];
        long expires;
        void add(long now, int n) {
            int i = Math.floorMod(now, 20);
            if (ticks[i] != now) totals[i] = 0;
            ticks[i] = now;
            totals[i] += n;
        }
        long rate(long now) {
            long sum = 0;
            for (int i = 0; i < ticks.length; i++)
                if (ticks[i] <= now && ticks[i] > now - 20) sum += totals[i];
            return sum;
        }
    }

    private static Sample watch(Level level, BlockPos key) {
        var map = watched.computeIfAbsent(level, ignored -> new HashMap<>());
        long now = level.getGameTime();
        map.values().removeIf(s -> s.expires < now);
        var sample = map.computeIfAbsent(key.immutable(), ignored -> new Sample());
        sample.expires = now + 40;
        return sample;
    }

    static int boundary(float position) { return (int) Math.floor(position + .5); }

    public static void crossed(BeltBlockEntity belt, float from, float to, int count) {
        Level level = belt.getLevel();
        if (!(level instanceof ServerLevel) || count <= 0 || watched.isEmpty()) return;
        var map = watched.get(level);
        if (map == null) return;
        int lo = boundary(Math.min(from, to));
        int hi = boundary(Math.max(from, to));
        for (int i = Math.max(0, lo); i < Math.min(hi, belt.beltLength); i++) {
            var pos = com.simibubi.create.content.kinetics.belt.BeltHelper.getPositionForOffset(belt, i);
            var sample = map.get(pos);
            if (sample == null) continue;
            if (sample.expires >= level.getGameTime()) sample.add(level.getGameTime(), count);
            else map.remove(pos);
        }
    }

    public static void delivered(Level level, BlockPos start, Set<BlockPos> visited, int amount) {
        if (!(level instanceof ServerLevel) || amount <= 0 || watched.isEmpty()) return;
        var map = watched.get(level);
        if (map == null) return;
        long now = level.getGameTime();
        for (var it = map.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            if (entry.getValue().expires < now) it.remove();
            else if (entry.getKey().equals(start) || visited.contains(entry.getKey())) entry.getValue().add(now, amount);
        }
        if (map.isEmpty()) watched.remove(level);
    }

    public static boolean connected(BlockEntity a, BlockEntity b) {
        return a.getPersistentData().getString(CHANNEL).equals(b.getPersistentData().getString(CHANNEL));
    }

    public static boolean pipeLink(Level level, BlockPos here, BlockPos there) {
        if (level.isClientSide || !level.isLoaded(there)) return true;
        var other = FluidPropagator.getPipe(level, there);
        if (other == null) return true;
        var local = FluidPropagator.getPipe(level, here);
        return local == null || connected(local.blockEntity, other.blockEntity);
    }

    private static BlockEntity body(BlockEntity be) {
        return be instanceof BeltBlockEntity belt ? belt.getControllerBE() : be;
    }

    @Nullable
    private static Component cargo(ServerLevel level, BlockPos pos, BlockEntity be) {
        if (be instanceof BeltBlockEntity belt) {
            var inventory = belt.getInventory();
            if (inventory == null) return null;
            var item = inventory.getStackAtOffset(belt.index);
            return item == null || item.stack.isEmpty() ? null : item.stack.getHoverName();
        }
        var pipe = FluidPropagator.getPipe(level, pos);
        if (pipe != null) for (Direction dir : Direction.values()) {
            var flow = pipe.getFlow(dir);
            if (flow != null && !flow.fluid.isEmpty()) return flow.fluid.getHoverName();
        }
        return null;
    }

    public static boolean mark(ServerPlayer p, BlockPos pos, ItemStack hand) {
        var level = p.serverLevel();
        var be = level.getBlockEntity(pos);
        if (be == null || !(be instanceof BeltBlockEntity) && FluidPropagator.getPipe(level, pos) == null) return false;
        var owner = body(be);
        if (owner == null) return false;
        var tag = owner.getPersistentData();
        if (hand.getItem() instanceof DyeItem dye) {
            String channel = dye.getDyeColor().getName();
            if (channel.equals(tag.getString(CHANNEL))) return true;
            tag.putString(CHANNEL, channel);
            if (owner instanceof BeltBlockEntity belt) belt.applyColor(dye.getDyeColor());
            else FluidPropagator.propagateChangedPipe(level, pos, be.getBlockState());
        } else {
            Component name = cargo(level, pos, be);
            if (name == null) {
                Cue.no(p, pos);
                return true;
            }
            String text = name.getString();
            if (text.equals(tag.getString(LABEL))) return true;
            tag.putString(LABEL, text);
        }
        if (!p.getAbilities().instabuild) hand.shrink(1);
        owner.setChanged();
        Cue.done(level, pos);
        return true;
    }

    @Nullable
    public static Component reading(ServerPlayer p, BlockPos at) {
        var level = p.serverLevel();
        var be = level.getBlockEntity(at);
        if (be == null || !(be instanceof BeltBlockEntity) && FluidPropagator.getPipe(level, at) == null) return null;
        var owner = body(be);
        if (owner == null) return null;
        var tag = owner.getPersistentData();
        String label = tag.getString(LABEL), channel = tag.getString(CHANNEL);
        var line = Component.literal(label);
        if (!channel.isEmpty()) line.append(label.isEmpty() ? "" : " · ").append(Component.translatableWithFallback(
                "color.minecraft." + channel, channel.replace('_', ' ')));
        if (ExileSkills.has(p, EngineeringWavePerks.BELT_SENSE)) {
            long rate = watch(level, at).rate(level.getGameTime());
            if (!line.getString().isEmpty()) line.append(" · ");
            line.append(be instanceof BeltBlockEntity ? Component.translatableWithFallback("exile_core.belt.rate", "%s items/s", rate)
                    : Component.translatableWithFallback("exile_core.pipe.rate", "Line %s mB/s", rate));
        }
        return line.getString().isEmpty() ? null : line;
    }
}
