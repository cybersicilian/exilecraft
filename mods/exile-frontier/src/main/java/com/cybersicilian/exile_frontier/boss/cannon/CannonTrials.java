package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile.rules.boss.RecurrenceTrials;
import com.cybersicilian.exile_frontier.boss.Recurrence;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The three challenge sockets are separate from the key and seed cradle. Store the original items,
 * including their components, and use the same server-owned record for players and machine launches. */
public final class CannonTrials extends SavedData {
    private static final ResourceLocation INGOT = ResourceLocation.parse("avaritia:infinity_ingot");
    private static final String NAME = "exile_frontier_cannon_trials";
    private record Socket(BlockPos cradle, int trial) {}
    private record Installation(UUID owner, ItemStack ingot) {}
    private final Map<Socket, Installation> fitted = new HashMap<>();

    public static CannonTrials get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CannonTrials::new, CannonTrials::load, null), NAME);
    }

    private static int trial(Direction face) {
        return switch (face) {
            case WEST -> RecurrenceTrials.PAIR;
            case NORTH -> RecurrenceTrials.INHERIT;
            case EAST -> RecurrenceTrials.EVOLVED;
            default -> 0;
        };
    }

    public int mask(BlockPos cradle) {
        int mask = 0;
        for (int bit = 1; bit <= RecurrenceTrials.EVOLVED; bit <<= 1)
            if (fitted.containsKey(new Socket(cradle, bit))) mask |= bit;
        return mask;
    }

    InteractionResult use(ServerLevel level, ServerPlayer p, BlockPos cradle, Direction face, ItemStack stack) {
        int bit = trial(face);
        if (bit == 0 || !p.isShiftKeyDown() || p instanceof FakePlayer
                || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return InteractionResult.PASS;
        var key = new Socket(cradle.immutable(), bit);
        var old = fitted.get(key);
        if (stack.isEmpty() ? old == null : !INGOT.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())))
            return InteractionResult.PASS;
        var server = level.getServer();
        if (Recurrence.running(server) || !Recurrence.hasWon(server) || !CannonData.get(server).charger(cradle).awake())
            return InteractionResult.FAIL;
        return exchange(p, cradle, face, stack);
    }

    /** These checks also protect the independently owned sockets after a save and reload. */
    InteractionResult exchange(ServerPlayer p, BlockPos cradle, Direction face, ItemStack stack) {
        int bit = trial(face);
        if (bit == 0 || !stack.isEmpty() && !INGOT.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())))
            return InteractionResult.FAIL;
        var key = new Socket(cradle.immutable(), bit);
        var old = fitted.get(key);
        if (old != null && !old.owner().equals(p.getUUID()) && !p.hasPermissions(2)) return InteractionResult.FAIL;
        if (old == null) {
            if (stack.isEmpty()) return InteractionResult.FAIL;
            fitted.put(key, new Installation(p.getUUID(), stack.copyWithCount(1)));
            stack.shrink(1);
        } else if (stack.isEmpty()) {
            fitted.remove(key);
            p.getInventory().placeItemBackInInventory(old.ingot());
        } else return InteractionResult.FAIL;
        setDirty();
        String trial = switch (key.trial()) {
            case RecurrenceTrials.PAIR -> "pair";
            case RecurrenceTrials.INHERIT -> "inherit";
            default -> "evolved";
        };
        p.displayClientMessage(Component.translatable("exile_frontier.recurrence.socket",
                Component.translatable("exile_frontier.recurrence." + trial),
                Component.translatable(old == null ? "exile_frontier.recurrence.fitted"
                        : "exile_frontier.recurrence.removed"), RecurrenceTrials.reward(mask(key.cradle()))), true);
        return InteractionResult.SUCCESS;
    }

    void broken(ServerLevel level, BlockPos cradle) {
        for (int bit = 1; bit <= RecurrenceTrials.EVOLVED; bit <<= 1) {
            Installation old = fitted.remove(new Socket(cradle, bit));
            if (old != null) {
                setDirty();
                Block.popResource(level, cradle, old.ingot());
            }
        }
    }

    static CannonTrials load(CompoundTag tag, HolderLookup.Provider registries) {
        var result = new CannonTrials();
        for (Tag entry : tag.getList("sockets", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            int bit = row.getInt("trial");
            if (Integer.bitCount(bit) != 1 || (bit & ~RecurrenceTrials.ALL) != 0 || !row.hasUUID("owner")) continue;
            var stack = ItemStack.parseOptional(registries, row.getCompound("ingot"));
            if (stack.getCount() != 1 || !INGOT.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) continue;
            result.fitted.put(new Socket(BlockPos.of(row.getLong("cradle")), bit),
                    new Installation(row.getUUID("owner"), stack));
        }
        return result;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        fitted.forEach((key, value) -> {
            var row = new CompoundTag();
            row.putLong("cradle", key.cradle().asLong());
            row.putInt("trial", key.trial());
            row.putUUID("owner", value.owner());
            row.put("ingot", value.ingot().save(registries));
            list.add(row);
        });
        tag.put("sockets", list);
        return tag;
    }
}
