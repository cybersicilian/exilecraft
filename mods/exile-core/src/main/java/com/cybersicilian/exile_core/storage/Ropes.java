package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Roping stick posts into stockpiles (Ian, 29 Nov 2026). Use cordage on a post to tie a rope to it, then on the next
 * corner post to string the rope across, and so on around the loop; each rope costs one cordage per
 * {@code rope_blocks_per_cordage} blocks of its length, rounded up. A post holds at most two ropes. When the ropes
 * close a loop of four posts standing at the corners of a rectangle on one level, the ground strictly inside the
 * posts becomes a stockpile, within the size the closing player's Construction allows. Other closed shapes are
 * refused with a reason; general quadrilaterals are not supported (the stockpile volume is a box).
 *
 * <p>Cutting a rope (shears or a blade on a post) or breaking a post drops the rope's cordage and dissolves any
 * stockpile it bounded; the blocks stay. The rope a player is holding (tied to one post, not yet strung) stays with
 * the player ({@link #HOLDING}) through a logout or a restart, until it is strung, untied, or its post is gone.
 */
public final class Ropes {
    /** Where the rope a player holds is tied: a player attachment, so it survives a logout and a restart (#269). */
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    private static final Supplier<AttachmentType<GlobalPos>> HOLDING = ATTACHMENTS.register("held_rope",
            () -> AttachmentType.builder(() -> GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO)).serialize(GlobalPos.CODEC).build());
    private static final int TELL_RADIUS = 16;

    private Ropes() {}

    public static boolean isCutter(ItemStack s) {
        return !s.isEmpty() && (s.canPerformAction(ItemAbilities.SHEARS_DIG) || s.canPerformAction(ItemAbilities.SWORD_DIG)
                || s.is(Tags.Items.TOOLS_SHEAR) || s.is(ItemTags.SWORDS));
    }

    static Stockpiles.Size sizeFor(ServerPlayer player) {
        return StockpileSizeTable.INSTANCE.sizeFor(ExileXp.of(player).level(Skill.CONSTRUCTION));
    }

    @Nullable
    private static StickPostBlockEntity post(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof StickPostBlockEntity p ? p : null;
    }

    // --- tying ------------------------------------------------------------------------------------------------

    static void tie(ServerPlayer player, ServerLevel level, BlockPos pos, InteractionHand hand) {
        StickPostBlockEntity here = post(level, pos);
        if (here == null) return;
        Stockpiles.Size size = sizeFor(player);
        int reach = size.maxSide() + 1;
        GlobalPos held = player.getExistingDataOrNull(HOLDING);
        StickPostBlockEntity from = held != null && held.dimension().equals(level.dimension()) ? post(level, held.pos()) : null;

        if (from == null) {
            if (here.ropes().size() >= StickPostBlockEntity.MAX_ROPES) {
                Cue.no(player, pos);
                return;
            }
            player.setData(HOLDING, GlobalPos.of(level.dimension(), pos.immutable()));
            level.playSound(null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.6f, 1.3f);   // knotted on, paying out
            return;
        }
        BlockPos a = from.getBlockPos();
        if (a.equals(pos)) {
            player.removeData(HOLDING);
            level.playSound(null, pos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 0.6f, 1.3f);
            return;
        }
        int dx = Math.abs(a.getX() - pos.getX()), dz = Math.abs(a.getZ() - pos.getZ());
        if (a.getY() != pos.getY()) {
            Cue.no(player, pos);
            return;
        }
        if (dx > reach || dz > reach) {
            Cue.no(player, pos);   // the rope won't reach (Construction lets it run longer)
            return;
        }
        if (from.ropeTo(pos) != null) {
            Cue.no(player, pos);
            return;
        }
        if (from.ropes().size() >= StickPostBlockEntity.MAX_ROPES || here.ropes().size() >= StickPostBlockEntity.MAX_ROPES) {
            Cue.no(player, pos);
            return;
        }
        int cost = StockpileSizeTable.INSTANCE.cordageFor(Math.sqrt((double) dx * dx + (double) dz * dz));
        Item used = player.getItemInHand(hand).getItem();
        if (!player.getAbilities().instabuild) {
            int have = count(player.getInventory());
            if (have < cost) {
                Cue.want(player, pos, Cue.of(StockpileRegistry.CORDAGE));
                return;
            }
            used = consume(player, hand, cost);
        }
        from.addRope(new StickPostBlockEntity.Rope(pos.immutable(), cost, used));
        here.addRope(new StickPostBlockEntity.Rope(a, cost, used));
        level.playSound(null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1f, 1f);

        List<BlockPos> loop = loop(level, a, pos);
        if (loop == null) {
            player.setData(HOLDING, GlobalPos.of(level.dimension(), pos.immutable()));
            return;
        }
        player.removeData(HOLDING);
        close(player, level, loop, size);
    }

    private static int count(Inventory inv) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(StockpileRegistry.CORDAGE)) n += s.getCount();
        }
        return n;
    }

    /** Takes {@code n} cordage, from the hand first; returns the kind taken first (what a cut gives back). */
    private static Item consume(ServerPlayer player, InteractionHand hand, int n) {
        ItemStack hold = player.getItemInHand(hand);
        Item first = hold.getItem();
        int take = Math.min(n, hold.getCount());
        hold.shrink(take);
        n -= take;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(StockpileRegistry.CORDAGE)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
        inv.setChanged();
        return first;
    }

    /** The posts of the closed loop through the new rope a-b, in order from a, or null when the ropes do not close. */
    @Nullable
    static List<BlockPos> loop(Level level, BlockPos a, BlockPos b) {
        List<BlockPos> chain = new ArrayList<>(List.of(a, b));
        BlockPos prev = a, cur = b;
        for (int step = 0; step < 16; step++) {
            StickPostBlockEntity p = post(level, cur);
            if (p == null) return null;
            BlockPos next = null;
            for (StickPostBlockEntity.Rope r : p.ropes()) {
                if (!r.to().equals(prev)) {
                    next = r.to();
                    break;
                }
            }
            if (next == null) return null;
            if (next.equals(a)) return chain;
            if (chain.contains(next)) return null;
            chain.add(next);
            prev = cur;
            cur = next;
        }
        return null;
    }

    /** A loop has closed: make it a stockpile if it is four posts at the corners of a rectangle that fits. */
    private static void close(ServerPlayer player, ServerLevel level, List<BlockPos> loop, Stockpiles.Size size) {
        if (loop.size() != 4) {
            refuse(player, loop);
            return;
        }
        Set<Integer> xs = new HashSet<>(), zs = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            BlockPos p = loop.get(i), q = loop.get((i + 1) % 4);
            xs.add(p.getX());
            zs.add(p.getZ());
            // Each side runs along one axis: exactly one of x and z changes.
            if ((p.getX() != q.getX()) == (p.getZ() != q.getZ())) {
                refuse(player, loop);
                return;
            }
        }
        if (xs.size() != 2 || zs.size() != 2) {
            refuse(player, loop);
            return;
        }
        int x0 = xs.stream().min(Integer::compare).orElseThrow(), x1 = xs.stream().max(Integer::compare).orElseThrow();
        int z0 = zs.stream().min(Integer::compare).orElseThrow(), z1 = zs.stream().max(Integer::compare).orElseThrow();
        int y = loop.get(0).getY();
        int w = x1 - x0 - 1, d = z1 - z0 - 1;
        if (w < 1 || d < 1) {
            refuse(player, loop);
            return;
        }
        if (w > size.maxSide() || d > size.maxSide()) {
            refuse(player, loop);
            return;
        }
        StockpileData data = StockpileData.get(level);
        Stockpiles.Area area = Stockpiles.Area.inside(new Pos(x0, y, z0), new Pos(x1, y, z1), size.maxHeight());
        if (!data.touching(new BlockPos(area.minX(), y, area.minZ()), new BlockPos(area.maxX(), area.topY(), area.maxZ())).isEmpty()) {
            refuse(player, loop);
            return;
        }
        data.add(area, size.maxHeight());
        Stockpiles.Area live = StockpileWatcher.recompute(level, area);
        level.playSound(null, new BlockPos(x0, y, z0), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
        Cue.done(level, new BlockPos(x0, y, z0));   // the floor and the tally slate appear on the corner post
        ExileHints.fire(player, "stockpile", "exile_core:stockpile",
                com.cybersicilian.exile_core.hints.HintTip.Where.of(level.getBlockState(new BlockPos(x0, y, z0)), new BlockPos(x0, y, z0)));
    }

    // --- cutting and breaking ---------------------------------------------------------------------------------

    /** Shears or a blade on a post: cut every rope tied to it, giving the cordage back. */
    static void cut(ServerPlayer player, ServerLevel level, BlockPos pos) {
        StickPostBlockEntity here = post(level, pos);
        if (here == null || here.ropes().isEmpty()) return;
        for (StickPostBlockEntity.Rope r : here.ropes()) {
            dissolveAlong(level, pos, r.to());
            here.removeRope(r.to());
            StickPostBlockEntity other = post(level, r.to());
            if (other != null) other.removeRope(pos);
            refund(level, pos, r);
        }
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1f, 1f);
    }

    /** A post is going: its ropes come down with it, and any stockpile it cornered is gone. */
    static void removed(ServerLevel level, BlockPos pos, StickPostBlockEntity be) {
        Stockpiles.Area a = StockpileData.get(level).byCorner(pos);
        if (a != null) dissolve(level, a);
        for (StickPostBlockEntity.Rope r : be.ropes()) {
            StickPostBlockEntity other = post(level, r.to());
            if (other != null) other.removeRope(pos);
            refund(level, pos, r);
        }
    }

    private static void refund(ServerLevel level, BlockPos pos, StickPostBlockEntity.Rope r) {
        int n = r.cost();
        ItemStack proto = new ItemStack(r.cordage());
        if (proto.isEmpty()) return;
        while (n > 0) {
            int c = Math.min(n, proto.getMaxStackSize());
            Block.popResource(level, pos, proto.copyWithCount(c));
            n -= c;
        }
    }

    /** Dissolves the stockpile bounded by the rope between posts p and q, if there is one. */
    private static void dissolveAlong(ServerLevel level, BlockPos p, BlockPos q) {
        Stockpiles.Area a = StockpileData.get(level).byCorner(p);
        if (a != null && StockpileData.corners(a).contains(q)) dissolve(level, a);
    }

    static void dissolve(ServerLevel level, Stockpiles.Area a) {
        StockpileData.get(level).removeByStake(StockpileData.block(a.stakeA()));
        BlockPos owner = StockpileData.block(a.stakeA());
        StickPostBlockEntity o = post(level, owner);
        if (o != null) o.clearStockpile();
        double cx = (a.minX() + a.maxX() + 1) / 2.0, cz = (a.minZ() + a.maxZ() + 1) / 2.0;
        // the cordon drops: everyone near hears the rope go slack
        level.playSound(null, cx, a.y(), cz, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 1f, 0.8f);
    }

    /** A loop that won't make a stockpile: dust puffs at each of its posts, and the knock. */
    private static void refuse(ServerPlayer player, List<BlockPos> loop) {
        for (BlockPos p : loop) Cue.mark(player, p);
        if (!loop.isEmpty()) Cue.no(player, loop.get(loop.size() - 1));
    }
}
