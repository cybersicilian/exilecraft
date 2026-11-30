package com.cybersicilian.exile_core.worktop;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Items set on a block that has no block entity of its own (a fletching table, a grindstone). Each item is held and
 * shown by a vanilla {@link Display.ItemDisplay} resting on the block's top, so it saves with the chunk and every
 * client sees it with no renderer or packet of ours. A slot is a name the station chooses ({@code "head"},
 * {@code "wheel"}); one item per slot. Server side only.
 *
 * <p>Each slot also keeps a work counter, for stations worked over several uses (a grindstone's cranks); it goes with
 * the item. Breaking the block, or an explosion taking it, drops what was on it ({@link WorktopEvents}).
 *
 * <p>Nothing here knows which blocks are worktops: the station checks its block, then calls in.
 */
public final class Worktop {
    /** The display's persistent data key; also its entity tag, so {@code /kill @e[tag=exile_core.worktop]} finds them. */
    public static final String TAG = "exile_core.worktop";
    private static final String POS = "pos";
    private static final String SLOT = "slot";
    private static final String ORDER = "order";
    private static final String WORK = "work";
    /** Half size: about how big a part or tool looks set down on a block. */
    public static final float SCALE = 0.5F;
    /** Just above the top face, so a flat item doesn't flicker into it. */
    private static final double LIFT = 1.0 / 32.0;

    /** One item on a worktop. */
    public record Placed(String slot, ItemStack stack) {
    }

    private Worktop() {
    }

    /** Flat on the top face, as an item lies on a table. A new quaternion each call (JOML's are mutable). */
    public static Quaternionf flat() {
        return new Quaternionf().rotateX((float) (Math.PI / 2));
    }

    /**
     * Sets a copy of {@code stack} in {@code slot}, lying flat at {@code offset} from the top centre of the block.
     *
     * @return what was in the slot before (to hand back), or {@link ItemStack#EMPTY}
     */
    public static ItemStack place(ServerLevel level, BlockPos pos, String slot, ItemStack stack, Vector3f offset) {
        return place(level, pos, slot, stack, offset, flat(), SCALE);
    }

    /** As {@link #place(ServerLevel, BlockPos, String, ItemStack, Vector3f)}, with the item's own rotation and scale. */
    public static ItemStack place(ServerLevel level, BlockPos pos, String slot, ItemStack stack, Vector3f offset,
            Quaternionf rotation, float scale) {
        ItemStack previous = take(level, pos, slot);
        if (stack.isEmpty()) {
            return previous;
        }
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level);
        if (display == null) {
            return previous;
        }
        display.moveTo(pos.getX() + 0.5 + offset.x(), pos.getY() + 1 + LIFT + offset.y(), pos.getZ() + 0.5 + offset.z(),
                0F, 0F);
        // The display's setters are private: its own save format is the public way in.
        CompoundTag nbt = display.saveWithoutId(new CompoundTag());
        nbt.putString("item_display", "fixed");
        Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE,
                        new Transformation(null, rotation, new Vector3f(scale), null))
                .ifSuccess(t -> nbt.put("transformation", t));
        display.load(nbt);
        display.getSlot(0).set(stack.copy());
        CompoundTag mark = new CompoundTag();
        mark.putLong(POS, pos.asLong());
        mark.putString(SLOT, slot);
        mark.putInt(ORDER, nextOrder(level, pos));
        display.getPersistentData().put(TAG, mark);
        display.addTag(TAG);
        level.addFreshEntity(display);
        return previous;
    }

    /** A copy of what is in {@code slot}, or {@link ItemStack#EMPTY}. */
    public static ItemStack get(ServerLevel level, BlockPos pos, String slot) {
        return find(level, pos, slot).map(d -> stackOf(d).copy()).orElse(ItemStack.EMPTY);
    }

    /** Takes what is in {@code slot} off the block. */
    public static ItemStack take(ServerLevel level, BlockPos pos, String slot) {
        return find(level, pos, slot).map(Worktop::remove).orElse(ItemStack.EMPTY);
    }

    /** Everything on the block, first placed first (copies). */
    public static List<Placed> items(ServerLevel level, BlockPos pos) {
        List<Placed> out = new ArrayList<>();
        for (Display.ItemDisplay d : displays(level, pos)) {
            out.add(new Placed(mark(d).getString(SLOT), stackOf(d).copy()));
        }
        return out;
    }

    /** Takes everything off the block, first placed first. */
    public static List<ItemStack> clear(ServerLevel level, BlockPos pos) {
        return displays(level, pos).stream().map(Worktop::remove).toList();
    }

    /** Takes everything off the block and drops it there, as a broken block drops its loot. */
    public static void drop(ServerLevel level, BlockPos pos) {
        clear(level, pos).forEach(stack -> Block.popResource(level, pos, stack));
    }

    /**
     * Adds {@code amount} to the work done on {@code slot}'s item.
     *
     * @return the work done so far, or 0 when the slot is empty
     */
    public static int work(ServerLevel level, BlockPos pos, String slot, int amount) {
        return find(level, pos, slot).map(d -> {
            CompoundTag mark = mark(d);
            int done = mark.getInt(WORK) + amount;
            mark.putInt(WORK, done);
            return done;
        }).orElse(0);
    }

    /** The blocks inside {@code area} with something on them. */
    static Set<BlockPos> worktopsIn(ServerLevel level, AABB area) {
        Set<BlockPos> out = new HashSet<>();
        level.getEntitiesOfClass(Display.ItemDisplay.class, area.inflate(1.0),
                d -> d.getPersistentData().contains(TAG, Tag.TAG_COMPOUND))
                .forEach(d -> out.add(BlockPos.of(mark(d).getLong(POS))));
        return out;
    }

    private static Optional<Display.ItemDisplay> find(ServerLevel level, BlockPos pos, String slot) {
        return displays(level, pos).stream().filter(d -> mark(d).getString(SLOT).equals(slot)).findFirst();
    }

    private static List<Display.ItemDisplay> displays(ServerLevel level, BlockPos pos) {
        long key = pos.asLong();
        return level.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(pos).inflate(1.0),
                        d -> d.isAlive() && d.getPersistentData().contains(TAG, Tag.TAG_COMPOUND)
                                && mark(d).getLong(POS) == key)
                .stream().sorted(Comparator.comparingInt(d -> mark(d).getInt(ORDER))).toList();
    }

    private static int nextOrder(ServerLevel level, BlockPos pos) {
        return displays(level, pos).stream().mapToInt(d -> mark(d).getInt(ORDER)).max().orElse(0) + 1;
    }

    private static CompoundTag mark(Display.ItemDisplay display) {
        return display.getPersistentData().getCompound(TAG);
    }

    private static ItemStack stackOf(Display.ItemDisplay display) {
        return display.getSlot(0).get();
    }

    private static ItemStack remove(Display.ItemDisplay display) {
        ItemStack stack = stackOf(display).copy();
        display.discard();
        return stack;
    }
}
