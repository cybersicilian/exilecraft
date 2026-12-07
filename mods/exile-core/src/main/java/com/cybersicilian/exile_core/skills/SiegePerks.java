package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.defense.TurretBlock;
import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Siegecraft's Fortifier perks on turrets ({@code defense/}, #2421). A turret remembers who set it down
 * ({@link #OWNER}, in the block entity's persistent data) so a perk of its owner's can work while they are away: the
 * last answer read while they were on is kept beside it.
 * <ul>
 *   <li><b>Priority</b>: sneak and use an empty hand on a turret you may work to step what it shoots first (raiders,
 *       nearest, fliers, strongest: the Command Post card's peg), with a click that rises a step each priority.</li>
 *   <li><b>Ammo Chain</b>: turrets that touch, set down by someone with the perk, draw from each other's crates
 *       ({@link #chained}, which {@code TurretBlockEntity} reads for its stores), up to {@link #CHAIN} turrets.</li>
 * </ul>
 */
public final class SiegePerks {
    public static final String PRIORITY = "siegecraft.priority", AMMO_CHAIN = "siegecraft.ammo_chain";
    static final String OWNER = "exile_turret_owner";
    /** The most turrets one chain reaches. */
    static final int CHAIN = 16;

    private SiegePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SiegePerks::onPlace);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, SiegePerks::onUse);
    }

    /** A turret set down by a player remembers them. */
    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getPlacedBlock().getBlock() instanceof TurretBlock)) return;
        BlockEntity be = e.getLevel().getBlockEntity(e.getPos());
        if (be == null) return;
        be.getPersistentData().putUUID(OWNER, p.getUUID());
        be.setChanged();
    }

    /**
     * Whether the player who set down the block entity's turret holds {@code perk}: read from them while they are on,
     * and remembered on the block for while they are away.
     */
    static boolean ownerHas(ServerLevel level, BlockEntity be, String perk) {
        CompoundTag d = be.getPersistentData();
        if (!d.hasUUID(OWNER)) return false;
        UUID owner = d.getUUID(OWNER);
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p == null) return d.getBoolean(perk);
        boolean has = ExileSkills.has(p, perk);
        if (d.getBoolean(perk) != has) {
            d.putBoolean(perk, has);
            be.setChanged();
        }
        return has;
    }

    /**
     * Ammo Chain: the other turrets whose crates the turret at {@code pos} may draw from, when its owner holds the perk:
     * every turret joined to it face to face, up to {@link #CHAIN}. Empty otherwise.
     */
    public static List<BlockPos> chained(ServerLevel level, BlockPos pos) {
        BlockEntity first = level.getBlockEntity(pos);
        if (!(first instanceof TurretBlockEntity) || !ownerHas(level, first, AMMO_CHAIN)) return List.of();
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        seen.add(pos);
        next.add(pos);
        while (!next.isEmpty() && out.size() < CHAIN) {
            BlockPos at = next.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (!seen.add(n) || !(level.getBlockEntity(n) instanceof TurretBlockEntity)) continue;
                out.add(n);
                next.add(n);
            }
        }
        return out;
    }

    /** Priority: a sneaking, empty-handed use steps the turret's first target. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !p.getMainHandItem().isEmpty() || !(p.level().getBlockEntity(e.getPos()) instanceof TurretBlockEntity turret)
                || !NicheActs.real(p) || !ExileSkills.has(p, PRIORITY)) return;
        TurretBlockEntity.Settings s = turret.settings();
        turret.configure(new TurretBlockEntity.Settings(s.priority().next(), s.stoodDown(), s.fed()));
        p.level().playSound(null, e.getPos(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, 0.8F + 0.15F * s.priority().next().ordinal());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
