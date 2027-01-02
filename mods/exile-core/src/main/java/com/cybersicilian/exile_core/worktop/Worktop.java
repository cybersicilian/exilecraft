package com.cybersicilian.exile_core.worktop;

import com.cybersicilian.exile_core.cue.Handed;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.world.entity.player.Player;
import javax.annotation.Nullable;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
 * <p>A worktop may also float what it would make over its top ({@link #preview}), turned to whoever looks.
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
    /** Marks a display that floats what the block would make: shown, never one of its items. */
    private static final String PREVIEW = "preview";
    /** Half size: about how big a part or tool looks set down on a block. */
    public static final float SCALE = 0.5F;
    /** Just above the top face, so a flat item doesn't flicker into it. */
    private static final double LIFT = 1.0 / 32.0;
    /** A preview floats this far over the top, this big, as a stump floats what its grid makes. */
    private static final double PREVIEW_LIFT = 0.45;
    private static final float PREVIEW_SCALE = 0.4F;

    /** A piece set down comes from a hand within this many blocks, over the last of the way only. */
    private static final double REACH = 5, GLIDE = 0.8;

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
        CompoundTag mark = new CompoundTag();
        mark.putString(SLOT, slot);
        mark.putInt(ORDER, nextOrder(level, pos));
        Vec3 at = spot(pos, offset);
        Settling.add(spawn(level, pos, at, from(level, at), stack, rotation, scale * Settling.SMALL, "fixed", mark), rotation, scale);
        return previous;
    }

    /** A paid worker output needs an affirmative placement before custody
     * changes. Never evict an earlier load, and do not infer failure from
     * a later poll after automation may already have collected the item. */
    public static boolean placeIfEmpty(ServerLevel level, BlockPos pos, String slot, ItemStack stack, Vector3f offset) {
        if (stack.isEmpty() || find(level, pos, slot).isPresent()) return false;
        var mark = new CompoundTag();
        mark.putString(SLOT, slot);
        mark.putInt(ORDER, nextOrder(level, pos));
        Vec3 at = spot(pos, offset);
        var rotation = flat();
        var display = prepare(level, pos, at, from(level, at), stack, rotation, SCALE * Settling.SMALL, "fixed", mark);
        if (display == null || !ItemStack.matches(stack, stackOf(display))
                || !level.addFreshEntity(display)) return false;
        Settling.add(display, rotation, SCALE);
        return true;
    }

    /** The way to the hand a piece set at {@code at} came from: the nearest player's, or straight up with nobody by. */
    private static Vector3f from(ServerLevel level, Vec3 at) {
        Player by = level.getNearestPlayer(at.x, at.y, at.z, REACH, p -> !p.isSpectator() && !(p instanceof FakePlayer));
        if (by == null) return new Vector3f(0, 0.3F, 0);
        Vec3 way = by.getEyePosition().add(0, -0.5, 0).subtract(at);
        return way.scale(Math.min(1, GLIDE / Math.max(GLIDE, way.length()))).toVector3f();
    }

    /**
     * Shows a blow on {@code slot}'s item, lying flat at {@link #SCALE}: it jolts round a little and stands lower and
     * wider the further {@code done} it is (0 to 1), by {@code give} at the end.
     */
    public static void beaten(ServerLevel level, BlockPos pos, String slot, float done, float give) {
        float flat = give * Math.clamp(done, 0, 1), wide = SCALE * (1 + flat / 2);
        float jolt = (level.random.nextFloat() - 0.5f) * 0.5f;
        find(level, pos, slot).ifPresent(d -> {
            CompoundTag nbt = d.saveWithoutId(new CompoundTag());
            pose(nbt, new Vector3f(), flat().rotateZ(jolt), new Vector3f(wide, wide, SCALE * (1 - flat)));
            nbt.putInt("start_interpolation", 0);
            nbt.putInt("interpolation_duration", 3);
            d.load(nbt);
            Settling.forget(d);
        });
    }

    /** Where an item set at {@code offset} from the top centre of the block lies, in world coordinates. */
    public static Vec3 spot(BlockPos pos, Vector3f offset) {
        return new Vec3(pos.getX() + 0.5 + offset.x(), pos.getY() + 1 + LIFT + offset.y(), pos.getZ() + 0.5 + offset.z());
    }

    /**
     * Floats what the block would make over its top, turned toward whoever looks, as a stump floats what its grid
     * makes; {@link ItemStack#EMPTY} takes it down. A preview is not one of the block's items: nothing takes it, it
     * never drops, and it goes with the block.
     *
     * @return true when the preview appeared or changed (the station may want a sound)
     */
    public static boolean preview(ServerLevel level, BlockPos pos, ItemStack stack) {
        List<Display.ItemDisplay> shown = previews(level, pos);
        if (stack.isEmpty()) {
            shown.forEach(Display.ItemDisplay::discard);
            return false;
        }
        if (!shown.isEmpty()) {
            Display.ItemDisplay d = shown.getFirst();
            if (ItemStack.isSameItemSameComponents(stackOf(d), stack)) {
                return false;
            }
            d.getSlot(0).set(stack.copyWithCount(1));
            return true;
        }
        CompoundTag mark = new CompoundTag();
        mark.putBoolean(PREVIEW, true);
        Vec3 at = Vec3.atBottomCenterOf(pos).add(0, 1 + PREVIEW_LIFT, 0);
        spawn(level, pos, at, new Vector3f(), stack.copyWithCount(1), new Quaternionf(), PREVIEW_SCALE, "vertical", mark);
        return true;
    }

    /** A display of {@code stack} at {@code at}, drawn {@code shift} away from there, marked as this block's with {@code mark}. */
    @Nullable
    private static Display.ItemDisplay spawn(ServerLevel level, BlockPos pos, Vec3 at, Vector3f shift, ItemStack stack, Quaternionf rotation, float scale,
            String billboard, CompoundTag mark) {
        var display = prepare(level, pos, at, shift, stack, rotation, scale, billboard, mark);
        if (display != null) level.addFreshEntity(display);
        return display;
    }

    @Nullable
    private static Display.ItemDisplay prepare(ServerLevel level, BlockPos pos, Vec3 at, Vector3f shift,
            ItemStack stack, Quaternionf rotation, float scale, String billboard, CompoundTag mark) {
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level);
        if (display == null) {
            return null;
        }
        display.moveTo(at.x, at.y, at.z, 0F, 0F);
        // The display's setters are private: its own save format is the public way in.
        CompoundTag nbt = display.saveWithoutId(new CompoundTag());
        nbt.putString("item_display", "fixed");
        nbt.putString("billboard", billboard);
        pose(nbt, shift, rotation, new Vector3f(scale));
        display.load(nbt);
        display.getSlot(0).set(stack.copy());
        mark.putLong(POS, pos.asLong());
        display.getPersistentData().put(TAG, mark);
        display.addTag(TAG);
        return display;
    }

    static void pose(CompoundTag nbt, Vector3f shift, Quaternionf rotation, Vector3f scale) {
        Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, new Transformation(shift, rotation, scale, null))
                .ifSuccess(t -> nbt.put("transformation", t));
    }

    /** A copy of what is in {@code slot}, or {@link ItemStack#EMPTY}. */
    public static ItemStack get(ServerLevel level, BlockPos pos, String slot) {
        return find(level, pos, slot).map(d -> stackOf(d).copy()).orElse(ItemStack.EMPTY);
    }

    /** Takes what is in {@code slot} off the block. */
    public static ItemStack take(ServerLevel level, BlockPos pos, String slot) {
        return find(level, pos, slot).map(Worktop::remove).orElse(ItemStack.EMPTY);
    }

    /** As {@link #take(ServerLevel, BlockPos, String)}, for {@code taker}: it flies from where it lies to their hand ({@link Handed}). */
    public static ItemStack take(ServerLevel level, BlockPos pos, String slot, Entity taker) {
        Optional<Display.ItemDisplay> there = find(level, pos, slot);
        there.ifPresent(d -> Handed.fly(taker, List.of(lying(d))));
        return there.map(Worktop::remove).orElse(ItemStack.EMPTY);
    }

    /** A display's item as clients see it now, beaten flat or still on its way down. */
    private static Handed.Piece lying(Display.ItemDisplay d) {
        Transformation is = Transformation.EXTENDED_CODEC.parse(NbtOps.INSTANCE, d.saveWithoutId(new CompoundTag()).get("transformation"))
                .result().orElseGet(Transformation::identity);
        Vector3f shift = is.getTranslation();
        // a display draws its item turned half round
        return new Handed.Piece(stackOf(d), d.position().add(shift.x(), shift.y(), shift.z()),
                is.getLeftRotation().rotateY((float) Math.PI), is.getScale().x());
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
        preview(level, pos, ItemStack.EMPTY);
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

    /** The work done so far on {@code slot}'s item, without adding any (a tell reads it, #2627); 0 when empty. */
    public static int worked(ServerLevel level, BlockPos pos, String slot) {
        return find(level, pos, slot).map(d -> mark(d).getInt(WORK)).orElse(0);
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
        return marked(level, pos).stream().filter(d -> !mark(d).getBoolean(PREVIEW))
                .sorted(Comparator.comparingInt(d -> mark(d).getInt(ORDER))).toList();
    }

    private static List<Display.ItemDisplay> previews(ServerLevel level, BlockPos pos) {
        return marked(level, pos).stream().filter(d -> mark(d).getBoolean(PREVIEW)).toList();
    }

    /** Every display marked as this block's: its items and its preview. */
    private static List<Display.ItemDisplay> marked(ServerLevel level, BlockPos pos) {
        long key = pos.asLong();
        return level.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(pos).inflate(1.0),
                d -> d.isAlive() && d.getPersistentData().contains(TAG, Tag.TAG_COMPOUND) && mark(d).getLong(POS) == key);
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
