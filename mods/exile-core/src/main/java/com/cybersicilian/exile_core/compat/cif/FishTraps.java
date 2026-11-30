package com.cybersicilian.exile_core.compat.cif;

import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import plus.dragons.createintegratedfarming.common.fishing.net.AbstractFishingNetContext;
import plus.dragons.createintegratedfarming.common.fishing.net.FishingNetCatchProviders;

/**
 * Create: Integrated Farming's fishing net and the Netter branch of Fishing (#1062).
 * <ul>
 *   <li>Cast Net ({@code fishing.cast_net}, Fishing 15): the net is placed only by an angler with the node (data,
 *       {@code exile/perk_uses/create_integrated_farming.json}). On a moving contraption it sweeps as CIF made it.</li>
 *   <li>Fish Traps ({@value #FISH_TRAPS}, Fishing 50): a net set by an angler with the node is their trap. On a
 *       contraption at rest it keeps fishing unattended, once per CIF's catch delay, in fishable water, and each fish
 *       comes out of the chunk's trap stock ({@link TrapWater}, {@code FishingRules.trapStock}): traps thin the local
 *       water, and an empty chunk's traps catch nothing until it refills.</li>
 * </ul>
 * A net's setter is remembered per chunk when it is placed and moves into the contraption's own data at its first tick
 * there ({@value #OWNER}), so a trap stays one after the contraption is saved or moved. The tick is
 * {@code mixin/compat/cif/FishingNetTrapMixin}. Catches post {@code ItemFishedEvent} as CIF's do, so a trap, like the
 * moving net, is a machine and trains no one.
 */
public final class FishTraps {
    public static final String MODID = "create_integrated_farming";
    public static final String FISH_TRAPS = "fishing.fish_traps";
    public static final ResourceLocation NET = ResourceLocation.fromNamespaceAndPath(MODID, "fishing_net");
    /** In a net's contraption data: its trap setter's UUID, or empty when it is no trap. */
    static final String OWNER = "ExileTrapOwner";
    /** Slower than this (blocks per tick, squared) a contraption is at rest. */
    private static final double AT_REST = 1.0E-6;

    private FishTraps() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(FishTraps::onPlace);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(FishTrapsGameTest.class));
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getLevel() instanceof ServerLevel level
                && BuiltInRegistries.BLOCK.getKey(e.getPlacedBlock().getBlock()).equals(NET)) set(level, e.getPos(), p);
    }

    /** {@code p} set a net at {@code pos}: it is their trap when they have Fish Traps. Answers whether it is. */
    public static boolean set(ServerLevel level, BlockPos pos, ServerPlayer p) {
        if (!ExileSkills.has(p, FISH_TRAPS)) return false;
        LevelChunk c = level.getChunkAt(pos);
        c.setData(CompatAttachments.TRAP_WATER, c.getData(CompatAttachments.TRAP_WATER).withNet(pos.asLong(), p.getUUID()));
        c.setUnsaved(true);
        return true;
    }

    /** Who set the trap net at {@code pos}, forgetting it there: it has gone onto a contraption. */
    static Optional<UUID> takeSetter(ServerLevel level, BlockPos pos) {
        LevelChunk c = level.getChunkAt(pos);
        if (!c.hasData(CompatAttachments.TRAP_WATER)) return Optional.empty();
        TrapWater w = c.getData(CompatAttachments.TRAP_WATER);
        UUID setter = w.nets().get(pos.asLong());
        if (setter == null) return Optional.empty();
        c.setData(CompatAttachments.TRAP_WATER, w.withoutNet(pos.asLong()));
        c.setUnsaved(true);
        return Optional.of(setter);
    }

    /** After CIF's own tick of a net on a contraption: a trap at rest whose catch delay has run out fishes. */
    public static void tick(MovementBehaviour net, MovementContext mc) {
        if (!(mc.world instanceof ServerLevel level) || !(mc.temporaryData instanceof AbstractFishingNetContext<?> ctx)) return;
        if (ctx.timeUntilCatch > 0 || mc.motion.lengthSqr() > AT_REST || owner(mc, level).isEmpty()) return;
        List<ItemStack> haul = haul(level, BlockPos.containing(mc.position), ctx);
        if (!haul.isEmpty() && !NeoForge.EVENT_BUS.post(new ItemFishedEvent(haul, 0, ctx.getFishingHook())).isCanceled()) {
            haul.forEach(stack -> net.collectOrDropItem(mc, stack));
        }
        ctx.reset(level);
    }

    /** The trap setter of the net {@code mc} moves, read once from where it was set and kept in its data after. */
    static Optional<UUID> owner(MovementContext mc, ServerLevel level) {
        CompoundTag data = mc.data;
        if (!data.contains(OWNER)) {
            data.putString(OWNER, takeSetter(level, BlockPos.containing(mc.position)).map(UUID::toString).orElse(""));
        }
        String id = data.getString(OWNER);
        return id.isEmpty() ? Optional.empty() : Optional.of(UUID.fromString(id));
    }

    /**
     * One trap pull at {@code pos}: the net's catch there, taking one fish from the chunk's trap stock; nothing when the
     * water is not fishable or the stock is out.
     */
    public static List<ItemStack> haul(ServerLevel level, BlockPos pos, AbstractFishingNetContext<?> net) {
        if (!net.isPosValidForFishing(level, pos) || !takeFish(level, pos)) return List.of();
        return FishingNetCatchProviders.getCatch(net.buildFishingCatchContext(null, level, pos));
    }

    /** Takes one fish from the trap stock of {@code pos}'s chunk; false when there is none left. */
    static boolean takeFish(ServerLevel level, BlockPos pos) {
        LevelChunk c = level.getChunkAt(pos);
        TrapWater w = c.getData(CompatAttachments.TRAP_WATER);
        long now = level.getGameTime();
        int stock = w.stockAt(now);
        if (stock <= 0) return false;
        c.setData(CompatAttachments.TRAP_WATER, new TrapWater(w.nets(), stock - 1, now));
        c.setUnsaved(true);
        return true;
    }

    /** The fish left for traps in {@code pos}'s chunk. */
    public static int stock(ServerLevel level, BlockPos pos) {
        return level.getChunkAt(pos).getData(CompatAttachments.TRAP_WATER).stockAt(level.getGameTime());
    }
}
