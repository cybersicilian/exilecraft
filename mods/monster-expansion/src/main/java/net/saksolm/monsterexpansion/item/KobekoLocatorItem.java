package net.saksolm.monsterexpansion.item;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.data.PetOwnershipSavedData;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.util.ServerDelayedTasks;

public class KobekoLocatorItem extends Item {
   private static final Map<UUID, Integer> searchGeneration = new HashMap<>();

   public KobekoLocatorItem(Properties pProperties) {
      super(pProperties);
   }

   public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pHand) {
      ItemStack itemstack = pPlayer.getItemInHand(pHand);
      if (!pLevel.isClientSide) {
         ServerPlayer serverPlayer = (ServerPlayer)pPlayer;
         CompoundTag playerData = serverPlayer.getPersistentData();
         UUID kobekoUUID = PetOwnershipSavedData.get(pLevel.getServer()).getOwnedKobeko(serverPlayer.getUUID());
         if (kobekoUUID == null) {
            serverPlayer.sendSystemMessage(Component.literal("You don't have a tamed Kobeko.").withStyle(ChatFormatting.RED));
            return InteractionResultHolder.fail(itemstack);
         } else if (serverPlayer.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(itemstack);
         } else if (playerData.contains("KobekoLastDim") && playerData.contains("KobekoLastPos")) {
            String dimString = playerData.getString("KobekoLastDim");
            long posLong = playerData.getLong("KobekoLastPos");
            ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dimString));
            ServerLevel targetLevel = pLevel.getServer().getLevel(dimKey);
            if (targetLevel == null) {
               serverPlayer.sendSystemMessage(Component.literal("Error: Could not find your Kobeko's dimension.").withStyle(ChatFormatting.RED));
               return InteractionResultHolder.fail(itemstack);
            } else {
               BlockPos kobekoPos = BlockPos.of(posLong);
               if (targetLevel.getEntity(kobekoUUID) instanceof KobekoEntity kobeko) {
                  this.teleportKobeko(serverPlayer, kobeko, kobekoUUID);
                  return InteractionResultHolder.success(itemstack);
               } else {
                  ChunkPos chunkPos = new ChunkPos(kobekoPos);
                  targetLevel.getChunkSource().addRegionTicket(TicketType.PORTAL, chunkPos, 2, kobekoPos);
                  targetLevel.getChunk(chunkPos.x, chunkPos.z, ChunkStatus.FULL, true);
                  serverPlayer.getCooldowns().addCooldown(this, 1200);
                  int generation = searchGeneration.merge(kobekoUUID, 1, Integer::sum);
                  MonsterExpansion.LOGGER.debug("Kobeko locator: starting search #{} for {} in {} near {}", generation, kobekoUUID, dimString, kobekoPos);
                  this.scheduleRetry(serverPlayer, kobekoUUID, dimKey, kobekoPos, generation, 0);
                  return InteractionResultHolder.success(itemstack);
               }
            }
         } else {
            serverPlayer.sendSystemMessage(Component.literal("Your Kobeko's location is unknown.").withStyle(ChatFormatting.RED));
            return InteractionResultHolder.fail(itemstack);
         }
      } else {
         return InteractionResultHolder.sidedSuccess(itemstack, pLevel.isClientSide());
      }
   }

   private void scheduleRetry(ServerPlayer player, UUID kobekoUUID, ResourceKey<Level> dimKey, BlockPos lastPos, int generation, int attempt) {
      int delay = attempt < 10 ? 3 : (attempt < 100 ? 10 : 200);
      ServerDelayedTasks.schedule(player.server.getTickCount(), delay, () -> this.attemptFind(player, kobekoUUID, dimKey, lastPos, generation, attempt + 1));
   }

   private void attemptFind(ServerPlayer player, UUID kobekoUUID, ResourceKey<Level> dimKey, BlockPos lastPos, int generation, int attempt) {
      try {
         if (!Integer.valueOf(generation).equals(searchGeneration.get(kobekoUUID))) {
            return;
         }

         if (player.hasDisconnected()) {
            return;
         }

         if (!kobekoUUID.equals(PetOwnershipSavedData.get(player.server).getOwnedKobeko(player.getUUID()))) {
            return;
         }

         ServerLevel targetLevel = player.server.getLevel(dimKey);
         if (targetLevel == null) {
            return;
         }

         Entity entity = targetLevel.getEntity(kobekoUUID);
         if (entity == null) {
            ChunkPos cp = new ChunkPos(lastPos);
            if (targetLevel.hasChunk(cp.x, cp.z)) {
               AABB searchBox = new AABB(lastPos).inflate(64.0);
               List<KobekoEntity> nearby = targetLevel.getEntitiesOfClass(KobekoEntity.class, searchBox, k -> k.getUUID().equals(kobekoUUID));
               if (!nearby.isEmpty()) {
                  entity = (Entity)nearby.get(0);
               }
            }
         }

         if (entity instanceof KobekoEntity kobeko) {
            MonsterExpansion.LOGGER.debug("Kobeko locator: found {} for {} after {} attempts", kobekoUUID, player.getScoreboardName(), attempt);
            this.teleportKobeko(player, kobeko, kobekoUUID);
         } else {
            if (attempt % 20 == 0) {
               MonsterExpansion.LOGGER
                  .debug("Kobeko locator: still searching for {} near {} in {} ({} attempts so far)", kobekoUUID, lastPos, dimKey.location(), attempt);
            }

            ChunkPos centerChunk = new ChunkPos(lastPos);
            targetLevel.getChunkSource().addRegionTicket(TicketType.PORTAL, centerChunk, 2, lastPos);
            this.scheduleRetry(player, kobekoUUID, dimKey, lastPos, generation, attempt);
         }
      } catch (Exception var12) {
         MonsterExpansion.LOGGER.error("Kobeko locator: search for {} hit an unexpected error on attempt {}", kobekoUUID, attempt, var12);
         this.scheduleRetry(player, kobekoUUID, dimKey, lastPos, generation, attempt);
      }
   }

   private void teleportKobeko(ServerPlayer player, KobekoEntity kobeko, UUID kobekoUUID) {
      if (!kobeko.isAlive()) {
         PetOwnershipSavedData.get(player.server).clearOwnedKobeko(player.getUUID(), kobekoUUID);
         CompoundTag playerData = player.getPersistentData();
         playerData.remove("KobekoLastDim");
         playerData.remove("KobekoLastPos");
         player.sendSystemMessage(Component.literal("Your Kobeko has died.").withStyle(ChatFormatting.RED));
      } else {
         ServerLevel playerLevel = player.serverLevel();
         BlockPos safePos = this.findSafeTeleportSpot(playerLevel, player.blockPosition(), playerLevel.random);
         if (safePos == null) {
            int generation = searchGeneration.merge(kobekoUUID, 1, Integer::sum);
            this.scheduleRetry(player, kobekoUUID, playerLevel.dimension(), player.blockPosition(), generation, 0);
         } else {
            kobeko.teleportTo(
               playerLevel,
               (double)safePos.getX() + 0.5,
               (double)safePos.getY(),
               (double)safePos.getZ() + 0.5,
               Set.of(),
               player.getYRot(),
               player.getXRot()
            );
            kobeko.getNavigation().stop();
            playerLevel.playSound(null, kobeko.getX(), kobeko.getY(), kobeko.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            playerLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.gameEvent(GameEvent.TELEPORT);
         }
      }
   }

   @Nullable
   private BlockPos findSafeTeleportSpot(Level level, BlockPos targetPos, RandomSource pRandom) {
      for (int i = 0; i < 10; i++) {
         int x = pRandom.nextInt(7) - 3;
         int y = pRandom.nextInt(3) - 1;
         int z = pRandom.nextInt(7) - 3;
         BlockPos potentialPos = targetPos.offset(x, y, z);
         BlockPos floorPos = potentialPos.below();
         if (level.getBlockState(floorPos).isSolid()
            && !level.getBlockState(potentialPos).isSolid()
            && !level.getBlockState(potentialPos.above(1)).isSolid()
            && !level.getBlockState(potentialPos.above(2)).isSolid()) {
            return potentialPos;
         }
      }

      return null;
   }

   public void appendHoverText(ItemStack pStack, Item.TooltipContext pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {
      pTooltipComponents.add(
         Component.translatable("tooltip.monsterexpansion.kobeko_locator.description").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(3881787)))
      );
      super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
   }
}
