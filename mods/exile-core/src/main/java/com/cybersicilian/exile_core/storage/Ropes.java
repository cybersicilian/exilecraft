package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.net.ToClient;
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
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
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
    /** How near another player must be to be told of a held rope (each client draws it only where its post is loaded). */
    private static final int SEEN_RADIUS = 64;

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
                Cue.no(player, pos, Why.FULL);
                return;
            }
            hold(player, level, pos);
            level.playSound(null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.6f, 1.3f);   // knotted on, paying out
            return;
        }
        BlockPos a = from.getBlockPos();
        if (a.equals(pos)) {
            letGo(player);
            level.playSound(null, pos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 0.6f, 1.3f);
            return;
        }
        int dx = Math.abs(a.getX() - pos.getX()), dz = Math.abs(a.getZ() - pos.getZ());
        if (a.getY() != pos.getY()) {
            Cue.no(player, pos, Why.PLACE);
            return;
        }
        if (dx > reach || dz > reach) {
            Cue.no(player, pos, Why.PLACE);   // the rope won't reach (Construction lets it run longer)
            return;
        }
        if (from.ropeTo(pos) != null) {
            Cue.no(player, pos, Why.DONE);
            return;
        }
        if (from.ropes().size() >= StickPostBlockEntity.MAX_ROPES || here.ropes().size() >= StickPostBlockEntity.MAX_ROPES) {
            Cue.no(player, pos, Why.FULL);
            return;
        }
        int cost = StockpileSizeTable.INSTANCE.cordageFor(Math.sqrt((double) dx * dx + (double) dz * dz));
        Item used = player.getItemInHand(hand).getItem();
        if (!player.getAbilities().instabuild) {
            int have = cordageIn(player.getInventory());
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
            hold(player, level, pos);
            return;
        }
        letGo(player);
        close(player, level, loop, size);
    }

    // --- the rope in hand -------------------------------------------------------------------------------------

    private static void hold(ServerPlayer player, ServerLevel level, BlockPos post) {
        player.setData(HOLDING, GlobalPos.of(level.dimension(), post.immutable()));
        syncHeld(player);
    }

    private static void letGo(ServerPlayer player) {
        player.removeData(HOLDING);
        syncHeld(player);
    }

    /** The rope a player holds, as the client draws it: none when it is tied in another dimension. */
    private static StockpilePayloads.HeldRope heldRope(ServerPlayer player) {
        GlobalPos held = player.getExistingDataOrNull(HOLDING);
        BlockPos post = held != null && held.dimension().equals(player.level().dimension()) ? held.pos() : null;
        return new StockpilePayloads.HeldRope(player.getId(), post, sizeFor(player).maxSide());
    }

    /** Tells the holder and the players near them, so the rope is drawn from its post into the holder's hand. */
    private static void syncHeld(ServerPlayer player) {
        StockpilePayloads.HeldRope msg = heldRope(player);
        ToClient.send(player, msg);
        for (ServerPlayer near : player.serverLevel().players()) {
            if (near != player && near.distanceToSqr(player) < SEEN_RADIUS * SEEN_RADIUS) ToClient.send(near, msg);
        }
    }

    /** Keeps clients' held ropes true across a login, a change of dimension, and players coming into sight. */
    static void listen() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.getExistingDataOrNull(HOLDING) != null) syncHeld(sp);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.getExistingDataOrNull(HOLDING) != null) syncHeld(sp);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer held && e.getEntity() instanceof ServerPlayer watcher
                    && held.getExistingDataOrNull(HOLDING) != null) ToClient.send(watcher, heldRope(held));
        });
    }

    /** How much cordage of any kind the inventory holds. */
    public static int cordageIn(Inventory inv) {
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
    public static List<BlockPos> loop(Level level, BlockPos a, BlockPos b) {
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

    /** The corners of a rectangle of posts on one level: x0 < x1 and z0 < z1. */
    public record Corners(int x0, int z0, int x1, int z1, int y) {
        /** Ground inside the posts, east-west. */
        public int width() { return x1 - x0 - 1; }

        /** Ground inside the posts, north-south. */
        public int depth() { return z1 - z0 - 1; }

        /** Whether a stockpile this size is within {@code maxSide} each way. */
        public boolean fits(int maxSide) { return width() <= maxSide && depth() <= maxSide; }
    }

    /**
     * The rectangle a closed loop of posts stands at the corners of, or null when it is not four posts, each side running
     * along one axis, with at least one block of ground between them each way. The server's rule for closing a stockpile,
     * and the roping guide's preview of it.
     */
    @Nullable
    public static Corners rectangle(List<BlockPos> loop) {
        if (loop.size() != 4) return null;
        Set<Integer> xs = new HashSet<>(), zs = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            BlockPos p = loop.get(i), q = loop.get((i + 1) % 4);
            xs.add(p.getX());
            zs.add(p.getZ());
            // Each side runs along one axis: exactly one of x and z changes.
            if ((p.getX() != q.getX()) == (p.getZ() != q.getZ())) return null;
        }
        if (xs.size() != 2 || zs.size() != 2) return null;
        Corners c = new Corners(xs.stream().min(Integer::compare).orElseThrow(), zs.stream().min(Integer::compare).orElseThrow(),
                xs.stream().max(Integer::compare).orElseThrow(), zs.stream().max(Integer::compare).orElseThrow(), loop.get(0).getY());
        return c.width() < 1 || c.depth() < 1 ? null : c;
    }

    /** A loop has closed: make it a stockpile if it is four posts at the corners of a rectangle that fits. */
    private static void close(ServerPlayer player, ServerLevel level, List<BlockPos> loop, Stockpiles.Size size) {
        Corners c = rectangle(loop);
        if (c == null || !c.fits(size.maxSide())) {
            if (c == null) refuse(player, loop, Why.PLACE, Component.translatableWithFallback(
                    "exile_core.stockpile.shape", "Set four corner posts around a rectangle of clear ground."));
            else refuse(player, loop, Why.UNSKILLED, Component.translatableWithFallback(
                    "exile_core.stockpile.size", "Inside %s × %s. Construction allows up to %s × %s.",
                    c.width(), c.depth(), size.maxSide(), size.maxSide()));
            return;
        }
        int x0 = c.x0(), x1 = c.x1(), z0 = c.z0(), z1 = c.z1(), y = c.y();
        StockpileData data = StockpileData.get(level);
        Stockpiles.Area area = Stockpiles.Area.inside(new Pos(x0, y, z0), new Pos(x1, y, z1), size.maxHeight());
        if (!data.touching(new BlockPos(area.minX(), y, area.minZ()), new BlockPos(area.maxX(), area.topY(), area.maxZ())).isEmpty()) {
            refuse(player, loop, Why.BUSY, Component.translatableWithFallback(
                    "exile_core.stockpile.overlap", "Move the posts clear of the other stockpile."));
            return;
        }
        data.add(area, size.maxHeight());
        data.setOwner(area, com.cybersicilian.exile_core.character.Characters.id(player));
        Stockpiles.Area live = StockpileWatcher.recompute(level, area);
        level.playSound(null, new BlockPos(x0, y, z0), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
        Cue.done(level, new BlockPos(x0, y, z0));   // the floor and the tally slate appear on the corner post
        ExileHints.fire(player, "stockpile", "exile_core:stockpile",
                com.cybersicilian.exile_core.hints.HintTip.Where.of(level.getBlockState(new BlockPos(x0, y, z0)), new BlockPos(x0, y, z0)));
    }

    /**
     * A stockpile roped by a town's own folk, not a player (towns' physical stores, Ian 2026-12-11: "shouldn't
     * settlements have physical stockpiles?"): four stick posts at the corners of a square {@code side} blocks of ground
     * across, the first at {@code corner}, tied round with rope as a player ties them (each rope costs nothing, so
     * cutting them gives nothing back), and closed into a stockpile {@code height} high. The stockpile is an ordinary
     * one: anyone can see it fill, and anyone can take from it. False, with nothing placed, when a corner can't take a
     * post, a post would stand in another block, or the ground is part of a stockpile already.
     */
    public static boolean ropeYard(ServerLevel level, BlockPos corner, int side, int height) {
        if (side < 1 || height < 1) return false;
        int x0 = corner.getX(), z0 = corner.getZ(), x1 = x0 + side + 1, z1 = z0 + side + 1, y = corner.getY();
        List<BlockPos> posts = List.of(new BlockPos(x0, y, z0), new BlockPos(x1, y, z0), new BlockPos(x1, y, z1), new BlockPos(x0, y, z1));
        net.minecraft.world.level.block.state.BlockState post = StockpileRegistry.STICK_POST.get().defaultBlockState();
        for (BlockPos p : posts) {
            if (!level.isLoaded(p) || !level.getBlockState(p).canBeReplaced() || !post.canSurvive(level, p)) return false;
        }
        StockpileData data = StockpileData.get(level);
        Stockpiles.Area area = Stockpiles.Area.inside(new Pos(x0, y, z0), new Pos(x1, y, z1), height);
        if (!data.touching(new BlockPos(area.minX(), y, area.minZ()), new BlockPos(area.maxX(), area.topY(), area.maxZ())).isEmpty()) {
            return false;
        }
        for (BlockPos p : posts) level.setBlock(p, post, Block.UPDATE_ALL);
        Item cord = net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(StockpileRegistry.CORDAGE)
                .flatMap(t -> t.stream().findFirst()).map(net.minecraft.core.Holder::value)
                .orElse(net.minecraft.world.item.Items.STRING);
        for (int i = 0; i < 4; i++) {
            BlockPos a = posts.get(i), b = posts.get((i + 1) % 4);
            StickPostBlockEntity pa = post(level, a), pb = post(level, b);
            if (pa == null || pb == null) return false;   // the posts stand; a player can finish the loop by hand
            pa.addRope(new StickPostBlockEntity.Rope(b, 0, cord));
            pb.addRope(new StickPostBlockEntity.Rope(a, 0, cord));
        }
        data.add(area, height);
        StockpileWatcher.recompute(level, area);
        level.playSound(null, posts.get(0), SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1f, 0.9f);
        return true;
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
    private static void refuse(ServerPlayer player, List<BlockPos> loop, Why why, Component reason) {
        for (BlockPos p : loop) Cue.mark(player, p);
        if (!loop.isEmpty()) Cue.no(player, loop.get(loop.size() - 1), why);
        Cue.read(player, List.of(reason));
    }
}
