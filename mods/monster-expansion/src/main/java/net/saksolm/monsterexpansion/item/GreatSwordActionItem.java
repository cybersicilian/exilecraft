package net.saksolm.monsterexpansion.item;

import java.util.Optional;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.api.AnimationAPI;
import net.saksolm.monsterexpansion.capabilities.IWeaponActionState;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.SmashedGroundEffectEntity;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.BigDustParticleOptions;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class GreatSwordActionItem extends ActionWeaponItem {
   private static final String IDLE = "IDLE";
   private static final String CHARGING_1 = "CHARGING_1";
   private static final String SLASH_1 = "SLASH_1";
   private static final String SLASH_1_ENDLAG = "SLASH_1_ENDLAG";
   private static final String CHARGING_2 = "CHARGING_2";
   private static final String SLASH_2 = "SLASH_2";
   private static final String SLASH_2_ENDLAG = "SLASH_2_ENDLAG";
   private static final String CHARGING_3 = "CHARGING_3";
   private static final String CHARGING_3_FROM_SLASH_2 = "CHARGING_3_FROM_SLASH_2";
   private static final String SLASH_3 = "SLASH_3";
   private static final String TACKLE = "TACKLE";
   private static final String LEAPING_SLASH = "LEAPING_SLASH";
   private static final ResourceLocation ANIM_CHARGE_1 = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/greatsword_first_charge.json");
   private static final ResourceLocation ANIM_SLASH_1 = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/greatsword_first_slash.json");
   private static final ResourceLocation ANIM_CHARGE_2 = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/greatsword_second_charge.json");
   private static final ResourceLocation ANIM_SLASH_2 = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/greatsword_second_slash.json");
   private static final ResourceLocation ANIM_CHARGE_3 = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/greatsword_third_charge.json");
   private static final ResourceLocation ANIM_CHARGE_3_FROM_SLASH = ResourceLocation.fromNamespaceAndPath(
      "monsterexpansion", "animations/greatsword_third_charge_from_second_slash.json"
   );
   private static final ResourceLocation ANIM_SLASH_3 = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/greatsword_third_slash.json");
   private static final ResourceLocation ANIM_TACKLE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "animations/greatsword_tackle.json");
   private static final ResourceLocation ANIM_LEAPING_SLASH = ResourceLocation.fromNamespaceAndPath(
      "monsterexpansion", "animations/greatsword_leaping_slash.json"
   );
   private static final int CHARGE_1_TICKS = 60;
   private static final int SLASH_1_ACTIVE_TICKS = 20;
   private static final int SLASH_1_ENDLAG_TICKS = 20;
   private static final int CHARGE_2_TICKS = 60;
   private static final int SLASH_2_ACTIVE_TICKS = 22;
   private static final int SLASH_2_ENDLAG_TICKS = 20;
   private static final int CHARGE_3_TICKS = 60;
   private static final int SLASH_3_TICKS = 65;
   private static final int TACKLE_TICKS = 20;
   private static final int CHARGE_STAGE_1_THRESHOLD = 20;
   private static final int CHARGE_STAGE_2_THRESHOLD = 35;
   private static final int CHARGE_STAGE_3_THRESHOLD = 50;
   private static final int CHARGE_MAX_DURATION = 60;
   private static final float CHARGE_STAGE_1_MULTIPLIER = 1.0F;
   private static final float CHARGE_STAGE_2_MULTIPLIER = 1.3F;
   private static final float CHARGE_STAGE_3_MULTIPLIER = 1.7F;
   private static final float OVERCHARGE_MULTIPLIER = 1.5F;
   private static final double SLASH_1_MOVE_DISTANCE = 0.3;
   private static final double SLASH_2_MOVE_DISTANCE = 0.6;
   private static final double TACKLE_MOVE_DISTANCE = 0.4;
   private static final double CHARGE_3_FROM_SLASH_BACKWARD = -0.3;
   private static final int SLASH_1_MOVE_DURATION = 10;
   private static final int SLASH_2_MOVE_DURATION = 12;
   private static final int ENDLAG_RECOVERY_TICKS = 2;
   private static final Vec3 SLASH_1_HITBOX_SIZE = new Vec3(3.0, 5.0, 4.0);
   private static final Vec3 SLASH_2_HITBOX_SIZE = new Vec3(3.5, 5.5, 5.0);
   private static final Vec3 SLASH_3_HITBOX_SIZE = new Vec3(4.0, 6.0, 6.0);
   private static final Vec3 TACKLE_HITBOX_SIZE = new Vec3(2.0, 2.5, 3.0);
   private static final int SLASH_1_DAMAGE_START = 12;
   private static final int SLASH_1_DAMAGE_END = 18;
   private static final int SLASH_2_DAMAGE_START = 14;
   private static final int SLASH_2_DAMAGE_END = 20;
   private static final int SLASH_3_DAMAGE_START = 42;
   private static final int SLASH_3_DAMAGE_END = 48;
   private static final int TACKLE_DAMAGE_START = 2;
   private static final int TACKLE_DAMAGE_END = 8;
   private static final int LEAPING_SLASH_DAMAGE_START = 24;
   private static final int LEAPING_SLASH_DAMAGE_END = 35;
   private static final float TACKLE_DAMAGE_MULTIPLIER = 0.5F;
   private final float attackDamage;

   public GreatSwordActionItem(Tier tier, int attackDamageModifier, float attackSpeedModifier, Properties properties) {
      super(tier, properties);
      this.attackDamage = (float)attackDamageModifier + tier.getAttackDamageBonus();
   }

   private void movePlayerInLockedDirection(Player player, IWeaponActionState state, double distance) {
      float lockedYaw = state.getCustomData().getFloat("LockedYaw");
      if (!player.onGround()) {
         distance *= 0.2F;
      }

      double yawRad = Math.toRadians((double)lockedYaw);
      double motionX = -Math.sin(yawRad) * distance;
      double motionZ = Math.cos(yawRad) * distance;
      player.setDeltaMovement(player.getDeltaMovement().add(motionX, 0.0, motionZ));
      player.hurtMarked = true;
   }

   private void storeLockednYaw(Player player, IWeaponActionState state) {
      double yawRad = Math.atan2(player.getLookAngle().z, player.getLookAngle().x);
      float lockedYaw = (float)(Math.toDegrees(yawRad) - 90.0);
      state.getCustomData().putFloat("LockedYaw", lockedYaw);
      state.syncCustomDataToClient();
   }

   private float getLockedYaw(IWeaponActionState state) {
      return state.getCustomData().getFloat("LockedYaw");
   }

   private boolean isRightClickHeld(IWeaponActionState state) {
      return state.getCustomData().getBoolean("RightClickHeld");
   }

   private float getChargeMultiplier(long chargeDuration) {
      if (chargeDuration >= 60L) {
         return 1.5F;
      } else if (chargeDuration >= 50L) {
         return 1.7F;
      } else {
         return chargeDuration >= 35L ? 1.3F : 1.0F;
      }
   }

   private int getChargeStageFromDuration(long duration) {
      if (duration >= 60L) {
         return 4;
      } else if (duration >= 50L) {
         return 3;
      } else if (duration >= 35L) {
         return 2;
      } else {
         return duration >= 20L ? 1 : 0;
      }
   }

   private void dealDamageInHitbox(Player player, Level level, Vec3 hitboxSize, float damage, Set<UUID> hitEntities, IWeaponActionState state, long currentTick) {
      float lookYaw = this.getLockedYaw(state);
      Vec3 horizontalLook = Vec3.directionFromRotation(0.0F, lookYaw).normalize();
      double hitboxDistance = hitboxSize.z / 2.0;
      Vec3 hitboxCenter = player.position().add(0.0, (double)player.getEyeHeight() / 2.0, 0.0).add(horizontalLook.scale(hitboxDistance));
      double searchRadius = Math.max(Math.max(hitboxSize.x, hitboxSize.y), hitboxSize.z);
      AABB searchBox = new AABB(
         hitboxCenter.x - searchRadius,
         hitboxCenter.y - searchRadius,
         hitboxCenter.z - searchRadius,
         hitboxCenter.x + searchRadius,
         hitboxCenter.y + searchRadius,
         hitboxCenter.z + searchRadius
      );
      List<LivingEntity> potentialTargets = level.getEntitiesOfClass(LivingEntity.class, searchBox);
      boolean hasHitAny = false;

      for (LivingEntity target : potentialTargets) {
         if (target != player && !hitEntities.contains(target.getUUID())) {
            if (target instanceof LargeMonsterPartEntity) {
               LargeMonsterPartEntity<?> part = (LargeMonsterPartEntity<?>)target;
               if (hitEntities.contains(part.parent.getUUID())) {
                  continue;
               }
            }

            if (this.isEntityInOrientedBox(player, target, hitboxCenter, hitboxSize, horizontalLook)) {
               hasHitAny = target.hurt(level.damageSources().playerAttack(player), damage);
               if (target instanceof LargeMonsterPartEntity<?> part) {
                  hitEntities.add(part.parent.getUUID());
               } else {
                  hitEntities.add(target.getUUID());
               }

               double knockbackStrength = 0.4;
               Vec3 knockbackDir = target.position().subtract(player.position()).normalize();
               target.setDeltaMovement(target.getDeltaMovement().add(knockbackDir.x * knockbackStrength, 0.1, knockbackDir.z * knockbackStrength));
               target.hurtMarked = true;
            }
         }
      }

      if (hasHitAny && state.getCurrentAction().equals("SLASH_3") && currentTick - state.getActionStartTick() < 30L) {
         state.getCustomData().putBoolean("HasHitWithPreSlash3", true);
         state.syncCustomDataToClient();
      }
   }

   private boolean isEntityInOrientedBox(Player player, LivingEntity target, Vec3 boxCenter, Vec3 boxSize, Vec3 forward) {
      Vec3 up = new Vec3(0.0, 1.0, 0.0);
      Vec3 right = forward.cross(up).normalize();
      Vec3 toTarget = target.position().add(0.0, (double)target.getEyeHeight() / 2.0, 0.0).subtract(boxCenter);
      double distForward = toTarget.dot(forward);
      double distRight = toTarget.dot(right);
      double distUp = toTarget.dot(up);
      double halfWidth = boxSize.x / 2.0;
      double halfHeight = boxSize.y / 2.0;
      double halfDepth = boxSize.z / 2.0;
      return Math.abs(distRight) <= halfWidth && Math.abs(distUp) <= halfHeight && Math.abs(distForward) <= halfDepth;
   }

   private Set<UUID> getHitEntitiesSet(IWeaponActionState state, String key) {
      Set<UUID> hitSet = new HashSet<>();
      if (state.getCustomData().contains(key)) {
         long[] uuidArray = state.getCustomData().getLongArray(key);

         for (int i = 0; i < uuidArray.length; i += 2) {
            UUID uuid = new UUID(uuidArray[i], uuidArray[i + 1]);
            hitSet.add(uuid);
         }
      }

      return hitSet;
   }

   private void storeHitEntitiesSet(IWeaponActionState state, String key, Set<UUID> hitSet) {
      List<Long> uuidList = new ArrayList<>();

      for (UUID uuid : hitSet) {
         uuidList.add(uuid.getMostSignificantBits());
         uuidList.add(uuid.getLeastSignificantBits());
      }

      long[] uuidArray = new long[uuidList.size()];

      for (int i = 0; i < uuidList.size(); i++) {
         uuidArray[i] = uuidList.get(i);
      }

      state.getCustomData().putLongArray(key, uuidArray);
      state.syncCustomDataToClient();
   }

   private void spawnChargeThresholdBurst(Player player, Level level, int stage) {
      if (!level.isClientSide) {
         float red;
         float green;
         float blue;
         float scale;
         int particleCount;
         switch (stage) {
            case 1:
               red = 1.0F;
               green = 1.0F;
               blue = 1.0F;
               scale = 0.3F;
               particleCount = 100;
               player.level()
                  .playSound(
                     null,
                     player.getX(),
                     player.getY(),
                     player.getZ(),
                     (SoundEvent)ModSounds.GREATSWORD_CHARGE_2.get(),
                     player.getSoundSource(),
                     2.0F,
                     1.0F
                  );
               break;
            case 2:
               red = 1.0F;
               green = 0.5F;
               blue = 0.0F;
               scale = 0.4F;
               particleCount = 100;
               player.level()
                  .playSound(
                     null,
                     player.getX(),
                     player.getY(),
                     player.getZ(),
                     (SoundEvent)ModSounds.GREATSWORD_CHARGE_1.get(),
                     player.getSoundSource(),
                     2.0F,
                     1.0F
                  );
               break;
            case 3:
               red = 1.0F;
               green = 0.0F;
               blue = 0.0F;
               scale = 0.5F;
               particleCount = 100;
               player.level()
                  .playSound(
                     null,
                     player.getX(),
                     player.getY(),
                     player.getZ(),
                     (SoundEvent)ModSounds.GREATSWORD_CHARGE_3.get(),
                     player.getSoundSource(),
                     2.0F,
                     1.0F
                  );
               break;
            case 4:
               red = 1.0F;
               green = 0.0F;
               blue = 0.0F;
               scale = 0.25F;
               particleCount = 50;
               break;
            default:
               return;
         }

         Vec3 playerPos = player.position().add(0.0, (double)player.getEyeHeight() / 2.0, 0.0);

         for (int i = 0; i < particleCount; i++) {
            double angle = level.random.nextDouble() * 2.0 * Math.PI;
            double height = (level.random.nextDouble() - 0.5) * 2.0;
            double radius = 0.3 + level.random.nextDouble() * 0.5;
            double offsetX = Math.cos(angle) * radius * Math.sqrt(1.0 - height * height);
            double offsetZ = Math.sin(angle) * radius * Math.sqrt(1.0 - height * height);
            double offsetY = height * 0.5;
            Vec3 particlePos = playerPos.add(offsetX, offsetY, offsetZ);
            Vec3 velocity = new Vec3(offsetX, offsetY, offsetZ).normalize().scale(0.15);
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.FROST_MOTE.get(), red, green, blue, scale * 0.1F, -1
            );
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particlePos, velocity, true), player);
            if (player instanceof ServerPlayer serverPlayer) {
               ModNetwork.sendToPlayer(new GenericParticlePacket(options, particlePos, velocity, true), serverPlayer);
            }
         }
      }
   }

   private void spawnGroundEffects(
      Level level, Player player, IWeaponActionState state, Vec3 offset, float spawnRadius, int debrisCount, int dustCount, int bigDustCount
   ) {
      if (!level.isClientSide) {
         float lockedYaw = this.getLockedYaw(state);
         Vec3 rotatedOffset = offset.yRot(-lockedYaw * (float) (Math.PI / 180.0));
         Vec3 centerPos = player.position().add(rotatedOffset);

         for (int i = 0; i < debrisCount; i++) {
            double angle = level.random.nextDouble() * 2.0 * Math.PI;
            double distance = level.random.nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               DebrisParticleOptions options = new DebrisParticleOptions(groundState);
               double randomX = (level.random.nextDouble() - 0.5) * 0.8;
               double randomY = level.random.nextDouble() * 0.8;
               double randomZ = (level.random.nextDouble() - 0.5) * 0.8;
               Vec3 velocity = new Vec3(randomX, randomY, randomZ);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, velocity, true), player);
               if (player instanceof ServerPlayer serverPlayer) {
                  ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, velocity, true), serverPlayer);
               }
            }
         }

         for (int ix = 0; ix < dustCount; ix++) {
            double angle = level.random.nextDouble() * 2.0 * Math.PI;
            double distance = level.random.nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               DustParticleOptions options = new DustParticleOptions(groundState);
               double randomX = (level.random.nextDouble() - 0.5) * 0.15;
               double randomY = level.random.nextDouble() * 0.15;
               double randomZ = (level.random.nextDouble() - 0.5) * 0.15;
               Vec3 velocity = new Vec3(randomX, randomY, randomZ);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, velocity, true), player);
               if (player instanceof ServerPlayer serverPlayer) {
                  ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, velocity, true), serverPlayer);
               }
            }
         }

         for (int ixx = 0; ixx < bigDustCount; ixx++) {
            double angle = level.random.nextDouble() * 2.0 * Math.PI;
            double distance = level.random.nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               BigDustParticleOptions options = new BigDustParticleOptions(groundState);
               Vec3 velocity = Vec3.ZERO;
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, velocity, true), player);
               if (player instanceof ServerPlayer serverPlayer) {
                  ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, velocity, true), serverPlayer);
               }
            }
         }
      }
   }

   private void spawnSmashedGroundEffect(Level level, Player player, IWeaponActionState state, Vec3 offset, float radius, int duration) {
      if (!level.isClientSide) {
         float lockedYaw = this.getLockedYaw(state);
         Vec3 rotatedOffset = offset.yRot(-lockedYaw * (float) (Math.PI / 180.0));
         Vec3 centerPos = player.position().add(rotatedOffset);
         List<BlockPos> blocks = new ArrayList<>();
         List<BlockState> states = new ArrayList<>();
         BlockPos center = BlockPos.containing(centerPos);

         for (BlockPos pos : BlockPos.betweenClosed(center.offset((int)(-radius), -3, (int)(-radius)), center.offset((int)radius, 3, (int)radius))) {
            if (pos.distSqr(center) <= (double)(radius * radius)) {
               MutableBlockPos groundPos = pos.mutable();

               while (level.getBlockState(groundPos).isAir() && groundPos.getY() > level.getMinBuildHeight()) {
                  groundPos.move(Direction.DOWN);
               }

               BlockState groundState = level.getBlockState(groundPos);
               if (groundState.isSolid() && !blocks.contains(groundPos)) {
                  blocks.add(groundPos.immutable());
                  states.add(groundState);
               }
            }
         }

         if (!blocks.isEmpty()) {
            SmashedGroundEffectEntity effect = new SmashedGroundEffectEntity(level, blocks, states, duration, radius);
            effect.setPos(centerPos);
            level.addFreshEntity(effect);
         }
      }
   }

   public boolean canRoll(IWeaponActionState state) {
      String currentAction = state.getCurrentAction();
      return !currentAction.equals("IDLE") && !currentAction.equals("SLASH_1_ENDLAG") && !currentAction.equals("SLASH_2_ENDLAG")
         ? state.getCustomData().getBoolean("CanRoll")
         : true;
   }

   public void forceIdle(IWeaponActionState state, Level level) {
      state.setCurrentAction("IDLE");
      state.setCanAct(true);
      state.setLastActionCompleteTick(level.getGameTime());
      state.getCustomData().putInt("ChargeStage", 0);
      state.getCustomData().putFloat("ChargeMultiplier", 1.0F);
      state.syncToClient();
   }

   @Override
   public boolean shouldBlockMovement(String currentAction) {
      return !currentAction.equals("IDLE");
   }

   @Override
   protected void tick(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick) {
      if (!level.isClientSide) {
         Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(rollCap -> {
            if (rollCap.isRolling() && !state.getCurrentAction().equals("IDLE")) {
               this.forceIdle(state, level);
            }
         });
         String currentAction = state.getCurrentAction();
         long actionDuration = currentTick - state.getActionStartTick();
         switch (currentAction) {
            case "CHARGING_1":
            case "CHARGING_2":
            case "CHARGING_3":
            case "CHARGING_3_FROM_SLASH_2":
               state.getCustomData().putBoolean("CanRoll", false);

               int stage = switch (currentAction) {
                  case "CHARGING_1" -> 1;
                  case "CHARGING_2" -> 2;
                  case "CHARGING_3", "CHARGING_3_FROM_SLASH_2" -> 3;
                  default -> 1;
               };
               if (!state.getCustomData().contains("PreservedChargeMultiplier")) {
                  int chargeStage = this.getChargeStageFromDuration(actionDuration);
                  int previousChargeStage = state.getCustomData().getInt("ChargeStage");
                  if (chargeStage != previousChargeStage) {
                     state.getCustomData().putInt("ChargeStage", chargeStage);
                     state.syncCustomDataToClient();
                  }
               } else {
                  float currentMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
                  int chargeStage;
                  if (currentMultiplier >= 1.7F) {
                     chargeStage = 3;
                  } else if (currentMultiplier >= 1.3F) {
                     chargeStage = 2;
                  } else {
                     chargeStage = 1;
                  }

                  int previousChargeStage = state.getCustomData().getInt("ChargeStage");
                  if (chargeStage != previousChargeStage) {
                     state.getCustomData().putInt("ChargeStage", chargeStage);
                     state.syncCustomDataToClient();
                  }
               }

               if (actionDuration == 1L
                  && state.getCustomData().contains("PreservedChargeMultiplier")
                  && state.getCustomData().getFloat("PreservedChargeMultiplier") > 1.0F) {
                  float preservedMultiplier = state.getCustomData().getFloat("PreservedChargeMultiplier");
                  int charge;
                  if (preservedMultiplier >= 1.7F) {
                     charge = 3;
                  } else if (preservedMultiplier >= 1.3F) {
                     charge = 2;
                  } else {
                     charge = 1;
                  }

                  this.spawnChargeThresholdBurst(player, level, charge);
                  state.getCustomData().putInt("ChargeStage", charge);
                  if (charge >= 1) {
                     state.getCustomData().putBoolean("Stage1Burst", true);
                  }

                  if (charge >= 2) {
                     state.getCustomData().putBoolean("Stage2Burst", true);
                  }

                  if (charge >= 3) {
                     state.getCustomData().putBoolean("Stage3Burst", true);
                  }

                  state.syncCustomDataToClient();
               }

               if (!state.getCustomData().contains("PreservedChargeMultiplier")) {
                  float chargeMultiplier = this.getChargeMultiplier(actionDuration);
                  state.getCustomData().putFloat("ChargeMultiplier", chargeMultiplier);
               } else {
                  float preservedMultiplierx = state.getCustomData().getFloat("PreservedChargeMultiplier");
                  float currentMultiplierx = this.getChargeMultiplier(actionDuration);
                  float finalMultiplier;
                  if (preservedMultiplierx >= 1.3F && preservedMultiplierx < 1.7F) {
                     if (actionDuration >= 35L) {
                        finalMultiplier = Math.max(1.7F, currentMultiplierx);
                     } else {
                        finalMultiplier = preservedMultiplierx;
                     }
                  } else if (preservedMultiplierx >= 1.7F) {
                     if (currentMultiplierx >= 60.0F && actionDuration >= 60L) {
                        finalMultiplier = 1.5F;
                     } else {
                        finalMultiplier = 1.7F;
                     }
                  } else {
                     finalMultiplier = Math.max(preservedMultiplierx, currentMultiplierx);
                  }

                  state.getCustomData().putFloat("ChargeMultiplier", finalMultiplier);
               }

               if (!state.getCustomData().contains("PreservedChargeMultiplier")) {
                  if (actionDuration == 20L) {
                     this.spawnChargeThresholdBurst(player, level, 1);
                     state.getCustomData().putBoolean("Stage1Burst", true);
                     state.syncCustomDataToClient();
                  }

                  if (actionDuration >= 35L && !state.getCustomData().getBoolean("Stage2Burst")) {
                     this.spawnChargeThresholdBurst(player, level, 2);
                     state.getCustomData().putBoolean("Stage2Burst", true);
                     state.syncCustomDataToClient();
                  }

                  if (actionDuration >= 50L && !state.getCustomData().getBoolean("Stage3Burst")) {
                     this.spawnChargeThresholdBurst(player, level, 3);
                     state.getCustomData().putBoolean("Stage3Burst", true);
                     state.syncCustomDataToClient();
                  }
               } else {
                  float preservedMultiplierx = state.getCustomData().getFloat("PreservedChargeMultiplier");
                  if (preservedMultiplierx >= 1.3F
                     && preservedMultiplierx < 1.7F
                     && actionDuration >= 35L
                     && !state.getCustomData().getBoolean("NextStageBurst")) {
                     this.spawnChargeThresholdBurst(player, level, 3);
                     state.getCustomData().putInt("ChargeStage", 3);
                     state.getCustomData().putBoolean("Stage3Burst", true);
                     state.getCustomData().putBoolean("NextStageBurst", true);
                     state.syncCustomDataToClient();
                  }
               }

               if (actionDuration >= 60L && !state.getCustomData().getBoolean("OverchargeBurst")) {
                  this.spawnChargeThresholdBurst(player, level, 4);
                  state.getCustomData().putBoolean("OverchargeBurst", true);
                  state.syncCustomDataToClient();
               }

               if (currentAction.equals("CHARGING_3") && actionDuration < 12L) {
                  this.movePlayerInLockedDirection(player, state, -0.05F);
               }

               if (actionDuration < 30L && currentAction.equals("CHARGING_3_FROM_SLASH_2")) {
                  this.movePlayerInLockedDirection(player, state, -0.05F);
               }

               if (currentAction.equals("CHARGING_2") && actionDuration < 20L) {
                  this.movePlayerInLockedDirection(player, state, -0.05F);
               }

               if (currentAction.equals("CHARGING_1") && actionDuration > 7L && actionDuration < 15L) {
                  this.movePlayerInLockedDirection(player, state, -0.05F);
               }

               if (this.isRightClickHeld(state) && actionDuration > 20L) {
                  this.performTackle(player, stack, state, level, currentTick);
                  return;
               }

               if (actionDuration >= 59L) {
                  this.performSlash(player, stack, state, level, currentTick, stage);
               }
               break;
            case "SLASH_1":
               if (actionDuration == 1L) {
                  player.level()
                     .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        (SoundEvent)ModSounds.GREATSWORD_SWING.get(),
                        player.getSoundSource(),
                        2.0F,
                        1.0F
                     );
               }

               if (actionDuration < 10L) {
                  this.movePlayerInLockedDirection(player, state, 0.12F);
               }

               if (actionDuration == 9L) {
                  player.level()
                     .playSound(
                        null, player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.GREATSWORD_HIT.get(), player.getSoundSource(), 2.0F, 1.0F
                     );
               }

               if (actionDuration == 14L) {
                  this.spawnGroundEffects(level, player, state, new Vec3(0.0, 0.0, 2.5), 1.0F, 5, 10, 0);
                  this.spawnSmashedGroundEffect(level, player, state, new Vec3(0.0, 0.0, 2.5), 1.0F, 100);
               }

               if (actionDuration >= 12L && actionDuration <= 18L) {
                  Set<UUID> hitEntities = this.getHitEntitiesSet(state, "Slash1Hits");
                  float chargeMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
                  float damage = this.attackDamage * chargeMultiplier;
                  this.dealDamageInHitbox(player, level, SLASH_1_HITBOX_SIZE, damage, hitEntities, state, currentTick);
                  this.storeHitEntitiesSet(state, "Slash1Hits", hitEntities);
               }

               if (actionDuration >= 10L && actionDuration <= 16L) {
                  Set<UUID> hitEntities = this.getHitEntitiesSet(state, "Slash1Hits");
                  float chargeMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
                  float damage = this.attackDamage * chargeMultiplier;
                  this.dealDamageInHitbox(player, level, new Vec3(2.0, 8.0, 2.0), damage, hitEntities, state, currentTick);
                  this.storeHitEntitiesSet(state, "Slash1Hits", hitEntities);
               }

               if (actionDuration >= 20L) {
                  state.setCurrentAction("SLASH_1_ENDLAG");
                  state.setActionStartTick(currentTick);
                  state.setCanAct(false);
                  state.syncToClient();
               }
               break;
            case "SLASH_1_ENDLAG":
               if (actionDuration < 2L) {
                  state.setCanAct(false);
               } else {
                  state.setCanAct(true);
               }

               if (actionDuration >= 20L && state.getCurrentAction().equals("SLASH_1_ENDLAG")) {
                  this.finishSlash(player, state, level, 1);
                  state.syncToClient();
               }
               break;
            case "SLASH_2":
               if (actionDuration == 1L) {
                  player.level()
                     .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        (SoundEvent)ModSounds.GREATSWORD_SWING.get(),
                        player.getSoundSource(),
                        2.0F,
                        1.0F
                     );
               }

               if (actionDuration < 15L) {
                  this.movePlayerInLockedDirection(player, state, 0.2F);
               }

               if (actionDuration == 10L) {
                  player.level()
                     .playSound(
                        null, player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.GREATSWORD_HIT.get(), player.getSoundSource(), 2.0F, 1.0F
                     );
               }

               if (actionDuration == 14L) {
                  this.spawnGroundEffects(level, player, state, new Vec3(0.0, 0.0, 2.5), 1.0F, 5, 10, 0);
                  this.spawnSmashedGroundEffect(level, player, state, new Vec3(0.0, 0.0, 2.5), 1.0F, 100);
               }

               if (actionDuration >= 14L && actionDuration <= 20L) {
                  Set<UUID> hitEntities = this.getHitEntitiesSet(state, "Slash2Hits");
                  float chargeMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
                  float damage = this.attackDamage * chargeMultiplier;
                  this.dealDamageInHitbox(player, level, SLASH_2_HITBOX_SIZE, damage * 1.5F, hitEntities, state, currentTick);
                  this.storeHitEntitiesSet(state, "Slash2Hits", hitEntities);
               }

               if (actionDuration >= 12L && actionDuration <= 18L) {
                  Set<UUID> hitEntities = this.getHitEntitiesSet(state, "Slash2Hits");
                  float chargeMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
                  float damage = this.attackDamage * chargeMultiplier;
                  this.dealDamageInHitbox(player, level, new Vec3(4.0, 8.0, 4.0), damage * 1.5F, hitEntities, state, currentTick);
                  this.storeHitEntitiesSet(state, "Slash2Hits", hitEntities);
               }

               if (actionDuration >= 22L) {
                  state.setCurrentAction("SLASH_2_ENDLAG");
                  state.setActionStartTick(currentTick);
                  state.setCanAct(false);
                  state.syncToClient();
               }
               break;
            case "SLASH_2_ENDLAG":
               if (actionDuration < 2L) {
                  state.setCanAct(false);
               } else {
                  state.setCanAct(true);
               }

               if (actionDuration >= 20L && state.getCurrentAction().equals("SLASH_2_ENDLAG")) {
                  this.finishSlash(player, state, level, 2);
                  state.syncToClient();
               }
               break;
            case "SLASH_3":
               state.setCanAct(false);
               if (actionDuration < 25L) {
                  this.movePlayerInLockedDirection(player, state, 0.2F);
               }

               if (actionDuration >= 30L && actionDuration < 45L) {
                  this.movePlayerInLockedDirection(player, state, 0.1F);
               }

               if (actionDuration == 13L) {
                  this.spawnGroundEffects(level, player, state, new Vec3(0.0, 0.0, 2.5), 1.0F, 5, 10, 0);
                  this.spawnSmashedGroundEffect(level, player, state, new Vec3(0.0, 0.0, 2.5), 1.0F, 100);
                  player.level()
                     .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(),
                        player.getSoundSource(),
                        2.0F,
                        1.0F
                     );
               }

               if (actionDuration == 26L) {
                  player.level()
                     .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        (SoundEvent)ModSounds.TRUE_CHARGED_SLASH.get(),
                        player.getSoundSource(),
                        3.0F,
                        1.0F
                     );
               }

               if (actionDuration == 44L) {
                  this.spawnGroundEffects(level, player, state, new Vec3(0.0, 0.0, 2.5), 2.0F, 5, 10, 0);
                  this.spawnSmashedGroundEffect(level, player, state, new Vec3(0.0, 0.0, 2.5), 2.0F, 100);
                  player.level()
                     .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                        player.getSoundSource(),
                        2.0F,
                        1.2F
                     );
                  ModNetwork.sendToClientsTracking(new ScreenShakePacket(50, 5.0F, ShakeEasing.IMPACT), player);
                  ModNetwork.sendToPlayer(new ScreenShakePacket(50, 5.0F, ShakeEasing.IMPACT), (ServerPlayer)player);
               }

               if (actionDuration >= 12L && actionDuration <= 15L) {
                  Set<UUID> hitEntities = this.getHitEntitiesSet(state, "Slash3Hits");
                  float chargeMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
                  float damage = this.attackDamage * chargeMultiplier;
                  this.dealDamageInHitbox(player, level, SLASH_1_HITBOX_SIZE, damage / 2.0F, hitEntities, state, currentTick);
                  this.storeHitEntitiesSet(state, "Slash3Hits", hitEntities);
               }

               if (actionDuration == 16L) {
                  state.getCustomData().remove("Slash3Hits");
               }

               if (actionDuration >= 42L && actionDuration <= 48L) {
                  Set<UUID> hitEntities = this.getHitEntitiesSet(state, "Slash3Hits");
                  float chargeMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
                  boolean hasHitFirst = state.getCustomData().getBoolean("HasHitWithPreSlash3");
                  float damage = !hasHitFirst ? this.attackDamage * chargeMultiplier : this.attackDamage * chargeMultiplier * 1.5F;
                  this.dealDamageInHitbox(player, level, SLASH_3_HITBOX_SIZE, damage * 4.0F, hitEntities, state, currentTick);
                  this.storeHitEntitiesSet(state, "Slash3Hits", hitEntities);
               }

               if (actionDuration == 49L) {
                  state.getCustomData().remove("HasHitWithPreSlash3");
               }

               if (actionDuration >= 65L) {
                  this.finishSlash(player, state, level, 3);
                  state.syncToClient();
               }
               break;
            case "TACKLE":
               if (actionDuration < 5L) {
                  this.movePlayerInLockedDirection(player, state, 0.4);
               }

               if (actionDuration >= 5L && state.getCustomData().contains("TackleIframe")) {
                  state.getCustomData().remove("TackleIframe");
               }

               if (actionDuration >= 7L) {
                  state.getCustomData().putBoolean("CanRoll", true);
                  if (this.isRightClickHeld(state)) {
                     this.performLeapingSlash(player, stack, state, level, currentTick);
                     return;
                  }
               }

               if (actionDuration >= 2L && actionDuration <= 8L) {
                  Set<UUID> hitEntities = this.getHitEntitiesSet(state, "TackleHits");
                  float damage = this.attackDamage * 0.5F;
                  this.dealDamageInHitbox(player, level, TACKLE_HITBOX_SIZE, damage, hitEntities, state, currentTick);
                  if (state.getCustomData().contains("TackleDodge")) {
                     state.getCustomData().putBoolean("ShouldPreserveCharge", true);
                     state.getCustomData().remove("TackleDodge");
                  }

                  this.storeHitEntitiesSet(state, "TackleHits", hitEntities);
               }

               if (actionDuration >= 8L) {
                  state.setCanAct(true);
               }

               if (actionDuration >= 20L) {
                  this.finishTackle(player, state, level);
                  state.syncToClient();
               }
               break;
            case "LEAPING_SLASH":
               if (actionDuration > 10L && actionDuration < 16L) {
                  this.movePlayerInLockedDirection(player, state, 0.1F);
               }

               if (actionDuration >= 16L && actionDuration < 24L) {
                  this.movePlayerInLockedDirection(player, state, 0.3F);
               }

               if (actionDuration >= 24L && actionDuration < 32L) {
                  this.movePlayerInLockedDirection(player, state, 0.2F);
               }

               if (actionDuration >= 32L && actionDuration < 35L) {
                  this.movePlayerInLockedDirection(player, state, 0.12F);
               }

               if (actionDuration >= 35L && actionDuration < 43L) {
                  this.movePlayerInLockedDirection(player, state, 0.05F);
               }

               if (actionDuration == 15L) {
                  player.level()
                     .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        (SoundEvent)ModSounds.GREATSWORD_SWING.get(),
                        player.getSoundSource(),
                        2.0F,
                        1.2F
                     );
               }

               if (actionDuration == 25L) {
                  this.spawnGroundEffects(level, player, state, new Vec3(2.0, 0.0, 0.2), 1.0F, 5, 10, 0);
                  this.spawnSmashedGroundEffect(level, player, state, new Vec3(2.0, 0.0, 0.2), 2.0F, 100);
                  player.level()
                     .playSound(
                        null, player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.GREATSWORD_HIT.get(), player.getSoundSource(), 2.0F, 1.2F
                     );
               }

               if (actionDuration >= 24L && actionDuration <= 35L) {
                  Set<UUID> hitEntities = this.getHitEntitiesSet(state, "LeapingSlashHits");
                  float chargeMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
                  float damage = this.attackDamage * chargeMultiplier;
                  this.dealDamageInHitbox(player, level, new Vec3(6.0, 3.0, 5.0), damage * 1.2F, hitEntities, state, currentTick);
                  this.storeHitEntitiesSet(state, "LeapingSlashHits", hitEntities);
               }

               if (actionDuration >= 60L) {
                  this.finishSlash(player, state, level, 0);
                  state.syncToClient();
               }
               break;
            case "IDLE":
               if (this.isRightClickHeld(state)) {
                  Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(rollCap -> {
                     if (rollCap.isRolling() && rollCap.getTimer() < 10) {
                        rollCap.setRolling(false);
                        this.performTackle(player, stack, state, level, currentTick);
                        state.syncToClient();
                     }
                  });
               }

               state.setCanAct(true);
         }
      }
   }

   @Override
   protected boolean onActionPress(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick) {
      String currentAction = state.getCurrentAction();
      long actionDuration = currentTick - state.getActionStartTick();
      AtomicBoolean isRolling = new AtomicBoolean(false);
      Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(rollCap -> {
         if (rollCap.isRolling()) {
            this.forceIdle(state, level);
            isRolling.set(true);
         }
      });
      if (isRolling.get()) {
         return false;
      } else if (currentAction.equals("IDLE")) {
         this.startCharge(player, state, level, currentTick, 1, false);
         return true;
      } else if (currentAction.equals("SLASH_1_ENDLAG") && state.canAct()) {
         this.startCharge(player, state, level, currentTick, 2, false);
         return true;
      } else if (currentAction.equals("SLASH_2_ENDLAG") && state.canAct()) {
         this.startCharge(player, state, level, currentTick, 3, true);
         return true;
      } else if (currentAction.equals("TACKLE") && state.canAct()) {
         int tackleStage = state.getCustomData().getInt("TackleStage");
         if (tackleStage < 1) {
            tackleStage = 1;
         }

         if (tackleStage > 3) {
            tackleStage = 3;
         }

         this.startCharge(player, state, level, currentTick, tackleStage, false);
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onActionRelease(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick) {
      String currentAction = state.getCurrentAction();
      long actionDuration = currentTick - state.getActionStartTick();
      boolean isCharging = currentAction.equals("CHARGING_1")
         || currentAction.equals("CHARGING_2")
         || currentAction.equals("CHARGING_3")
         || currentAction.equals("CHARGING_3_FROM_SLASH_2");
      if (!isCharging) {
         return false;
      } else if (actionDuration < 3L) {
         return false;
      } else if (actionDuration < 20L) {
         return false;
      } else {
         switch (currentAction) {
            case "CHARGING_1":
               this.performSlash(player, stack, state, level, currentTick, 1);
               return true;
            case "CHARGING_2":
               this.performSlash(player, stack, state, level, currentTick, 2);
               return true;
            case "CHARGING_3":
            case "CHARGING_3_FROM_SLASH_2":
               this.performSlash(player, stack, state, level, currentTick, 3);
               return true;
            default:
               return false;
         }
      }
   }

   @Override
   protected void onActionHold(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick, int holdDuration) {
   }

   private void startCharge(Player player, IWeaponActionState state, Level level, long currentTick, int stage, boolean fromSlash2) {
      if (state.getCustomData().getBoolean("ShouldPreserveCharge") && state.getCustomData().contains("TempChargeMultiplier")) {
         float chargeToPreserve = state.getCustomData().getFloat("TempChargeMultiplier");
         if (chargeToPreserve > 1.0F) {
            state.getCustomData().putFloat("PreservedChargeMultiplier", chargeToPreserve);
         }

         state.getCustomData().remove("ShouldPreserveCharge");
         state.getCustomData().remove("TempChargeMultiplier");
      } else {
         state.getCustomData().remove("ShouldPreserveCharge");
         state.getCustomData().remove("TempChargeMultiplier");
         state.getCustomData().remove("PreservedChargeMultiplier");
      }

      state.getCustomData().remove("Stage1Burst");
      state.getCustomData().remove("Stage2Burst");
      state.getCustomData().remove("Stage3Burst");
      state.getCustomData().remove("OverchargeBurst");
      state.getCustomData().remove("NextStageBurst");
      if (stage == 1 && !state.getCurrentAction().equals("TACKLE")) {
         state.getCustomData().remove("PreservedChargeMultiplier");
      }

      String chargeAction;
      ResourceLocation chargeAnim;
      switch (stage) {
         case 1:
            chargeAction = "CHARGING_1";
            chargeAnim = ANIM_CHARGE_1;
            break;
         case 2:
            chargeAction = "CHARGING_2";
            chargeAnim = ANIM_CHARGE_2;
            break;
         case 3:
            if (fromSlash2) {
               chargeAction = "CHARGING_3_FROM_SLASH_2";
               chargeAnim = ANIM_CHARGE_3_FROM_SLASH;
            } else {
               chargeAction = "CHARGING_3";
               chargeAnim = ANIM_CHARGE_3;
            }
            break;
         default:
            return;
      }

      state.setCurrentAction(chargeAction);
      state.setActionStartTick(currentTick);
      state.setCanAct(false);
      int transitionTicks = 10;
      AnimationAPI.transitionTo(player, chargeAnim, 60, false, -1.0F, transitionTicks);
   }

   private void performLeapingSlash(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick) {
      Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(rollCap -> {
         if (rollCap.isRolling()) {
            this.forceIdle(state, level);
         }
      });
      state.setCurrentAction("LEAPING_SLASH");
      state.setActionStartTick(currentTick);
      state.setCanAct(false);
      state.getCustomData().putBoolean("CanRoll", false);
      if (state.getCustomData().contains("TackleChargeMultiplier")) {
         float chargeMultiplier = state.getCustomData().getFloat("TackleChargeMultiplier");
         state.getCustomData().putFloat("ChargeMultiplier", chargeMultiplier);
      } else {
         state.getCustomData().putFloat("ChargeMultiplier", 1.0F);
      }

      state.getCustomData().remove("LeapingSlashHits");
      float lockedYaw = this.getLockedYaw(state);
      AnimationAPI.transitionTo(player, ANIM_LEAPING_SLASH, 60, false, lockedYaw, 5);
      stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
   }

   private void performSlash(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick, int stage) {
      new AtomicBoolean(false);
      Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(rollCap -> {
         if (rollCap.isRolling()) {
            this.forceIdle(state, level);
         }
      });
      state.getCustomData().putBoolean("CanRoll", false);
      String slashAction;
      ResourceLocation slashAnim;
      int totalDuration;
      switch (stage) {
         case 1:
            slashAction = "SLASH_1";
            slashAnim = ANIM_SLASH_1;
            totalDuration = 40;
            state.getCustomData().remove("Slash1Hits");
            break;
         case 2:
            slashAction = "SLASH_2";
            slashAnim = ANIM_SLASH_2;
            totalDuration = 42;
            state.getCustomData().remove("Slash2Hits");
            break;
         case 3:
            slashAction = "SLASH_3";
            slashAnim = ANIM_SLASH_3;
            totalDuration = 65;
            state.getCustomData().remove("Slash3Hits");
            break;
         default:
            return;
      }

      this.storeLockednYaw(player, state);
      float lockedYaw = this.getLockedYaw(state);
      state.setCurrentAction(slashAction);
      state.setActionStartTick(currentTick);
      state.setCanAct(false);
      AnimationAPI.transitionTo(player, slashAnim, totalDuration, false, lockedYaw, 10);
      stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
   }

   private void performTackle(Player player, ItemStack stack, IWeaponActionState state, Level level, long currentTick) {
      this.storeLockednYaw(player, state);
      state.getCustomData().putBoolean("CanRoll", false);
      state.getCustomData().remove("TackleHits");
      state.getCustomData().putBoolean("TackleIframe", true);
      state.getCustomData().putBoolean("ShouldPreserveCharge", false);
      if (state.getCustomData().contains("ChargeMultiplier")) {
         float chargeMultiplier = state.getCustomData().getFloat("ChargeMultiplier");
         state.getCustomData().putFloat("TackleChargeMultiplier", chargeMultiplier);
         state.getCustomData().putFloat("TempChargeMultiplier", chargeMultiplier);
      } else {
         state.getCustomData().putFloat("TackleChargeMultiplier", 1.0F);
         state.getCustomData().putFloat("TempChargeMultiplier", 1.0F);
      }

      state.setCurrentAction("TACKLE");
      state.setActionStartTick(currentTick);
      state.setCanAct(false);
      String lastAction = state.getLastAction();
      int currentStage = 0;
      if (lastAction.equals("CHARGING_1")) {
         currentStage = 1;
      } else if (lastAction.equals("CHARGING_2")) {
         currentStage = 2;
      } else if (!lastAction.equals("CHARGING_3") && !lastAction.equals("CHARGING_3_FROM_SLASH_2")) {
         currentStage = state.getCustomData().getInt("TackleStage");
         if (currentStage < 1) {
            currentStage = 1;
         }
      } else {
         currentStage = 3;
      }

      int nextStage = Math.min(currentStage + 1, 3);
      state.getCustomData().putInt("TackleStage", nextStage);
      float lockedYaw = this.getLockedYaw(state);
      AnimationAPI.transitionTo(player, ANIM_TACKLE, 20, false, lockedYaw, 5);
      stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
   }

   private void finishSlash(Player player, IWeaponActionState state, Level level, int stage) {
      state.setCurrentAction("IDLE");
      state.setCanAct(true);
      state.setLastActionCompleteTick(level.getGameTime());
      state.getCustomData().putBoolean("CanRoll", true);
      state.getCustomData().putInt("TackleStage", stage);
      state.getCustomData().putInt("ChargeStage", 0);
      state.getCustomData().remove("PreservedChargeMultiplier");
   }

   private void finishTackle(Player player, IWeaponActionState state, Level level) {
      state.setCurrentAction("IDLE");
      state.setCanAct(true);
      state.setLastActionCompleteTick(level.getGameTime());
      state.getCustomData().putBoolean("CanRoll", true);
      state.getCustomData().remove("ShouldPreserveCharge");
      state.getCustomData().remove("TempChargeMultiplier");
      if (!state.getCustomData().contains("PreservedChargeMultiplier")) {
         state.getCustomData().putInt("ChargeStage", 0);
      }
   }
}
