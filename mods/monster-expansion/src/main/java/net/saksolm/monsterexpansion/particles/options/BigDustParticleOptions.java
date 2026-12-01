package net.saksolm.monsterexpansion.particles.options;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleOptions.Deserializer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.saksolm.monsterexpansion.particles.ModParticles;

public class BigDustParticleOptions implements ParticleOptions {
   public static final Codec<BigDustParticleOptions> CODEC = BlockState.CODEC.xmap(BigDustParticleOptions::new, BigDustParticleOptions::getBlockState);
   public static final Deserializer<BigDustParticleOptions> DESERIALIZER = new Deserializer<BigDustParticleOptions>() {
      public BigDustParticleOptions fromCommand(ParticleType<BigDustParticleOptions> pParticleType, StringReader pStringReader) throws CommandSyntaxException {
         pStringReader.expect(' ');
         return new BigDustParticleOptions(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), pStringReader, false).blockState());
      }

      public BigDustParticleOptions fromNetwork(ParticleType<BigDustParticleOptions> pParticleType, FriendlyByteBuf pBuffer) {
         return new BigDustParticleOptions(Block.stateById(pBuffer.readVarInt()));
      }
   };
   private final BlockState blockState;

   public BigDustParticleOptions(BlockState blockState) {
      this.blockState = blockState;
   }

   public void writeToNetwork(FriendlyByteBuf pBuffer) {
      pBuffer.writeVarInt(Block.getId(this.blockState));
   }

   public String writeToString() {
      return BuiltInRegistries.PARTICLE_TYPE.getKey(this.getType()) + " " + BlockStateParser.serialize(this.blockState);
   }

   public ParticleType<?> getType() {
      return (ParticleType<?>)ModParticles.BIG_DUST.get();
   }

   public BlockState getBlockState() {
      return this.blockState;
   }
}
