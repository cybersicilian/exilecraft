package com.cybersicilian.exile_wilderness.world.heights;

import com.cybersicilian.exile.rules.world.Heights;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The game side of {@link Heights} (#1668): the scree run on Summit Scree and snowmelt on the three altitude bands.
 *
 * <p>Scree run: sprinting downhill over loose scree ({@code #exile_wilderness:scree}) in Summit Scree adds speed by how
 * far the ground falls ahead, and kicks up grit; sneaking stops it. The bonus is a transient speed modifier, so it is
 * gone the tick the run ends.
 *
 * <p>Snowmelt: in Krummholz, Alpine Tundra or Summit Scree, an empty bucket on a snow block in the sun takes the block
 * as a bucket of water, and a glass bottle draws a water bottle from it. In winter, at night or under cover it is frozen
 * hard and says so.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID)
public final class HeightsEvents {
    private static final ResourceLocation RUN = ExileWilderness.id("scree_run");
    private static final TagKey<Block> SCREE = TagKey.create(Registries.BLOCK, ExileWilderness.id("scree"));
    private static final ResourceKey<Biome> SUMMIT_SCREE = band("summit_scree");
    private static final ResourceKey<Biome> ALPINE_TUNDRA = band("alpine_tundra");
    private static final ResourceKey<Biome> KRUMMHOLZ = band("krummholz");

    private HeightsEvents() {
    }

    private static ResourceKey<Biome> band(String name) {
        return ResourceKey.create(Registries.BIOME, ExileWilderness.id(name));
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level)) return;
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        BlockPos feet = player.blockPosition();
        boolean onScree = player.onGround() && level.getBlockState(feet.below()).is(SCREE)
                && level.getBiome(feet).is(SUMMIT_SCREE);
        double bonus = onScree ? Heights.screeBonus(true, player.isSprinting(), player.isShiftKeyDown(), dropAhead(level, player)) : 0;
        AttributeModifier had = speed.getModifier(RUN);
        if (had != null && had.amount() == bonus) {
            if (bonus > 0 && player.tickCount % 3 == 0) grit(level, player, feet);
            return;
        }
        if (had != null) speed.removeModifier(RUN);
        if (bonus > 0) speed.addTransientModifier(new AttributeModifier(RUN, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** How many blocks the ground falls under the next step in the runner's heading (negative where it rises). */
    private static int dropAhead(Level level, Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-6) return 0;
        flat = flat.normalize();
        BlockPos feet = player.blockPosition();
        BlockPos ahead = BlockPos.containing(player.getX() + flat.x, feet.getY(), player.getZ() + flat.z);
        if (!level.getBlockState(ahead).getCollisionShape(level, ahead).isEmpty()) return -1;
        for (int k = 0; k <= Heights.MAX_DROP + 1; k++) {
            BlockPos under = ahead.below(k + 1);
            if (!level.getBlockState(under).getCollisionShape(level, under).isEmpty()) return k;
        }
        return Heights.MAX_DROP + 2;
    }

    private static void grit(ServerLevel level, Player player, BlockPos feet) {
        BlockState ground = level.getBlockState(feet.below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), player.getX(), player.getY() + 0.1,
                player.getZ(), 6, 0.3, 0.05, 0.3, 0.1);
        level.playSound(null, feet, ground.getSoundType(level, feet.below(), player).getStepSound(), SoundSource.PLAYERS,
                0.4f, 0.8f + level.random.nextFloat() * 0.3f);
    }

    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        ItemStack held = event.getItemStack();
        boolean bucket = held.is(Items.BUCKET);
        if (!bucket && !held.is(Items.GLASS_BOTTLE) || !level.getBlockState(pos).is(Blocks.SNOW_BLOCK)) return;
        var biome = level.getBiome(pos);
        if (!biome.is(SUMMIT_SCREE) && !biome.is(ALPINE_TUNDRA) && !biome.is(KRUMMHOLZ)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) return;
        Player player = event.getEntity();
        if (!Heights.meltsNow(LocalSeasons.at(level, pos).season(), level.isDay(), level.canSeeSky(pos.above()))) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.cybersicilian.exile_core.cue.Cue.no(sp, pos, com.cybersicilian.exile_core.cue.Why.TIME);   // frozen: melts by day in the warm season
            return;
        }
        ItemStack water = bucket ? new ItemStack(Items.WATER_BUCKET) : PotionContents.createItemStack(Items.POTION, Potions.WATER);
        player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(held, player, water));
        if (bucket) level.removeBlock(pos, false);
        level.playSound(null, pos, bucket ? SoundEvents.BUCKET_FILL : SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1, 1);
    }
}
