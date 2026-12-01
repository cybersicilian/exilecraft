package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.ModTags;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class IgnathosFuelGoal extends Goal {
   private final IgnathosEntity ignathos;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private IgnathosFuelGoal.Phase currentPhase;
   private BlockPos targetBlockPos;
   private BlockState targetBlockState;
   private final List<BlockPos> validStandSpots = new ArrayList<>();
   private BlockPos primaryPathTarget;
   private int stuckTicks = 0;
   private Vec3 lastPos = Vec3.ZERO;

   public IgnathosFuelGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.ignathos.getTarget() != null && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.FUEL;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.FUEL;
   }

   public void start() {
      this.tickCount = 0;
      this.stuckTicks = 0;
      this.isExecuting = true;
      this.currentPhase = IgnathosFuelGoal.Phase.LOOK;
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setFuelState(IgnathosEntity.FuelState.LOOK.ordinal());
      this.targetBlockPos = null;
      this.primaryPathTarget = null;
      this.targetBlockState = null;
      this.validStandSpots.clear();
      this.ignathos.setRunning(true);
      this.lastPos = this.ignathos.position();
   }

   public void stop() {
      this.isExecuting = false;
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      this.ignathos.setHeldBlock(Blocks.AIR.defaultBlockState());
      if (this.ignathos.getCurrentAbility() == IgnathosEntity.Ability.FUEL) {
         this.ignathos.setCurrentAbility(IgnathosEntity.Ability.NONE);
      }

      this.ignathos.setFuelState(IgnathosEntity.FuelState.NONE.ordinal());
      this.currentPhase = null;
      this.ignathos.setRotationManual(false);
      this.ignathos.setRunning(false);
   }

   public void tick() {
      this.tickCount++;
      if (this.currentPhase != null) {
         switch (this.currentPhase) {
            case LOOK:
               if (this.tickCount == 25) {
                  this.findFuelAndPopulateSpots();
               }

               if (this.tickCount > 32) {
                  if (!this.validStandSpots.isEmpty()) {
                     this.transitionTo(IgnathosFuelGoal.Phase.RUN);
                  } else {
                     this.stop();
                  }
               }
               break;
            case RUN:
               this.ignathos.setRotationManual(false);
               BlockPos bestSpot = null;
               double bestDistSqr = Double.MAX_VALUE;
               int bestPriority = -999;

               for (BlockPos spot : this.validStandSpots) {
                  double d = this.ignathos.distanceToSqr((double)spot.getX() + 0.5, (double)spot.getY(), (double)spot.getZ() + 0.5);
                  int priority = this.getSpotPriority(spot);
                  if (priority > bestPriority) {
                     bestPriority = priority;
                     bestSpot = spot;
                     bestDistSqr = d;
                  } else if (priority == bestPriority && d < bestDistSqr) {
                     bestSpot = spot;
                     bestDistSqr = d;
                  }
               }

               if (bestSpot == null && this.primaryPathTarget != null) {
                  bestSpot = this.primaryPathTarget;
                  bestDistSqr = this.ignathos
                     .distanceToSqr(
                        (double)this.primaryPathTarget.getX() + 0.5,
                        (double)this.primaryPathTarget.getY(),
                        (double)this.primaryPathTarget.getZ() + 0.5
                     );
               }

               if (bestSpot == null) {
                  return;
               }

               if (bestDistSqr < 0.6) {
                  this.performSnapAndTransition(bestSpot);
                  return;
               }

               if (bestDistSqr < 12.0) {
                  this.ignathos.getNavigation().stop();
                  this.ignathos.setRotationManual(true);
                  if (this.targetBlockPos != null) {
                     double dx = (double)this.targetBlockPos.getX() + 0.5 - this.ignathos.getX();
                     double dz = (double)this.targetBlockPos.getZ() + 0.5 - this.ignathos.getZ();
                     float targetYaw = (float)(Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
                     this.ignathos.setYRot(targetYaw);
                     this.ignathos.yBodyRot = targetYaw;
                     this.ignathos.yHeadRot = targetYaw;
                  }

                  Vec3 currentPos = this.ignathos.position();
                  Vec3 targetPos = Vec3.atBottomCenterOf(bestSpot);
                  Vec3 moveVec = targetPos.subtract(currentPos).normalize().scale(0.3);
                  this.ignathos.setScaledHorizontalDeltaMovement(moveVec.x, moveVec.z);
               } else {
                  this.ignathos.setRotationManual(false);
                  if (this.tickCount == 1 || this.tickCount % 5 == 0) {
                     this.ignathos
                        .getNavigation()
                        .moveTo((double)bestSpot.getX() + 0.5, (double)bestSpot.getY(), (double)bestSpot.getZ() + 0.5, 1.6);
                  }
               }

               if (this.tickCount % 5 == 0) {
                  double moveDist = this.lastPos.distanceToSqr(this.ignathos.position());
                  if (moveDist < 0.005) {
                     this.stuckTicks++;
                     if (this.stuckTicks > 40) {
                        this.stop();
                     }
                  } else {
                     this.stuckTicks = 0;
                  }

                  this.lastPos = this.ignathos.position();
               }

               if (this.tickCount > 120) {
                  this.stop();
               }
               break;
            case HEIGHT0:
            case HEIGHT1:
            case HEIGHT2:
               if (this.tickCount == 7) {
                  this.ignathos
                     .level()
                     .playSound(
                        null,
                        this.ignathos.getX(),
                        this.ignathos.getY(),
                        this.ignathos.getZ(),
                        (SoundEvent)ModSounds.IGNATHOS_SOUND1.get(),
                        this.ignathos.getSoundSource(),
                        3.0F,
                        1.0F
                     );
               }

               if (this.tickCount == 24) {
                  this.breakAndGrabBlock();
               }

               if (this.currentPhase == IgnathosFuelGoal.Phase.HEIGHT2 && this.tickCount >= 24 && this.tickCount <= 28) {
                  this.ignathos.setScaledHorizontalDeltaMovement(this.ignathos.getLookAngle().normalize().scale(-0.5));
               }

               if (this.tickCount >= 37) {
                  this.transitionTo(IgnathosFuelGoal.Phase.EAT);
               }
               break;
            case EAT:
               double forwardOffset = 0.0;
               double upOffset = 1.0;
               double sideOffset = 1.0;
               if (this.tickCount == 1) {
                  this.ignathos
                     .level()
                     .playSound(
                        null,
                        this.ignathos.getX(),
                        this.ignathos.getY(),
                        this.ignathos.getZ(),
                        (SoundEvent)ModSounds.IGNATHOS_GROWL2.get(),
                        this.ignathos.getSoundSource(),
                        3.0F,
                        1.0F
                     );
               }

               if (this.tickCount % 4 == 0
                  && this.tickCount <= 20
                  && this.targetBlockState != null
                  && this.ignathos.level() instanceof ServerLevel serverLevel) {
                  Vec3 forwardDir = Vec3.directionFromRotation(0.0F, this.ignathos.yBodyRot);
                  Vec3 rightDir = new Vec3(-forwardDir.z, 0.0, forwardDir.x);
                  Vec3 spawnPos = this.ignathos
                     .left_claw
                     .position()
                     .add(0.0, upOffset, 0.0)
                     .add(forwardDir.scale(forwardOffset))
                     .add(rightDir.scale(sideOffset));
                  serverLevel.sendParticles(
                     new BlockParticleOption(ParticleTypes.BLOCK, this.targetBlockState),
                     spawnPos.x,
                     spawnPos.y,
                     spawnPos.z,
                     5,
                     0.2,
                     0.2,
                     0.2,
                     0.05
                  );
               }

               if ((this.tickCount == 9 || this.tickCount == 14) && this.targetBlockState != null) {
                  this.ignathos
                     .level()
                     .playSound(
                        null,
                        this.ignathos.getX(),
                        this.ignathos.getY(),
                        this.ignathos.getZ(),
                        this.targetBlockState.getSoundType().getPlaceSound(),
                        this.ignathos.getSoundSource(),
                        2.0F,
                        0.8F
                     );
               }

               if (this.tickCount == 20 && this.ignathos.level() instanceof ServerLevel serverLevel) {
                  boolean isTnt = this.targetBlockState != null && this.targetBlockState.is(Blocks.TNT);
                  this.ignathos.setHeldBlock(Blocks.AIR.defaultBlockState());
                  if (isTnt) {
                     Vec3 savedMovement = this.ignathos.getDeltaMovement();
                     serverLevel.explode(
                        null, this.ignathos.getX(), this.ignathos.getY() + 1.0, this.ignathos.getZ(), 4.0F, ExplosionInteraction.NONE
                     );
                     this.ignathos.setDeltaMovement(savedMovement);
                     this.ignathos.setCurrentStaggerState(IgnathosEntity.StaggerState.TOPPLE);
                     this.ignathos.setWantsToIgnite(true);
                  } else {
                     if (this.targetBlockState != null) {
                        this.ignathos
                           .level()
                           .playSound(
                              null,
                              this.ignathos.getX(),
                              this.ignathos.getY(),
                              this.ignathos.getZ(),
                              this.targetBlockState.getSoundType().getBreakSound(),
                              this.ignathos.getSoundSource(),
                              2.0F,
                              0.9F
                           );
                     }

                     Vec3 forwardDir = Vec3.directionFromRotation(0.0F, this.ignathos.yBodyRot);
                     Vec3 rightDir = new Vec3(-forwardDir.z, 0.0, forwardDir.x);
                     Vec3 spawnPos = this.ignathos
                        .left_claw
                        .position()
                        .add(0.0, upOffset, 0.0)
                        .add(forwardDir.scale(forwardOffset))
                        .add(rightDir.scale(sideOffset));
                     serverLevel.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, this.targetBlockState),
                        spawnPos.x,
                        spawnPos.y,
                        spawnPos.z,
                        50,
                        0.2,
                        0.2,
                        0.2,
                        0.05
                     );
                  }
               }

               if (this.tickCount >= 35) {
                  this.ignathos.setHeldBlock(Blocks.AIR.defaultBlockState());
                  this.ignathos.setWantsToIgnite(true);
                  this.stop();
               }
         }
      }
   }

   private int getSpotPriority(BlockPos spot) {
      if (this.targetBlockPos == null) {
         return 0;
      } else {
         int yDiff = this.targetBlockPos.getY() - spot.getY();
         if (yDiff == 1) {
            return 3;
         } else if (yDiff == 0) {
            return 2;
         } else {
            return yDiff == -1 ? 1 : 0;
         }
      }
   }

   private void performSnapAndTransition(BlockPos finalStandPos) {
      this.ignathos.getNavigation().stop();
      this.ignathos.setDeltaMovement(Vec3.ZERO);
      Vec3 fuelCenter = Vec3.atCenterOf(this.targetBlockPos);
      Vec3 standCenter = Vec3.atCenterOf(finalStandPos);
      Vec3 dirVec = standCenter.subtract(fuelCenter).normalize();
      double snapDistance = 3.5;
      Vec3 exactSnapPos = fuelCenter.add(dirVec.scale(snapDistance));
      this.ignathos.setPos(exactSnapPos.x, exactSnapPos.y, exactSnapPos.z);
      Vec3 vecToTarget = fuelCenter.subtract(this.ignathos.position());
      Direction facing = Direction.getNearest(vecToTarget.x, vecToTarget.y, vecToTarget.z);
      this.ignathos.setYRot(facing.toYRot());
      this.ignathos.yBodyRot = facing.toYRot();
      this.ignathos.yHeadRot = facing.toYRot();
      this.ignathos.setRotationManual(true);
      this.ignathos.setTargetRotation(this.ignathos.getYawFromDirection(vecToTarget), 0.0F, 5);
      int yDiff = this.targetBlockPos.getY() - finalStandPos.getY();
      if (yDiff == -1) {
         this.transitionTo(IgnathosFuelGoal.Phase.HEIGHT0);
      } else if (yDiff == 0) {
         this.transitionTo(IgnathosFuelGoal.Phase.HEIGHT1);
      } else if (yDiff == 1) {
         this.transitionTo(IgnathosFuelGoal.Phase.HEIGHT2);
      } else {
         this.stop();
      }
   }

   private void transitionTo(IgnathosFuelGoal.Phase nextPhase) {
      this.currentPhase = nextPhase;
      this.tickCount = 0;
      if (nextPhase == IgnathosFuelGoal.Phase.HEIGHT0) {
         this.ignathos.setFuelState(IgnathosEntity.FuelState.HEIGHT0.ordinal());
      } else if (nextPhase == IgnathosFuelGoal.Phase.HEIGHT1) {
         this.ignathos.setFuelState(IgnathosEntity.FuelState.HEIGHT1.ordinal());
      } else if (nextPhase == IgnathosFuelGoal.Phase.HEIGHT2) {
         this.ignathos.setFuelState(IgnathosEntity.FuelState.HEIGHT2.ordinal());
      } else if (nextPhase == IgnathosFuelGoal.Phase.EAT) {
         this.ignathos.setFuelState(IgnathosEntity.FuelState.EAT.ordinal());
      } else if (nextPhase == IgnathosFuelGoal.Phase.RUN) {
         this.ignathos.setFuelState(IgnathosEntity.FuelState.NONE.ordinal());
      }
   }

   private void breakAndGrabBlock() {
      if (this.targetBlockPos != null && this.ignathos.level() != null) {
         this.ignathos.level().destroyBlock(this.targetBlockPos, false);
         this.ignathos.setHeldBlock(this.targetBlockState);
      }
   }

   private void findFuelAndPopulateSpots() {
      BlockPos entityPos = this.ignathos.blockPosition();
      int searchRadius = 64;
      this.validStandSpots.clear();
      List<BlockPos> fuelCandidates = new ArrayList<>();
      BlockPos.betweenClosed(entityPos.offset(-searchRadius, -8, -searchRadius), entityPos.offset(searchRadius, 8, searchRadius)).forEach(pos -> {
         BlockState statex = this.ignathos.level().getBlockState(pos);
         if (statex.is(ModTags.Blocks.IGNATHOS_FUELS)) {
            fuelCandidates.add(pos.immutable());
         }
      });
      fuelCandidates.sort((a, b) -> Double.compare(a.distSqr(entityPos), b.distSqr(entityPos)));

      for (BlockPos fuelBlock : fuelCandidates) {
         List<BlockPos> tempSpots = new ArrayList<>();
         BlockPos tempPrimaryPath = null;
         double bestSpotScore = -Double.MAX_VALUE;

         for (int yOffset = 2; yOffset >= -1; yOffset--) {
            BlockPos candidateLog = fuelBlock.offset(0, yOffset, 0);
            BlockState state = this.ignathos.level().getBlockState(candidateLog);
            if (state.is(ModTags.Blocks.IGNATHOS_FUELS)) {
               for (Direction dir : Plane.HORIZONTAL) {
                  BlockPos baseSpot = candidateLog.relative(dir, 4);

                  for (int spotYOffset = -1; spotYOffset <= 1; spotYOffset++) {
                     BlockPos spot = baseSpot.offset(0, spotYOffset, 0);
                     if (this.isValidStandSpot(spot, candidateLog.getY())) {
                        Path path = this.ignathos.getNavigation().createPath(spot, 1);
                        if (path != null && path.canReach()) {
                           tempSpots.add(spot);
                           int priority = 0;
                           int yDiff = candidateLog.getY() - spot.getY();
                           if (yDiff == 1) {
                              priority = 3000;
                           } else if (yDiff == 0) {
                              priority = 2000;
                           } else if (yDiff == -1) {
                              priority = 1000;
                           }

                           double score = (double)((float)priority - path.getDistToTarget());
                           if (score > bestSpotScore) {
                              bestSpotScore = score;
                              tempPrimaryPath = spot;
                              this.targetBlockPos = candidateLog;
                              this.targetBlockState = state;
                           }
                        }
                     }
                  }
               }
            }
         }

         if (!tempSpots.isEmpty()) {
            this.validStandSpots.addAll(tempSpots);
            this.primaryPathTarget = tempPrimaryPath;
            return;
         }
      }
   }

   private boolean isValidStandSpot(BlockPos pos, int targetY) {
      if (!this.ignathos.level().getBlockState(pos).isAir()) {
         return false;
      } else if (!this.ignathos.level().getBlockState(pos.below()).isSolidRender(this.ignathos.level(), pos.below())) {
         return false;
      } else {
         int yDiff = targetY - pos.getY();
         return yDiff >= -1 && yDiff <= 1;
      }
   }

   private static enum Phase {
      LOOK,
      RUN,
      HEIGHT0,
      HEIGHT1,
      HEIGHT2,
      EAT;
   }
}
