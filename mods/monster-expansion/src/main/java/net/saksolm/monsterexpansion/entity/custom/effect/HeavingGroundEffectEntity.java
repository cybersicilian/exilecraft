package net.saksolm.monsterexpansion.entity.custom.effect;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;
import net.saksolm.monsterexpansion.entity.ModEntities;

public class HeavingGroundEffectEntity extends Entity implements IEntityAdditionalSpawnData {
   public int animation_duration;
   public float maxRadius;
   public final List<BlockPos> blocksToHeave = new ArrayList<>();
   public final List<BlockState> blockStates = new ArrayList<>();

   public HeavingGroundEffectEntity(EntityType<?> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public HeavingGroundEffectEntity(Level pLevel, List<BlockPos> blocks, List<BlockState> states, int duration, float maxRadius) {
      this((EntityType<?>)ModEntities.HEAVING_GROUND_EFFECT.get(), pLevel);
      this.blocksToHeave.addAll(blocks);
      this.blockStates.addAll(states);
      this.animation_duration = duration;
      this.maxRadius = maxRadius;
   }

   public void tick() {
      super.tick();
      float rippleTravelTime = this.maxRadius * 3.0F;
      if (!this.level().isClientSide && (float)this.tickCount >= (float)this.animation_duration + rippleTravelTime) {
         this.discard();
      }
   }

   public void writeSpawnData(FriendlyByteBuf buffer) {
      buffer.writeInt(this.animation_duration);
      buffer.writeFloat(this.maxRadius);
      buffer.writeCollection(this.blocksToHeave, FriendlyByteBuf::writeBlockPos);
      buffer.writeVarInt(this.blockStates.size());

      for (BlockState state : this.blockStates) {
         buffer.writeVarInt(Block.getId(state));
      }
   }

   public void readSpawnData(FriendlyByteBuf buffer) {
      this.animation_duration = buffer.readInt();
      this.maxRadius = buffer.readFloat();
      this.blocksToHeave.addAll(buffer.readList(FriendlyByteBuf::readBlockPos));
      int size = buffer.readVarInt();

      for (int i = 0; i < size; i++) {
         this.blockStates.add(Block.stateById(buffer.readVarInt()));
      }
   }

   public boolean shouldRenderAtSqrDistance(double pDistance) {
      double maxRenderDistance = 64.0;
      return pDistance < maxRenderDistance * maxRenderDistance;
   }

   protected void defineSynchedData() {
   }

   protected void readAdditionalSaveData(CompoundTag pCompound) {
   }

   protected void addAdditionalSaveData(CompoundTag pCompound) {
   }

   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }
}
