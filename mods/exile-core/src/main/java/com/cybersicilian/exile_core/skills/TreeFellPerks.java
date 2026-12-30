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
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Logging's felling perks on Dynamic Trees' trees (#2421; DT's branches and rooty soil are known by tag, its radius
 * through {@link TreeWork#radius}):
 * <ul>
 *   <li><b>Domino</b> knocks down the next trunk hit during the Dynamic Trees fall.</li>
 *   <li><b>Stump Puller</b> lifts rooted stumps for usable root wood.</li>
 *   <li><b>Lumberlord</b>: a giant's thick trunk (radius past an ordinary tree's 8) gives way to one axe cut.</li>
 * </ul>
 * {@link LoggingPerks} calls {@link #init}.
 */
public final class TreeFellPerks {
    public static final String DOMINO = "logging.domino", STUMP_PULLER = "logging.stump_puller", LUMBERLORD = "logging.lumberlord";
    static final TagKey<Block> BRANCHES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("dynamictrees", "branches"));
    static final TagKey<Block> ROOTY = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("dynamictrees", "rooty_soil"));
    static final String FELLER = "exile_domino";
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

    static boolean canTopple() { return !working; }

    /** Only an actual intersection on the falling trunk's collision pass can spend its one knockdown. */
    public static void strike(net.minecraft.world.entity.Entity tree, net.minecraft.world.phys.AABB box) {
        if (!(tree.level() instanceof ServerLevel level) || !tree.getPersistentData().hasUUID(FELLER)) return;
        for (var point : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (!level.hasChunkAt(point)) continue;
            var state = level.getBlockState(point);
            if (!state.is(BRANCHES) || !net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(
                    state.getCollisionShape(level, point).move(point.getX(), point.getY(), point.getZ()),
                    net.minecraft.world.phys.shapes.Shapes.create(box), net.minecraft.world.phys.shapes.BooleanOp.AND)) continue;
            var root = TreeWork.root(level, point.immutable());
            if (root == null || root.equals(BlockPos.ZERO) || !level.hasChunkAt(root)
                    || !level.getBlockState(root).is(ROOTY)) continue;
            var owner = tree.getPersistentData().getUUID(FELLER);
            tree.getPersistentData().remove(FELLER);
            var base = root.above();
            if (level.getPlayerByUUID(owner) instanceof ServerPlayer player && NicheActs.real(player)
                    && level.getBlockState(base).is(BRANCHES) && level.mayInteract(player, base))
                work(() -> player.gameMode.destroyBlock(base));
            return;
        }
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
        later(level, () -> {
            if (p.isRemoved() || p.level() != level || !level.hasChunkAt(soil)
                    || level.getBlockState(top).is(BRANCHES)) return;
            work(() -> {
                for (BlockPos b : below) {
                    if (level.getBlockState(b).is(BRANCHES) && (!level.mayInteract(p, b)
                            || !p.gameMode.destroyBlock(b))) return;
                }
                if (level.getBlockState(soil).is(ROOTY) && level.mayInteract(p, soil)
                        && p.gameMode.destroyBlock(soil) && !level.getBlockState(soil).is(ROOTY))
                    Block.popResource(level, soil, new ItemStack(net.minecraft.world.item.Items.MANGROVE_ROOTS));
            });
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
