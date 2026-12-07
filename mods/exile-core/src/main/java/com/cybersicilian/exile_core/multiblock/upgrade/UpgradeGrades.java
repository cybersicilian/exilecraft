package com.cybersicilian.exile_core.multiblock.upgrade;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Tells;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.work.Step;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Why an upgrade stands unlit (#2602, docs/diegetic-tells.md layer 1): one placed against a machine whose grade is
 * below its act counts for nothing ({@link UpgradeSearch#grade}). Each machine's search lists those it reached
 * ({@code Result.overGrade}), and {@link MachineUpgrades#mark} keeps them here, per level, by position, with the act each
 * needs. An empty hand on one answers with the why-mark and a ghost of the core that lifts the machine to that grade
 * ({@link UpgradeTable#coreFor}), or the plain "too early" mark when no core reaches it. Looked at, it tells the same at
 * rest ({@link #tellAt}): the core's ghost as the next thing to bring, which no hand or hopper can load into it.
 *
 * <p>Kept in memory only: a machine's next search (on load, or when its upgrades change) writes it again.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class UpgradeGrades {
    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> OVER = new ConcurrentHashMap<>();

    private UpgradeGrades() {}

    /** Registers the tell at rest on the mod bus. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { Tells.source(UpgradeGrades::tellAt); }
    }

    /** The tell over an unlit, over-grade upgrade: the core that would light it; null for any other block. A map lookup when it isn't one. */
    static Tell tellAt(ServerLevel level, BlockPos pos) {
        int act = needs(level, pos);
        if (act <= 0) return null;
        return UpgradeTable.INSTANCE.coreFor(act)
                .<Tell>map(core -> Tell.Reading.of(null, Step.Load.of("machine_core", s -> false, new ItemStack(core))))
                .orElse(null);
    }

    /** Moves a machine's over-grade upgrades from {@code before} to {@code now}. */
    static void mark(ServerLevel level, UpgradeSearch.Result before, UpgradeSearch.Result now) {
        if (before.overGrade().isEmpty() && now.overGrade().isEmpty()) return;
        Map<BlockPos, Integer> over = OVER.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        for (UpgradeSearch.Found f : before.overGrade()) over.remove(pos(f));
        for (UpgradeSearch.Found f : now.overGrade()) over.put(pos(f), f.upgrade().act());
    }

    private static BlockPos pos(UpgradeSearch.Found f) { return new BlockPos(f.pos().x(), f.pos().y(), f.pos().z()); }

    /** The act an unlit upgrade at {@code pos} needs, or 0 when it isn't one a machine passed over. */
    public static int needs(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Integer> over = OVER.get(level.dimension());
        Integer act = over == null ? null : over.get(pos);
        return act == null ? 0 : act;
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getItemStack().isEmpty()) return;
        if (!(e.getEntity() instanceof ServerPlayer sp) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        int act = needs(level, pos);
        if (act <= 0) return;
        if (UpgradeTable.INSTANCE.upgrade(level.getBlockState(pos)).isEmpty()) {   // the upgrade went; the next search forgets it
            Map<BlockPos, Integer> over = OVER.get(level.dimension());
            if (over != null) over.remove(pos);
            return;
        }
        UpgradeTable.INSTANCE.coreFor(act).ifPresentOrElse(
                core -> Cue.want(sp, pos, new ItemStack(core)),
                () -> Cue.no(sp, pos, Why.UNSKILLED));
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel level) OVER.remove(level.dimension());
    }
}
