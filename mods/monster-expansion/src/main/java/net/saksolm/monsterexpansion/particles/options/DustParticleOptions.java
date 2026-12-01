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

public class DustParticleOptions implements ParticleOptions {
   public static final Codec<DustParticleOptions> CODEC = BlockState.CODEC.xmap(DustParticleOptions::new, DustParticleOptions::getBlockState);
   public static final Deserializer<DustParticleOptions> DESERIALIZER = new Deserializer<DustParticleOptions>() {
      public DustParticleOptions fromCommand(ParticleType<DustParticleOptions> pParticleType, StringReader pStringReader) throws CommandSyntaxException {
         pStringReader.expect(' ');
         return new DustParticleOptions(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), pStringReader, false).blockState());
      }

      public DustParticleOptions fromNetwork(ParticleType<DustParticleOptions> pParticleType, FriendlyByteBuf pBuffer) {
         return new DustParticleOptions(Block.stateById(pBuffer.readVarInt()));
      }
   };
   private final BlockState blockState;

   public DustParticleOptions(BlockState blockState) {
      this.blockState = blockState;
   }

   public void writeToNetwork(FriendlyByteBuf pBuffer) {
      pBuffer.writeVarInt(Block.getId(this.blockState));
   }

   public String writeToString() {
      return BuiltInRegistries.PARTICLE_TYPE.getKey(this.getType()) + " " + BlockStateParser.serialize(this.blockState);
   }

   public ParticleType<?> getType() {
      return (ParticleType<?>)ModParticles.DUST.get();
   }

   public BlockState getBlockState() {
      return this.blockState;
   }
}
