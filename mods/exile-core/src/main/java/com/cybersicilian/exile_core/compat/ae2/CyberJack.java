package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.parts.SelectedPart;
import com.cybersicilian.exile_core.compat.curios.CuriosKit;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cyber.CyberData;
import com.cybersicilian.exile_core.cyber.Cyberspace;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Jacking in (#2375): a player who wears the neural jack and sneaks a hand onto any ME terminal is set down on their
 * floor in Cyberspace, where their store's goods stand as tiny blocks ({@link CyberFloor}) and the network they
 * came in by is drawn around them as light. Taking the jack off puts them back where they stood.
 *
 * <p>The floor is where the Virtual Machine first brought them: the first second a player spends in Cyberspace
 * sets their anchor, once. Until then a terminal refuses them ("wrong place"): the machine sets the world up, the
 * jack only goes there. The travel itself passes Exile Core's dimension lock like any other, so Cyberspace stays
 * an Act 7 place.
 *
 * <p>The light, redrawn each second while its network's node lives: a ring of points for the network's devices
 * (one a device, at most 64), a lower ring for its channels in use (at most 32), a column over the anchor as high
 * as its stored power is full, and a spark running from the ring to the floor for each stack that moved through
 * the store since the last second.
 */
public final class CyberJack {
    private CyberJack() {}

    private static final int EVERY = 20;
    private static final double DEVICE_RING = 12, CHANNEL_RING = 10;

    /** The network each player came in by, held weakly: it lives only while its terminal's chunk does. */
    private static final Map<UUID, WeakReference<IGridNode>> CAME_BY = new HashMap<>();
    /** The store version each floor was last drawn at. */
    private static final Map<UUID, Integer> DRAWN = new HashMap<>();

    public static void init(IEventBus game) {
        game.addListener(CyberJack::onUse);
        game.addListener(CyberJack::onTick);
        game.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getFrom() != Cyberspace.DIMENSION || !(e.getEntity() instanceof ServerPlayer p)) return;
            // Out of Cyberspace by any road: there is nothing left to go back to, and the floor draws anew next time.
            CyberData.get(p.server).jackedOut(p.getUUID());
            CAME_BY.remove(p.getUUID());
            DRAWN.remove(p.getUUID());
        });
        game.addListener((ServerStoppedEvent e) -> {
            CAME_BY.clear();
            DRAWN.clear();
        });
    }

    /** Whether the player wears the jack: in a Curios slot (the head's), or as a helmet where Curios is absent. */
    static boolean jacked(ServerPlayer player) {
        if (player.getItemBySlot(EquipmentSlot.HEAD).is(Cyberspace.JACK.get())) return true;
        return ModList.get().isLoaded("curios")
                && !CuriosKit.firstWorn(player, s -> s.is(Cyberspace.JACK.get())).isEmpty();
    }

    /** The terminal a click landed on, if the block is a cable bus and the part under the click is a terminal. */
    private static Optional<IPart> terminal(Level level, PlayerInteractEvent.RightClickBlock event) {
        BlockEntity be = level.getBlockEntity(event.getPos());
        if (!(be instanceof IPartHost host)) return Optional.empty();
        SelectedPart hit = host.selectPartWorld(event.getHitVec().getLocation());
        if (hit == null || hit.part == null) return Optional.empty();
        ItemStack as = new ItemStack(hit.part.getPartItem().asItem());
        return as.is(Cyberspace.TERMINALS) ? Optional.of(hit.part) : Optional.empty();
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !jacked(player)) return;
        Optional<IPart> terminal = terminal(player.level(), event);
        if (terminal.isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        jackIn(player, event.getPos(), terminal.get().getGridNode());
    }

    private static void jackIn(ServerPlayer player, BlockPos terminal, IGridNode node) {
        CyberData data = CyberData.get(player.server);
        ServerLevel cyber = player.server.getLevel(Cyberspace.DIMENSION);
        Optional<BlockPos> anchor = data.anchor(player.getUUID());
        if (cyber == null || anchor.isEmpty() || player.level().dimension() == Cyberspace.DIMENSION) {
            // No Cyberspace in this world, no floor yet (the Virtual Machine sets it up), or already inside.
            Cue.no(player, terminal, Why.PLACE);
            return;
        }
        if (node == null || !node.isActive()) {
            // A terminal with no network behind it goes nowhere.
            Cue.no(player, terminal, Why.EMPTY);
            return;
        }
        data.jackedIn(player.getUUID(), new CyberData.Return(player.level().dimension().location(), player.getX(),
                player.getY(), player.getZ(), player.getYRot()));
        CAME_BY.put(player.getUUID(), new WeakReference<>(node));
        ServerLevel from = player.serverLevel();
        from.playSound(null, terminal, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7F, 1.8F);
        BlockPos at = anchor.get();
        player.teleportTo(cyber, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180F, 0F);
        if (player.level().dimension() != Cyberspace.DIMENSION) {
            // The lock (or anything else) turned the travel back: they never left.
            data.jackedOut(player.getUUID());
            CAME_BY.remove(player.getUUID());
        }
    }

    private static void jackOut(ServerPlayer player, CyberData data, CyberData.Return to) {
        ServerLevel back = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, to.dimension()));
        data.jackedOut(player.getUUID());
        CAME_BY.remove(player.getUUID());
        if (back == null) return;
        player.teleportTo(back, to.x(), to.y(), to.z(), to.yaw(), 0F);
        back.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7F, 1.6F);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || p.isSpectator()
                || p.level().dimension() != Cyberspace.DIMENSION) return;
        CyberData data = CyberData.get(p.server);
        UUID id = p.getUUID();
        // The first time anyone stands in Cyberspace, the Virtual Machine has just set their world up: the floor is here.
        if (data.anchorOnce(id, p.blockPosition())) return;
        Optional<CyberData.Return> came = data.returnPoint(id);
        if (came.isPresent() && !jacked(p)) {
            jackOut(p, data, came.get());
            return;
        }
        BlockPos anchor = data.anchor(id).orElse(p.blockPosition());
        ServerLevel level = p.serverLevel();
        int version = CyberStores.version(id);
        Integer drawn = DRAWN.get(id);
        if (drawn == null || drawn != version) {
            CyberFloor.draw(level, id, anchor, CyberStores.ledger(p.server, id));
            DRAWN.put(id, version);
        }
        light(level, p, anchor);
    }

    /** The network the player came in by, drawn around their floor as light. Nothing when its node is gone. */
    private static void light(ServerLevel level, ServerPlayer p, BlockPos anchor) {
        WeakReference<IGridNode> ref = CAME_BY.get(p.getUUID());
        IGridNode node = ref == null ? null : ref.get();
        int flow = CyberStores.takeFlow(p.getUUID());
        if (node == null || !node.isActive()) return;
        IGrid grid = node.getGrid();
        if (grid == null) return;
        double cx = anchor.getX() + 0.5, cy = anchor.getY() + 1.5, cz = anchor.getZ() + 0.5;
        int devices = Math.min(64, grid.size());
        for (int i = 0; i < devices; i++) {
            double a = Math.PI * 2 * i / devices;
            level.sendParticles(p, ParticleTypes.END_ROD, true, cx + Math.cos(a) * DEVICE_RING, cy + 2,
                    cz + Math.sin(a) * DEVICE_RING, 1, 0, 0, 0, 0);
        }
        int channels = Math.min(32, grid.getPathingService().getUsedChannels());
        for (int i = 0; i < channels; i++) {
            double a = Math.PI * 2 * i / Math.max(1, channels);
            level.sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true, cx + Math.cos(a) * CHANNEL_RING, cy,
                    cz + Math.sin(a) * CHANNEL_RING, 1, 0, 0, 0, 0);
        }
        double max = grid.getEnergyService().getMaxStoredPower();
        int power = max <= 0 ? 0 : (int) Math.round(8 * grid.getEnergyService().getStoredPower() / max);
        for (int i = 0; i < power; i++) {
            level.sendParticles(p, ParticleTypes.GLOW, true, cx, cy + i * 0.5, cz, 1, 0, 0, 0, 0);
        }
        // Item flow: a spark a stack, from the device ring to the middle of the floor, a few points along the way.
        for (int i = 0; i < flow; i++) {
            double a = Math.PI * 2 * i / flow;
            double fx = cx + Math.cos(a) * DEVICE_RING, fz = cz + Math.sin(a) * DEVICE_RING;
            double tz = anchor.getZ() - 3 - (CyberFloor.ROWS - 1) * CyberFloor.PITCH / 2.0;
            for (int s = 1; s <= 6; s++) {
                double t = s / 7.0;
                level.sendParticles(p, ParticleTypes.WAX_OFF, true, fx + (cx - fx) * t, cy + 2 - 2.5 * t,
                        fz + (tz - fz) * t, 1, 0, 0, 0, 0);
            }
        }
    }
}
