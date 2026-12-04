package com.cybersicilian.exile_primal;

import com.cybersicilian.exile_primal.api.PrimalHooks;
import com.cybersicilian.primal.rules.Grid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What every worksite shares: where a hit lands on the grid, tool wear, handing out results, sounds. */
public final class Worksite {
    private Worksite() {
    }

    /** The grid column (x, z) under the point aimed at, nudged into the block from the face hit. */
    public static int[] column(BlockHitResult hit, BlockPos pos) {
        Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 p = hit.getLocation().subtract(n.scale(0.01));
        int x = Mth.clamp(Mth.floor((p.x - pos.getX()) * Grid.SIZE), 0, Grid.SIZE - 1);
        int z = Mth.clamp(Mth.floor((p.z - pos.getZ()) * Grid.SIZE), 0, Grid.SIZE - 1);
        return new int[]{x, z};
    }

    /**
     * One use of the tool in {@code hand}. A tool with durability takes a point of damage. A stackable tool (a
     * hammerstone) has none, so fresh stones stack: the first stroke splits one off the stack and gives it its own
     * durability ({@code uses} from its tool row), and the rest of the stack moves aside. At the end it shatters.
     */
    public static void wear(ServerPlayer player, InteractionHand hand, int uses) {
        if (player.getAbilities().instabuild) {
            return;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            return;
        }
        if (held.isDamageableItem() && !held.has(PrimalRegistry.WEAR.get())) {
            held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            return;
        }
        ItemStack worn = held;
        if (!held.has(PrimalRegistry.WEAR.get())) {
            worn = held.split(1);
            worn.set(DataComponents.MAX_STACK_SIZE, 1);
            worn.set(DataComponents.MAX_DAMAGE, uses);
            worn.set(DataComponents.DAMAGE, 0);
            worn.set(PrimalRegistry.WEAR.get(), 0);
            ItemStack rest = held;
            player.setItemInHand(hand, worn);
            if (!rest.isEmpty() && !player.getInventory().add(rest)) {
                player.drop(rest, false);
            }
        }
        int damage = worn.getDamageValue() + 1;
        if (damage < worn.getMaxDamage()) {
            worn.setDamageValue(damage);
            worn.set(PrimalRegistry.WEAR.get(), damage);
            return;
        }
        ServerLevel level = player.serverLevel();
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, worn.copyWithCount(1)),
                player.getX(), player.getEyeY() - 0.4, player.getZ(), 10, 0.15, 0.1, 0.15, 0.06);
        level.playSound(null, player.blockPosition(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.9F, 1.3F);
        worn.shrink(1);
    }

    /** Puts a finished piece in the player's inventory, or at their feet. */
    public static void give(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    public static SoundEvent sound(ResourceLocation id) {
        return BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(SoundEvents.STONE_HIT);
    }

    public static void play(ServerLevel level, BlockPos pos, ResourceLocation sound, float volume, float pitch) {
        level.playSound(null, pos, sound(sound), SoundSource.BLOCKS, volume, pitch);
    }

    /** Tells the pack a piece was finished. */
    public static void finished(ServerPlayer player, ResourceLocation process, ResourceLocation pattern, ItemStack result,
                                double effort, String skill) {
        PrimalHooks.work().finished(new PrimalHooks.Work(player, process, pattern, result.copy(), effort, skill));
    }
}
