package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.explosive.Blasts;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Regional effects use the engine's paid, live operation, never the presence of a frame alone. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class WorldEngineEffects {
    private static final ResourceLocation GRAVITY = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "engine_gravity");
    private WorldEngineEffects() {}

    @SubscribeEvent
    public static void gravity(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity living) || !(living.level() instanceof ServerLevel level)) return;
        var attribute = living.getAttribute(Attributes.GRAVITY);
        if (attribute == null) return;
        var machine = InfinityField.find(level, living.blockPosition(), "gravity");
        if (machine == null) {
            if (attribute.hasModifier(GRAVITY)) attribute.removeModifier(GRAVITY);
            return;
        }
        double change = machine.data().getBoolean("heavy") ? 0.5 : -0.5;
        var old = attribute.getModifier(GRAVITY);
        if (old != null && old.amount() == change) return;
        attribute.removeModifier(GRAVITY);
        attribute.addTransientModifier(new AttributeModifier(GRAVITY, change, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    static void earth(FormedMachine machine, ServerLevel level, ServerPlayer owner) {
        long now = level.getGameTime();
        if (now % 20 != 0 || owner == null || owner.serverLevel() != level || owner.isSpectator()) return;
        if (WorldEngine.fitted(machine, "minerals")) renew(machine, level, owner);
        if (WorldEngine.fitted(machine, "ecology")) green(machine, level, owner);
    }

    /** A marked deposit is a single ore bed behind the mineral wing. Neither the support nor any other
     * block can be replaced. The ore is recorded once, while present, and returned only to a vacant bed. */
    static boolean registerDeposit(FormedMachine machine, ServerPlayer player) {
        BlockPos pos = deposit(machine);
        var level = player.serverLevel();
        if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos)) return false;
        var state = level.getBlockState(pos);
        if (!state.is(Tags.Blocks.ORES) || state.hasBlockEntity() || state.getBlock().defaultBlockState() != state) return false;
        machine.data().putString("deposit", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        return true;
    }

    private static BlockPos deposit(FormedMachine machine) {
        var socket = machine.layout().cellsOf("minerals").getFirst();
        return machine.worldPos(socket).offset(Integer.signum(socket.dx()) * 5, 0, Integer.signum(socket.dz()) * 5);
    }

    private static void renew(FormedMachine machine, ServerLevel level, ServerPlayer owner) {
        if (level.getGameTime() % 1200 != 0) return;
        var id = ResourceLocation.tryParse(machine.data().getString("deposit"));
        if (id == null) return;
        var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        BlockPos pos = deposit(machine);
        if (!state.is(Tags.Blocks.ORES) || state.hasBlockEntity() || !level.hasChunkAt(pos)
                || !level.getBlockState(pos).isAir() || !level.mayInteract(owner, pos)
                || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                || !level.isUnobstructed(state, pos, net.minecraft.world.phys.shapes.CollisionContext.empty())) return;
        Blasts.place(level, owner, pos, state);
    }

    /** Reclaim bare dirt in successive rings. One column per pulse keeps the work bounded and persistent. */
    private static void green(FormedMachine machine, ServerLevel level, ServerPlayer owner) {
        int cursor = Math.floorMod(machine.data().getInt("ecologyCursor"), 65 * 65);
        machine.data().putInt("ecologyCursor", cursor + 1);
        BlockPos column = machine.controllerPos().offset(cursor % 65 - 32, 0, cursor / 65 - 32);
        if (!level.hasChunkAt(column)) return;
        BlockPos ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                column).below();
        if (!level.getBlockState(ground).is(Blocks.DIRT) || !level.getBlockState(ground.above()).isAir()
                || !level.mayInteract(owner, ground)) return;
        Blasts.place(level, owner, ground, Blocks.GRASS_BLOCK.defaultBlockState());
    }
}
