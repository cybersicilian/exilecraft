package net.saksolm.monsterexpansion.particles.options;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.saksolm.monsterexpansion.particles.ModParticles;

public class DebrisParticleOptions implements ParticleOptions {
   public static final MapCodec<DebrisParticleOptions> CODEC = BlockState.CODEC.xmap(DebrisParticleOptions::new, DebrisParticleOptions::getBlockState).fieldOf("block_state");
   public static final StreamCodec<RegistryFriendlyByteBuf, DebrisParticleOptions> STREAM_CODEC = ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY)
      .map(DebrisParticleOptions::new, DebrisParticleOptions::getBlockState)
      .cast();
   private final BlockState blockState;

   public DebrisParticleOptions(BlockState blockState) {
      this.blockState = blockState;
   }

   @Override
   public ParticleType<?> getType() {
      return ModParticles.DEBRIS.get();
   }

   public BlockState getBlockState() {
      return this.blockState;
   }
}
