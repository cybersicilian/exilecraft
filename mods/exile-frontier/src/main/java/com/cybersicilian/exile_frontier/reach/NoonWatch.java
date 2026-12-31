package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Walk a beam with a shard or a Starlit Lens. One site per visitor, scoped to this visit. No tickets or off-screen scan. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class NoonWatch {
    private static final Map<ServerPlayer, NoonWatch> WATCHES = new WeakHashMap<>();
    static final int DISTANCE = NoonBeam.RANGE * (LaserPower.MAX_MIRROR_HOPS + 1) + 4;
    private static final String KEY = "exile_frontier.noon.";
    private final BlockPos at;
    private final Block block;
    private NoonBeam.Pulse last;
    private long observed;

    private NoonWatch(BlockPos pos, Block block) {
        this.at = pos.immutable();
        this.block = block;
    }

    private static final TagKey<Item> READERS = TagKey.create(Registries.ITEM, ExileFrontier.id("noon_readers"));

    static boolean reader(ItemStack item) {
        return item.is(READERS);
    }

    private static boolean using(PlayerInteractEvent event) {
        var player = event.getEntity();
        return event.getHand() == InteractionHand.MAIN_HAND && player.isAlive() && !player.isRemoved()
                && !player.isSpectator() && reader(player.getMainHandItem())
                && player.getOffhandItem().isEmpty() && Reach.of(event.getLevel()).orElse(null) == Reach.LONG_NOON;
    }

    @SubscribeEvent
    public static void choose(PlayerInteractEvent.RightClickBlock event) {
        if (!using(event)) return;
        var level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!LoadedBlockGrid.ready(level, pos) || !event.getEntity().canInteractWithBlock(pos, 1.0)) return;
        var state = level.getBlockState(pos);
        if (!LongNoonRule.isMirror(state)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isShiftKeyDown()) {
            read(player, "help");
            return;
        }
        boolean selected = toggle(player, pos, state.getBlock());
        if (selected) Cue.mark(player, pos);
        read(player, selected ? "follow" : "release");
    }

    static boolean toggle(ServerPlayer player, BlockPos pos, Block block) {
        var old = WATCHES.remove(player);
        if (old != null && old.at.equals(pos) && old.block == block) return false;
        WATCHES.put(player, new NoonWatch(pos, block));
        return true;
    }

    @SubscribeEvent
    public static void inspect(PlayerInteractEvent.RightClickItem event) {
        // Secondary air use already belongs to shard shot and crystal channeling.
        if (!using(event) || event.getEntity().isSecondaryUseActive()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var watch = WATCHES.get(player);
        if (watch == null) {
            read(player, "help");
            return;
        }
        var level = player.serverLevel();
        var pulse = watch.last;
        long age = level.getGameTime() - watch.observed;
        if (!watch.near(player) || !LoadedBlockGrid.ready(level, watch.at)) {
            read(player, "away");
        } else if (!watch.matches(level)) {
            WATCHES.remove(player);
            read(player, "removed");
        } else if (pulse == null || age < 0 || age >= LongNoonRule.TICK_INTERVAL) {
            read(player, "waiting");
        } else {
            var pos = pulse.at();
            if (LoadedBlockGrid.ready(level, pos)) Cue.mark(player, pos);
            var result = Component.translatable(KEY + pulse.stop().name().toLowerCase(Locale.ROOT), PhysicalUnits.stored(pulse.sent()));
            var origin = Component.translatable(KEY + "trace", watch.at.toShortString(), pos.toShortString());
            Cue.read(player, List.of(result, origin));
        }
    }

    private boolean near(ServerPlayer player) {
        return player.blockPosition().distSqr(at) <= (double) DISTANCE * DISTANCE;
    }

    private boolean matches(ServerLevel level) {
        var state = level.getBlockState(at);
        return state.is(block) && LongNoonRule.isMirror(state);
    }

    @javax.annotation.Nullable
    static NoonBeam.Pulse tick(ServerPlayer player, ServerLevel level, Map<BlockPos, NoonBeam.Pulse> visited) {
        var watch = WATCHES.get(player);
        if (watch == null) return null;
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || player.serverLevel() != level
                || !watch.near(player) || !LoadedBlockGrid.ready(level, watch.at)) {
            watch.last = null;
            return null;
        }
        if (!watch.matches(level)) {
            WATCHES.remove(player);
            read(player, "removed");
            return null;
        }
        watch.last = LongNoonRule.once(level, visited, watch.at);
        watch.observed = level.getGameTime();
        return watch.last;
    }

    private static void read(ServerPlayer player, String suffix) {
        Cue.read(player, List.of(Component.translatable(KEY + suffix)));
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WATCHES.remove(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WATCHES.remove(player);
    }
}
