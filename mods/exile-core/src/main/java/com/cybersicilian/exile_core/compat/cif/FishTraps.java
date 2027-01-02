package com.cybersicilian.exile_core.compat.cif;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.Fishing;
import com.cybersicilian.exile.rules.FishingRules;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import plus.dragons.createintegratedfarming.common.fishing.net.AbstractFishingNetContext;
import plus.dragons.createintegratedfarming.common.fishing.net.FishingNetCatchContext;
import plus.dragons.createintegratedfarming.common.fishing.net.FishingNetMedium;
import plus.dragons.createintegratedfarming.common.fishing.net.FishingNetCatchProviders;

/**
 * Create: Integrated Farming's fishing net and the Netter branch of Fishing (#1062).
 * <ul>
 *   <li>Cast Net shows the local stock at placement. Each catch takes one portion.</li>
 *   <li>Crouch when placing to set a trap. Fish Traps also sets it standing. On a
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
    /** In a net's contraption data: its trap setter's character id, or empty when it is no trap. */
    static final String OWNER = "ExileTrapOwner";
    /** Slower than this (blocks per tick, squared) a contraption is at rest. */
    public static final double AT_REST = 1.0E-6;

    private static final TagKey<Item> NET_FISH = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("exile_core", "fishing/net_fish"));
    static final ResourceLocation SLICE = ResourceLocation.fromNamespaceAndPath("tide", "fish_slice");

    private FishTraps() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(FishTraps::onPlace);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(FishTrapsGameTest.class));
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getLevel() instanceof ServerLevel level
                && BuiltInRegistries.BLOCK.getKey(e.getPlacedBlock().getBlock()).equals(NET)) set(level, e.getPos(), p);
    }

    /** Everyone can place and sweep a net. Knot it for fishing at rest by crouching during placement. */
    public static boolean set(ServerLevel level, BlockPos pos, ServerPlayer p) {
        if (ExileSkills.has(p, "fishing.cast_net"))
            com.cybersicilian.exile_core.cue.Cue.glance(p, pos.getCenter(), com.cybersicilian.exile_core.cue.Cue.Gauge.PROGRESS,
                    stock(level, pos) / (double) FishingRules.TRAP_STOCK, p.getMainHandItem());
        if (!p.isShiftKeyDown() && !ExileSkills.has(p, FISH_TRAPS)) {
            takeSetter(level, pos); // A replacement net cannot inherit the last trapper's permission.
            return false;
        }
        LevelChunk c = level.getChunkAt(pos);
        c.setData(CompatAttachments.TRAP_WATER, c.getData(CompatAttachments.TRAP_WATER).withNet(pos.asLong(), Characters.id(p)));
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
        if (mc.position == null || mc.motion == null) return;
        if (!mc.data.contains(OWNER)) owner(mc, level);
        if (ctx.timeUntilCatch > 0 || mc.motion.lengthSqr() > AT_REST || mc.data.getString(OWNER).isEmpty()) return;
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
        if (!net.isPosValidForFishing(level, pos)) return List.of();
        return roll(net.buildFishingCatchContext(null, level, pos));
    }

    /** Both CIF's moving sweep and our stationary trap use the original local roll, with no retries. */
    public static List<ItemStack> roll(FishingNetCatchContext context) {
        if (context.medium() != FishingNetMedium.WATER || stock(context.level(), context.position()) == 0) {
            return List.of();
        }
        return provision(context.level(), context.position(), FishingNetCatchProviders.getCatch(context));
    }

    /** A net lands provisions, never the species, length, cargo or other components of the original catch. */
    static List<ItemStack> provision(ServerLevel level, BlockPos pos, List<ItemStack> catches) {
        for (ItemStack fish : catches) {
            if (fish.isEmpty() || !fish.is(NET_FISH) || Fishing.waterOf(fish.getItemHolder()) != FishingRules.Water.RIVER) continue;
            // A vanilla-only installation has no Tide slices. Keep only plain cod or salmon there.
            Item portion = BuiltInRegistries.ITEM.getOptional(SLICE).orElse(null);
            if (portion == null) {
                if (!fish.is(net.minecraft.world.item.Items.COD) && !fish.is(net.minecraft.world.item.Items.SALMON)) continue;
                portion = fish.getItem();
            }
            if (!takeFish(level, pos)) return List.of();
            return new java.util.ArrayList<>(List.of(new ItemStack(portion)));
        }
        return List.of();
    }

    /** Takes one fish from the trap stock of {@code pos}'s chunk ({@link TrapWater#take}). */
    static boolean takeFish(ServerLevel level, BlockPos pos) {
        return TrapWater.take(level, pos);
    }

    /** The fish left for traps in {@code pos}'s chunk. */
    public static int stock(ServerLevel level, BlockPos pos) {
        return TrapWater.stock(level, pos);
    }
}
