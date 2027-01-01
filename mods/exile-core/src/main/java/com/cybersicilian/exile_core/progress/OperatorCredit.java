package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.pottery.KilnHatchBlockEntity;
import com.cybersicilian.exile_core.smelting.BlastFurnaceBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Server-only. A use arms the next completed cycle on that exact machine. No owner or ambient credit. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class OperatorCredit {
    private OperatorCredit() {}

    private static final Map<BlockEntity, Map<ServerPlayer, Long>> OPERATORS = new WeakHashMap<>();
    private static final long WINDOW = 20 * 60 * 20;

    private static boolean eligible(ServerPlayer p) {
        return !p.isRemoved() && p.isAlive() && !p.isSpectator() && !(p instanceof FakePlayer);
    }

    public static void award(ServerPlayer p, String id) {
        if (eligible(p)) ExileHints.fire(p, "exile_core:operated", id);
    }

    /** Native installations can take a paid production order. Our own machines need their own cycle. */
    public static void route(ServerPlayer p, ResourceLocation station) {
        String ns = station.getNamespace();
        if (!ns.equals("exile_core") && !ns.equals("exile_frontier") && !ns.equals("hbm") && eligible(p))
            ExileHints.fire(p, "exile_core:route_station", station.toString());
    }

    private static String family(FormedMachine m) {
        var id = m.definition();
        String group = m.spec().group();
        return group.isEmpty() ? id.toString() : id.getNamespace() + ":" + group;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)
                || !eligible(p)) return;
        var level = p.serverLevel();
        var pos = event.getPos();
        if (!level.mayInteract(p, pos)) return;
        var master = FormedParts.loadedMaster(level, pos);
        if (master.isPresent()) {
            attend(master.get(), p);
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || be.isRemoved()) return;
        // A kept firebox has its own block entity. Claim only the pattern that contains that cell.
        if (be instanceof KilnHatchBlockEntity || be instanceof BlastFurnaceBlockEntity) {
            KeptUse.owner(be).ifPresent(machine -> attend(machine, p));
            return;
        }
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
        switch (block.getNamespace()) {
            case "oritech", "celestech", "create", "draconicevolution" -> attend(be, p);
            case "exile_core" -> {
                if (block.getPath().equals("factory_port")) attend(be, p);
            }
        }
    }

    public static void attend(BlockEntity be, ServerPlayer p) {
        if (!eligible(p) || p.level() != be.getLevel() || !p.serverLevel().getServer().isSameThread()) return;
        long now = p.level().getGameTime();
        var users = OPERATORS.computeIfAbsent(be, ignored -> new WeakHashMap<>());
        users.values().removeIf(until -> until < now);
        users.put(p, now + WINDOW);
    }

    public static boolean attended(BlockEntity be) {
        return be.getLevel() instanceof ServerLevel level && level.getServer().isSameThread()
                && OPERATORS.containsKey(be);
    }

    public static void completed(BlockEntity be) {
        if (attended(be)) finish(be, BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString());
    }

    public static void produced(FormedMachine m) {
        if (m instanceof BlockEntity be && attended(be)) finish(be, family(m));
    }

    /** Drain once. A fresh interaction is needed after a missed result or a change of controller. */
    public static void finish(BlockEntity be, String... subjects) {
        if (!(be.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var users = OPERATORS.remove(be);
        if (users == null || be.isRemoved() || !level.hasChunkAt(be.getBlockPos())
                || level.getBlockEntity(be.getBlockPos()) != be) return;
        for (var entry : users.entrySet()) {
            if (entry.getValue() < level.getGameTime()) continue;
            var p = entry.getKey();
            if (p == null || p.level() != level || !be.getBlockPos().closerToCenterThan(p.position(), 16)) continue;
            for (String subject : subjects) award(p, subject);
        }
    }
}
