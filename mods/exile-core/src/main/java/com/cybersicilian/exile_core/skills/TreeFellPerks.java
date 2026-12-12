package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.compat.TreeWork;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Logging's felling perks on Dynamic Trees' trees (#2421; DT's branches and rooty soil are known by tag, its radius
 * through {@link TreeWork#radius}):
 * <ul>
 *   <li><b>Domino</b>: the tree you fell knocks down the next one standing where it falls (the way you face, within the
 *       felled trunk's height). One more tree a fell, not a chain.</li>
 *   <li><b>Stump Puller</b>: with a shovel or axe, breaking the top of a stump pulls the whole stump out, its rooty soil
 *       with it, and the roots give their wood once more.</li>
 *   <li><b>Lumberlord</b>: a giant's thick trunk (radius past an ordinary tree's 8) gives way to one axe cut.</li>
 * </ul>
 * {@link LoggingPerks} calls {@link #init} and passes each felling to {@link #domino}.
 */
public final class TreeFellPerks {
    public static final String DOMINO = "logging.domino", STUMP_PULLER = "logging.stump_puller", LUMBERLORD = "logging.lumberlord";
    static final TagKey<Block> BRANCHES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("dynamictrees", "branches"));
    static final TagKey<Block> ROOTY = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("dynamictrees", "rooty_soil"));
    /** Domino: the shortest and longest reach of a falling tree, and how far either side of its line it still hits. */
    static final int MIN_REACH = 4, MAX_REACH = 16, SPREAD = 1, BASE_SEARCH = 3;
    /** Stump Puller: the tallest stump pulled whole. */
    static final int STUMP = 4;
    /** Lumberlord: the radius above which a trunk is a giant's, and the dig speed that takes it in one cut. */
    static final int GIANT = 8;
    static final float ONE_CUT = 10_000F;

    /** Set while a perk breaks blocks of its own, so those breaks don't start another. */
    private static boolean working;

    private TreeFellPerks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(TreeFellPerks::onBreak);
        NeoForge.EVENT_BUS.addListener(TreeFellPerks::onBreakSpeed);
    }

    /** Domino: {@code p} felled the tree cut at {@code cut}; the next tree in its path goes next tick. */
    static void domino(ServerPlayer p, BlockPos cut) {
        if (working || !ExileSkills.has(p, DOMINO)) return;
        ServerLevel level = p.serverLevel();
        int reach = Math.max(MIN_REACH, Math.min(MAX_REACH, trunk(level, cut)));
        Direction notched = LoggingPerks.notchDirection(cut);
        Direction fall = notched != null ? notched : p.getDirection();
        BlockPos base = nextTree(level, cut, fall, reach);
        if (base == null) return;
        later(level, () -> {
            if (p.isRemoved() || !level.getBlockState(base).is(BRANCHES)) return;
            work(() -> p.gameMode.destroyBlock(base));
        });
    }

    /** Branch blocks straight up from the cut: the felled trunk's height. */
    private static int trunk(LevelAccessor level, BlockPos cut) {
        int h = 0;
        while (h < MAX_REACH && level.getBlockState(cut.above(h + 1)).is(BRANCHES)) h++;
        return h + 1;
    }

    /** The base of the nearest other tree (a branch on rooty soil) along {@code fall} from {@code cut}, or null. */
    private static BlockPos nextTree(LevelAccessor level, BlockPos cut, Direction fall, int reach) {
        Direction side = fall.getClockWise();
        for (int d = 2; d <= reach; d++) {
            for (int s = -SPREAD; s <= SPREAD; s++) {
                BlockPos column = cut.relative(fall, d).relative(side, s);
                for (int dy = -BASE_SEARCH; dy <= BASE_SEARCH; dy++) {
                    BlockPos at = column.above(dy);
                    if (level.getBlockState(at).is(BRANCHES) && level.getBlockState(at.below()).is(ROOTY)) return at;
                }
            }
        }
        return null;
    }

    /** Stump Puller: the top of a stump (a short branch column on rooty soil, nothing above or beside it) comes out whole. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (working || !(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !e.getState().is(BRANCHES)) return;
        ItemStack tool = p.getMainHandItem();
        if (!tool.canPerformAction(ItemAbilities.SHOVEL_DIG) && !tool.canPerformAction(ItemAbilities.AXE_DIG)) return;
        ServerLevel level = p.serverLevel();
        BlockPos top = e.getPos();
        if (level.getBlockState(top.above()).is(BRANCHES)) return;
        for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBlockState(top.relative(d)).is(BRANCHES)) return;
        List<BlockPos> below = new ArrayList<>();
        BlockPos at = top.below();
        while (below.size() < STUMP && level.getBlockState(at).is(BRANCHES)) { below.add(at); at = at.below(); }
        BlockPos soil = at;
        if (!level.getBlockState(soil).is(ROOTY) || !ExileSkills.has(p, STUMP_PULLER)) return;
        List<ItemStack> roots = Block.getDrops(e.getState(), level, top, level.getBlockEntity(top), p, tool);
        later(level, () -> {
            if (p.isRemoved()) return;
            work(() -> {
                for (BlockPos b : below) if (level.getBlockState(b).is(BRANCHES)) p.gameMode.destroyBlock(b);
                if (level.getBlockState(soil).is(ROOTY)) level.destroyBlock(soil, true, p);
            });
            for (ItemStack wood : roots) Block.popResource(level, soil, wood.copy());
        });
    }

    /** Lumberlord: a giant's trunk breaks at the first axe stroke. The server decides the break on the swing. */
    private static void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getState().is(BRANCHES) || TreeWork.radius(e.getState()) <= GIANT
                || !p.getMainHandItem().canPerformAction(ItemAbilities.AXE_DIG) || !ExileSkills.has(p, LUMBERLORD)) return;
        e.setNewSpeed(Math.max(e.getNewSpeed(), ONE_CUT));
    }

    private static void later(ServerLevel level, Runnable r) {
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount() + 1, r));
    }

    private static void work(Runnable r) {
        working = true;
        try {
            r.run();
        } finally {
            working = false;
        }
    }
}
