package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.EngineeringLedger;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.carry.Carrying;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.data.ExileXp;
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
 * calls when a machine finishes a recipe: it pays the owner once per recipe under the firsts rule, in Engineering
 * unless {@code recipe_skills} gives the recipe a skill of its own ({@link #skillOf}). Every block the
 * table names pays, whatever its mod; no compat class has to opt a namespace in (#544). Machines running on
 * their own, and anything a fake player (deployer, annihilation plane) does, train nothing.
 */
public final class MachineBuilding {
    public static EngineeringLedger ledger(ServerPlayer player) { return player.getData(CompatAttachments.ENGINEERING); }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer || player.isCreative()) return;
        if (Carrying.moving(player)) return; // a carried machine moved, not built (#298)
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock());
        MachineXpTable.Machine machine = MachineXpTable.INSTANCE.get(id);
        if (machine == null) return;
        BlockPos pos = event.getPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null) {
            be.setData(CompatAttachments.MACHINE_OWNER, Characters.id(player));
            be.setChanged();
        }
        double xp = ledger(player).place(id.toString(), positionKey(level, pos), machine.build());
        if (xp > 0) ExileXp.award(player, Skill.ENGINEERING, xp);
    }

    /**
     * A machine at {@code pos} finished {@code recipeId}. Pays its owner the machine's {@code first_run} XP times the
     * firsts multiplier the first time they run that recipe; afterwards nothing. Call on the server thread. Returns the
     * XP given. Nothing is recorded while the owner is offline or asleep, so they still get it on a later run.
     */
    public static long firstRun(ServerLevel level, BlockPos pos, ResourceLocation recipeId) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || !be.hasData(CompatAttachments.MACHINE_OWNER)) return 0;
        MachineXpTable.Machine machine = MachineXpTable.INSTANCE.get(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()));
        if (machine == null || machine.firstRun() <= 0) return 0;
        UUID ownerId = be.getData(CompatAttachments.MACHINE_OWNER);
        ServerPlayer owner = Characters.awake(level.getServer(), ownerId);   // a sleeper earns nothing for its machine
        if (owner == null) return 0;
        double xp = ledger(owner).firstRun(recipeId.toString(), machine.firstRun());
        return xp > 0 ? ExileXp.award(owner, skillOf(recipeId), xp) : 0;
    }

    /**
     * The skill a machine's first run of {@code recipeId} trains: the one {@code recipe_skills} names for it (Create
     * milling wool is spinning, Tailoring; #99), else Engineering. Only the skill is read there, not its level or XP.
     */
    static Skill skillOf(ResourceLocation recipeId) {
        RecipeSkills.Rule rule = RecipeSkills.INSTANCE.rule(recipeId);
        return rule == null ? Skill.ENGINEERING : rule.skill();
    }

    /** One number for a block's place in a dimension; collisions only cost a rare missed payment. */
    static long positionKey(ServerLevel level, BlockPos pos) {
        return pos.asLong() * 31 + level.dimension().location().hashCode();
    }
}
