package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.EngineeringLedger;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.carry.Carrying;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Engineering from machines (Skills and perks tab: Engineering is trained by building machines and multiblocks and by a
 * machine's first run of each recipe). Placing a machine from {@link MachineXpTable} pays its builder through
 * {@link EngineeringLedger} and marks the block entity with its owner. {@link #firstRun} is the one door a machine mod
 * calls when a machine finishes a recipe: it pays the owner once per recipe under the firsts rule. Machines running on
 * their own, and anything a fake player (deployer, annihilation plane) does, train nothing.
 */
public final class MachineBuilding {
    private static final Set<String> WATCHED = new TreeSet<>();

    /** Turns on machine XP for one mod's blocks; each mod's compat class calls this when that mod is loaded. */
    static void watch(String namespace) { WATCHED.add(namespace); }

    static Set<String> watched() { return WATCHED; }

    public static EngineeringLedger ledger(ServerPlayer player) { return player.getData(CompatAttachments.ENGINEERING); }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer || player.isCreative()) return;
        if (Carrying.moving(player)) return; // a carried machine moved, not built (#298)
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock());
        if (!WATCHED.contains(id.getNamespace())) return;
        MachineXpTable.Machine machine = MachineXpTable.INSTANCE.get(id);
        if (machine == null) return;
        BlockPos pos = event.getPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null) {
            be.setData(CompatAttachments.MACHINE_OWNER, player.getUUID());
            be.setChanged();
        }
        double xp = ledger(player).place(id.toString(), positionKey(level, pos), machine.build());
        if (xp > 0) ExileXp.award(player, Skill.ENGINEERING, xp);
    }

    /**
     * A machine at {@code pos} finished {@code recipeId}. Pays its owner the machine's {@code first_run} XP times the
     * firsts multiplier the first time they run that recipe; afterwards nothing. Call on the server thread. Returns the
     * XP given. Nothing is recorded while the owner is offline, so they still get it on a later run.
     */
    public static long firstRun(ServerLevel level, BlockPos pos, ResourceLocation recipeId) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || !be.hasData(CompatAttachments.MACHINE_OWNER)) return 0;
        MachineXpTable.Machine machine = MachineXpTable.INSTANCE.get(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()));
        if (machine == null || machine.firstRun() <= 0) return 0;
        UUID ownerId = be.getData(CompatAttachments.MACHINE_OWNER);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner == null) return 0;
        double xp = ledger(owner).firstRun(recipeId.toString(), machine.firstRun());
        return xp > 0 ? ExileXp.award(owner, Skill.ENGINEERING, xp) : 0;
    }

    /** One number for a block's place in a dimension; collisions only cost a rare missed payment. */
    static long positionKey(ServerLevel level, BlockPos pos) {
        return pos.asLong() * 31 + level.dimension().location().hashCode();
    }
}
