package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_commons.world.BossKills;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

/**
 * The End portal's lock (#1543; vanilla family, End portal gate): a Sealed Gate's frames refuse eyes of ender while the
 * gate is sealed. The lock is fought at the door (Ian, 2026-11-29): a creature in {@link #GUARDIANS} that dies inside a
 * gate unseals that gate, and only that one, as a Commons world flag ({@code unsealed/sealed_gate/<x>,<z>}, the gate's
 * start chunk). While the tag is empty (no guardian built yet) every frame waits for the Act 7 boss instead, Commons'
 * {@code killed/minecraft:wither}, the hook the ledger rows name. Eyes thrown to find a gate are untouched.
 *
 * <p>Frontier names the gate by its id, with no compile dependency on Exile Wilderness, which builds it.
 */
public final class SealedGateLock {
    /** The Sealed Gate landmark (Exile Wilderness, {@code SealedGateBuilder}). */
    static final ResourceLocation GATE = ResourceLocation.fromNamespaceAndPath("exile_wilderness", "sealed_gate");
    /** Who guards a gate; empty until the guardian is built. */
    public static final TagKey<EntityType<?>> GUARDIANS = TagKey.create(Registries.ENTITY_TYPE, ExileFrontier.id("sealed_gate_guardians"));
    /** The interim lock while no guardian is named: the Wither has fallen in this world. */
    static final String INTERIM = "killed/minecraft:wither";

    private SealedGateLock() {
    }

    /** An eye pressed into an empty frame of a sealed gate does nothing but the lock's "no". */
    @SubscribeEvent
    public static void onEye(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getItemStack().is(Items.ENDER_EYE)) return;
        BlockState state = level.getBlockState(event.getPos());
        if (!state.is(Blocks.END_PORTAL_FRAME) || state.getValue(EndPortalFrameBlock.HAS_EYE)) return;
        if (!sealed(level, event.getPos())) return;
        event.setUseItem(TriState.FALSE);
        if (event.getEntity() instanceof ServerPlayer player) Cue.no(player, event.getPos(), Why.OWNED);
    }

    /** A guardian that falls inside a gate breaks that gate's seal. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !event.getEntity().getType().is(GUARDIANS)) return;
        String gate = gateId(level, event.getEntity().blockPosition());
        if (gate != null) SettlementData.get(level.getServer()).setFlag(unsealFlag(gate));
    }

    /** Whether the frame at this place still refuses eyes. */
    public static boolean sealed(ServerLevel level, BlockPos pos) {
        boolean guarded = BuiltInRegistries.ENTITY_TYPE.getTag(GUARDIANS).map(set -> set.size() > 0).orElse(false);
        return sealed(guarded ? gateId(level, pos) : null, flag -> BossKills.flag(level, flag));
    }

    /**
     * The lock's rule, apart from the world: a frame inside a guarded gate waits for that gate's own unseal flag, any
     * other frame (no guardian named, or outside every gate) for the interim kill.
     */
    static boolean sealed(@Nullable String gate, Predicate<String> flags) {
        return gate != null ? !flags.test(unsealFlag(gate)) : !flags.test(INTERIM);
    }

    /** The Commons flag a gate's fallen guardian sets. */
    static String unsealFlag(String gate) {
        return "unsealed/" + gate;
    }

    /** The gate holding this place, as {@code sealed_gate/<x>,<z>} of its start chunk, or null outside every gate. */
    static @Nullable String gateId(ServerLevel level, BlockPos pos) {
        Structure gate = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(GATE);
        if (gate == null) return null;
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, gate);
        return start.isValid() ? "sealed_gate/" + start.getChunkPos().x + "," + start.getChunkPos().z : null;
    }
}
