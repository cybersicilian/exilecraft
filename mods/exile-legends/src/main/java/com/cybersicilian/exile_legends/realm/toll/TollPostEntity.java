package com.cybersicilian.exile_legends.realm.toll;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.trade.TollPost;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_legends.realm.RealmBorders;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A toll post's law and boom (#1914). The road runs along the post's left and right ({@link #ahead}); the land on
 * each side is a surveyed land of the realms' history, and the law between them ({@link RealmBorders#passage}) sets
 * the post: free (boom up for all), tolled, or shut (boom chained down). Read again every few seconds, so a war or a
 * pact shows at the border as soon as the records turn. Players at the boom pay or pass ({@link TollGate}); road
 * walkers and townsfolk lift it (merchants pay in their own reckoning, {@code roads/MerchantCircuits}). Going round it
 * laden is watched for ({@link TollDodge}, #1939).
 */
@KeepsState.Exempt("Its law is read from the lands on either side of where it stands, and a hand-fixed law belongs to that crossing.")
public class TollPostEntity extends BlockEntity {
    static final int SCAN_TICKS = 5;
    static final int REFRESH_TICKS = 100;
    /** Blocks out along the road a post set down by hand reads each side's land. */
    static final int SIDE_REACH = 24;
    static final int NONE = -1;

    /** Each side's land ({@link LandId#v}): the side the road's {@link #ahead} leads to, and the side behind. */
    int aheadLand = NONE;
    int behindLand = NONE;
    /** Toll share (permille) and packed arms of the realm entered: [0] going ahead, [1] going back. Synced. */
    final int[] share = {0, 0};
    final int[] arms = {NONE, NONE};
    /** A law set by hand (GameTests, a quarrel settled by an operator): its share, or -1 to read the records. */
    int fixedShare = NONE;
    boolean fixedShut;
    final Map<UUID, Long> passes = new HashMap<>();
    final Map<UUID, Long> refused = new HashMap<>();
    /** Players near the post, by entity id: how far along the road from the boom each stood at the last look (#1939). */
    final Map<UUID, Double> sides = new HashMap<>();
    private long openUntil;
    private long nextRefresh;

    public TollPostEntity(BlockPos pos, BlockState state) {
        super(TollInit.POST_ENTITY.get(), pos, state);
    }

    /** The way the road runs that counts as ahead: to the post's left as it faces its boom. */
    public static Direction ahead(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** The cells of a post's boom, out from the post across the road. */
    public static List<BlockPos> boom(BlockPos post, Direction facing) {
        List<BlockPos> out = new ArrayList<>();
        for (int k = 1; k <= 2 * TollPost.HALF_BOOM + 1; k++) out.add(post.relative(facing, k));
        return out;
    }

    /** The middle of the road at the boom. */
    public static Vec3 middle(BlockPos post, Direction facing) {
        return Vec3.atBottomCenterOf(post.relative(facing, TollPost.HALF_BOOM + 1));
    }

    /** Takes the boom away with its post. */
    static void clearBoom(Level level, BlockPos post, Direction facing) {
        for (BlockPos p : boom(post, facing)) {
            if (level.getBlockState(p).getBlock() instanceof TollBarBlock) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** A realm raises its post: the lands each side are known, the boom laid, the law read. */
    public void raise(ServerLevel level, LandId behind, LandId ahead) {
        behindLand = behind.v();
        aheadLand = ahead.v();
        lay(level, getBlockState());
        refresh(level);
    }

    /** Set down by hand: each side's land is read along the road, the boom laid, the law read. */
    public void settle(ServerLevel level) {
        Direction facing = getBlockState().getValue(TollPostBlock.FACING);
        BlockPos mid = BlockPos.containing(middle(worldPosition, facing));
        Direction ahead = ahead(facing);
        aheadLand = RealmBorders.landAt(level, mid.relative(ahead, SIDE_REACH)).map(LandId::v).orElse(NONE);
        behindLand = RealmBorders.landAt(level, mid.relative(ahead.getOpposite(), SIDE_REACH)).map(LandId::v).orElse(NONE);
        lay(level, getBlockState());
        refresh(level);
    }

    /** Fixes the law by hand: a share in permille, or shut. */
    public void fix(ServerLevel level, int permille, boolean shut) {
        fixedShare = Math.max(0, permille);
        fixedShut = shut;
        refresh(level);
    }

    public int share(int way) {
        return share[way];
    }

    /** The arms of the realm entered going {@code way} (0 ahead, 1 back), if a realm holds it. */
    public Optional<Arms> arms(int way) {
        int v = arms[way];
        if (v < 0) return Optional.empty();
        return Optional.of(new Arms(v & 15, (v >> 4) & 15, Arms.Division.values()[v >> 8]));
    }

    private static int pack(Optional<Arms> a) {
        return a.map(x -> x.field() | x.charge() << 4 | x.division().ordinal() << 8).orElse(NONE);
    }

    void tick(ServerLevel level, BlockState state) {
        long now = level.getGameTime();
        if (Math.floorMod(now + worldPosition.hashCode(), SCAN_TICKS) != 0) return;
        look(level, state);
    }

    /** One look, every {@link #SCAN_TICKS}: the law read again when due, the watch kept, the boom lifted or lowered. */
    void look(ServerLevel level, BlockState state) {
        long now = level.getGameTime();
        if (now >= nextRefresh) {
            refresh(level);
            state = getBlockState();
        }
        TollDodge.watch(this, level, state);   // going round it trains Tax Evasion; seen, it is fraud (#1501)
        TollPostBlock.Law law = state.getValue(TollPostBlock.LAW);
        boolean open = state.getValue(TollPostBlock.OPEN);
        if (law == TollPostBlock.Law.SHUT) {
            if (open) setBoom(level, state, false);
            return;
        }
        boolean lift = false;
        Direction facing = state.getValue(TollPostBlock.FACING), ahead = ahead(facing);
        Vec3 mid = middle(worldPosition, facing);
        AABB zone = new AABB(mid, mid).inflate(TollPost.HALF_BOOM + 1, 2, TollPost.HALF_BOOM + 1);
        for (Entity e : level.getEntities((Entity) null, zone, TollPostEntity::walksRoads)) {
            if (!TollPost.atBoom(e.getX() - mid.x, e.getZ() - mid.z, ahead.getStepX(), ahead.getStepZ())) continue;
            if (e instanceof net.minecraft.server.level.ServerPlayer p) {
                if (!p.isSpectator() && TollGate.pass(this, level, state, p, false)) lift = true;
            } else {
                lift = true;
            }
        }
        if (lift) {
            openUntil = now + TollPost.OPEN_TICKS;
            if (!open) setBoom(level, state, true);
        } else if (open && now >= openUntil && law != TollPostBlock.Law.FREE && !occupied(level, facing)) {
            setBoom(level, state, false);
        }
    }

    /** One click on the post: pay for what you carry, and the boom lifts long enough to walk to it. */
    void pay(net.minecraft.server.level.ServerPlayer p, BlockState state, boolean clicked) {
        if (!(level instanceof ServerLevel server) || !TollGate.pass(this, server, state, p, clicked)) return;
        openUntil = server.getGameTime() + 3L * TollPost.OPEN_TICKS;
        if (!state.getValue(TollPostBlock.OPEN)) setBoom(server, state, true);
    }

    /** Who the boom is for: players, and the people of the roads and towns (walkers lift it; beasts don't). */
    private static boolean walksRoads(Entity e) {
        return e instanceof Player || e instanceof AbstractVillager
                || e instanceof com.cybersicilian.exile_commons.world.TownspersonEntity;
    }

    /** Reads the law between the two sides again and shows it on the post and its boom. */
    void refresh(ServerLevel level) {
        nextRefresh = level.getGameTime() + REFRESH_TICKS;
        TollPostBlock.Law law;
        if (fixedShare >= 0) {
            law = fixedShut ? TollPostBlock.Law.SHUT : fixedShare > 0 ? TollPostBlock.Law.TOLLED : TollPostBlock.Law.FREE;
            share[0] = share[1] = fixedShut ? 0 : Math.min(1000, fixedShare);
        } else if (aheadLand == NONE || behindLand == NONE) {
            law = TollPostBlock.Law.FREE;
            share[0] = share[1] = 0;
        } else {
            LandId a = new LandId(aheadLand), b = new LandId(behindLand);
            Optional<TradeLaw.Passage> go = RealmBorders.passage(level.getServer(), b, a);
            Optional<TradeLaw.Passage> back = RealmBorders.passage(level.getServer(), a, b);
            share[0] = go.map(TradeLaw.Passage::tollPermille).orElse(0);
            share[1] = back.map(TradeLaw.Passage::tollPermille).orElse(0);
            boolean shut = go.filter(p -> p.kind() == TradeLaw.Kind.CLOSED).isPresent()
                    || back.filter(p -> p.kind() == TradeLaw.Kind.CLOSED).isPresent();
            law = shut ? TollPostBlock.Law.SHUT : share[0] + share[1] > 0 ? TollPostBlock.Law.TOLLED : TollPostBlock.Law.FREE;
            arms[0] = pack(RealmBorders.arms(level.getServer(), a));
            arms[1] = pack(RealmBorders.arms(level.getServer(), b));
        }
        BlockState state = getBlockState();
        BlockState next = state.setValue(TollPostBlock.LAW, law);
        if (law == TollPostBlock.Law.FREE) next = next.setValue(TollPostBlock.OPEN, true);
        if (law == TollPostBlock.Law.SHUT) next = next.setValue(TollPostBlock.OPEN, false);
        if (next != state) setBoom(level, next, next.getValue(TollPostBlock.OPEN));
        setChanged();
        level.sendBlockUpdated(worldPosition, next, next, Block.UPDATE_CLIENTS);
    }

    /** Lifts or lowers the boom, chained when the law shuts the road; a length knocked out is put back as it comes down. */
    void setBoom(ServerLevel level, BlockState state, boolean open) {
        BlockState post = state.setValue(TollPostBlock.OPEN, open);
        if (getBlockState() != post) level.setBlock(worldPosition, post, Block.UPDATE_ALL);
        boolean shut = post.getValue(TollPostBlock.LAW) == TollPostBlock.Law.SHUT;
        Direction facing = post.getValue(TollPostBlock.FACING);
        TollBarBlock bar = TollInit.BAR.get();
        for (BlockPos p : boom(worldPosition, facing)) {
            BlockState at = level.getBlockState(p);
            boolean mine = at.is(bar) && at.getValue(TollBarBlock.AXIS) == facing.getAxis();
            if (!mine && (open || !freeCell(level, p))) continue;
            BlockState want = bar.down(facing.getAxis(), shut).setValue(TollBarBlock.OPEN, open);
            if (at != want) level.setBlock(p, want, Block.UPDATE_ALL);
        }
        level.playSound(null, worldPosition, open ? net.minecraft.sounds.SoundEvents.FENCE_GATE_OPEN
                : net.minecraft.sounds.SoundEvents.FENCE_GATE_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.7F);
    }

    /** Lays the boom down across the road where the ground lets it. */
    private void lay(ServerLevel level, BlockState state) {
        setBoom(level, state.setValue(TollPostBlock.OPEN, false), false);
    }

    private static boolean freeCell(Level level, BlockPos p) {
        BlockState at = level.getBlockState(p);
        return at.canBeReplaced() && at.getFluidState().isEmpty();
    }

    /** Whether anyone stands in the boom's cells, so it isn't lowered onto them. */
    private boolean occupied(Level level, Direction facing) {
        for (BlockPos p : boom(worldPosition, facing)) {
            if (!level.getEntities((Entity) null, new AABB(p), e -> !e.isSpectator()).isEmpty()) return true;
        }
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("ahead", aheadLand);
        tag.putInt("behind", behindLand);
        if (fixedShare >= 0) {
            tag.putInt("fixed", fixedShare);
            tag.putBoolean("fixed_shut", fixedShut);
        }
        saveShown(tag);
    }

    private void saveShown(CompoundTag tag) {
        tag.putIntArray("share", share);
        tag.putIntArray("arms", arms);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("ahead")) aheadLand = tag.getInt("ahead");
        if (tag.contains("behind")) behindLand = tag.getInt("behind");
        fixedShare = tag.contains("fixed") ? tag.getInt("fixed") : NONE;
        fixedShut = tag.getBoolean("fixed_shut");
        int[] s = tag.getIntArray("share"), a = tag.getIntArray("arms");
        if (s.length == 2) System.arraycopy(s, 0, share, 0, 2);
        if (a.length == 2) System.arraycopy(a, 0, arms, 0, 2);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShown(tag);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
