package org.thecelestialworkshop.celestisynth.common.item.weapons;

import org.thecelestialworkshop.celestisynth.common.registry.CSItems;
import org.thecelestialworkshop.celestisynth.api.animation.player.AnimationManager;
import org.thecelestialworkshop.celestisynth.api.item.CSGeoItem;
import org.thecelestialworkshop.celestisynth.api.item.CSWeapon;
import org.thecelestialworkshop.celestisynth.api.item.CSWeaponUtil;
import org.thecelestialworkshop.celestisynth.common.attack.base.WeaponAttackInstance;
import org.thecelestialworkshop.celestisynth.common.capabilities.CSEntityCapabilityProvider;
import org.thecelestialworkshop.celestisynth.common.entity.base.CSEffectEntity;
import org.thecelestialworkshop.celestisynth.common.entity.helper.CSVisualAnimation;
import org.thecelestialworkshop.celestisynth.common.entity.mob.misc.RainfallTurret;
import org.thecelestialworkshop.celestisynth.common.entity.projectile.RainfallArrow;
import org.thecelestialworkshop.celestisynth.common.registry.*;
import org.thecelestialworkshop.celestisynth.util.EnchantLevels;
import org.thecelestialworkshop.celestisynth.util.ParticleUtil;
import org.thecelestialworkshop.celestisynth.util.StackTags;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.animatable.GeoAnimatable;

import java.util.List;
import java.util.stream.StreamSupport;

public class RainfallSerenityItem extends BowItem implements CSWeapon, CSGeoItem {
    public static CSVisualAnimation SPECIAL_RAINFALL = new CSVisualAnimation("animation.cs_effect.special_rainfall", 50);
    public static final String PULL = "cs.pull";
    public static final String PULLING = "cs.pulling";

    public RainfallSerenityItem(Properties pProperties) {
        super(pProperties);
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    @Override
    public String geoIdentifier() {
        return "rainfall_serenity";
    }

    @Override
    public String texture(ItemStack stack) {
        float pull = attackExtras(stack).getFloat(PULL);
        float pulling = attackExtras(stack).getFloat(PULLING);
        if (pulling == 1 && pull >= 1) {
            return "rainfall_serenity_pulling_2";
        } else if (pulling == 1 && pull >= 0.5) {
            return "rainfall_serenity_pulling_1";
        } else if (pulling >= 1) {
            return "rainfall_serenity_pulling_0";
        } else  {
            return "rainfall_serenity";
        }
    }

    @Override
    public GeoAnimatable cacheItem() {
        return this;
    }

    @Override
    public int getPassiveAmount() {
        return 0;
    }

    @Override
    public int getSkillsAmount() {
        return 4;
    }

    @Override
    public ImmutableList<WeaponAttackInstance> getPossibleAttacks(Player player, ItemStack stack, int useDuration) {
        return null;
    }

    public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pHand) {
        ItemStack heldStack = pPlayer.getItemInHand(pHand);
        StackTags.Element elementData = attackController(heldStack);
        InteractionResultHolder<ItemStack> ret = net.neoforged.neoforge.event.EventHooks.onArrowNock(heldStack, pLevel, pPlayer, pHand, true);

        if (ret != null) return ret;

        if (!pPlayer.isShiftKeyDown()) {
            pPlayer.startUsingItem(pHand);
            elementData.putBoolean(ANIMATION_BEGUN_KEY, true);
            if (pHand == InteractionHand.MAIN_HAND) {
                AnimationManager.playAnimation(pLevel, CSPlayerAnimations.ANIM_RAINFALL_AIM_RIGHT.get());
            } else {
                AnimationManager.playAnimation(pLevel, CSPlayerAnimations.ANIM_RAINFALL_AIM_LEFT.get());
            }

            return InteractionResultHolder.consume(heldStack);

        } else {
            if (!pPlayer.getCooldowns().isOnCooldown(this)) {
                shiftSkill(pLevel, pPlayer);
                pPlayer.getCooldowns().addCooldown(this, 200);
                return InteractionResultHolder.success(heldStack);
            }

            return InteractionResultHolder.fail(heldStack);
        }
    }

    @Override
    public void inventoryTick(ItemStack pStack, Level pLevel, Entity pEntity, int pSlotId, boolean pIsSelected) {
        super.inventoryTick(pStack, pLevel, pEntity, pSlotId, pIsSelected);

        if (pEntity instanceof LivingEntity living) {
            if (living.getUseItem() != pStack) {
                attackExtras(pStack).putFloat(PULL, 0);
                attackExtras(pStack).putFloat(PULLING, 0);
            } else {
                attackExtras(pStack).putFloat(PULL, (pStack.getUseDuration(living) - living.getUseItemRemainingTicks()) / getDrawSpeed(living, pStack));
                attackExtras(pStack).putFloat(PULLING, 1);
            }
        }
    }

    @Override
    public void onUseTick(Level pLevel, LivingEntity pLivingEntity, ItemStack pStack, int pRemainingUseDuration) {
        super.onUseTick(pLevel, pLivingEntity, pStack, pRemainingUseDuration);
        pLivingEntity.setYBodyRot(pLivingEntity.getYRot());
    }

    public void shiftSkill(Level level, Player player) {
        CSEffectEntity.createInstance(player, null, CSVisualTypes.RAINFALL_VANISH.get(), calculateXLook(player) * 3, 1, calculateZLook(player) * 3);
        CSEffectEntity.createInstance(player, null, CSVisualTypes.RAINFALL_VANISH_CIRCLE.get(), 0, -1.5, 0);
        player.playSound(CSSoundEvents.VANISH.get());
        player.addEffect(CSWeaponUtil.nonVisiblePotionEffect(MobEffects.MOVEMENT_SPEED, 100, 3));
        player.addEffect(CSWeaponUtil.nonVisiblePotionEffect(MobEffects.INVISIBILITY, 100, 0));
        CSEntityCapabilityProvider.get(player).ifPresent(data -> data.setTrueInvisibility(100));
        if (level instanceof ServerLevel server) {
            for (Mob mob : StreamSupport.stream(server.getAllEntities().spliterator(), false).filter(e -> e instanceof Mob).map(Mob.class::cast).filter(m -> m.getTarget() == player).toList()) {
                mob.setTarget(null);
            }
        }
    }

    // Upstream's release() (called from a BowItem mixin) shot Multishot's extra arrows by hand; in 1.21
    // Multishot is data-driven and BowItem#shoot fires them itself (through customArrow), so it is gone.

    public void releaseUsingEffect(ItemStack pStack, Level pLevel, LivingEntity player, int pTimeLeft) {
        StackTags.Element elementData = attackController(pStack);
        int useDuration = getUseDuration(pStack, player) - pTimeLeft;
        double curPowerFromUse = getPowerForTime(player, pStack, useDuration);
        AnimationManager.playAnimation(pLevel, CSPlayerAnimations.CLEAR.get());
        elementData.putBoolean(ANIMATION_BEGUN_KEY, false);
        if (curPowerFromUse >= 1.0D) {
            if (curPowerFromUse == 1.0F) {
                CSEffectEntity.createInstance(player, null, CSVisualTypes.RAINFALL_SHOOT.get(), calculateXLook(player) * 2, 0.5 + (calculateYLook(player, 5) * 1), calculateZLook(player) * 2);
                player.setDeltaMovement(player.getDeltaMovement().subtract(calculateXLook(player) * 0.5, 0, calculateZLook(player) * 0.5));
            }
            int amount = 50;
            float expansionMultiplier = 0.5F;

            for (int e = 0; e < amount; e++) {
                RandomSource random = player.getRandom();
                double angle = random.nextDouble() * 2 * Math.PI;
                float offX = (float) Math.cos(angle) * expansionMultiplier;
                float offY = (-0.5f + random.nextFloat()) * expansionMultiplier;
                float offZ = (float) Math.sin(angle) * expansionMultiplier;

                ParticleUtil.sendParticles(pLevel, CSParticleTypes.RAINFALL_ENERGY_SMALL.get(), player.getX(), player.getY(), player.getZ(), 0, offX, offY, offZ);
            }
        }
        pLevel.playSound(null, player.getX(), player.getY(), player.getZ(), CSSoundEvents.LASER_SHOOT.get(), SoundSource.PLAYERS, (float) (0.7F * curPowerFromUse), (float) (1.0F / (pLevel.getRandom().nextFloat() * 0.4F + 1.2F) + curPowerFromUse * 0.5F));

    }

    @Override
    public void releaseUsing(ItemStack pStack, Level pLevel, LivingEntity pEntityLiving, int pTimeLeft) {
        this.releaseUsingEffect(pStack, pLevel, pEntityLiving, pTimeLeft);
        super.releaseUsing(pStack, pLevel, pEntityLiving, pTimeLeft);
    }

    @Override
    public AbstractArrow customArrow(AbstractArrow arrow, ItemStack projectileStack, ItemStack weaponStack) {
        RainfallArrow rainfallArrow = new RainfallArrow(arrow);

        rainfallArrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        rainfallArrow.setOrigin(arrow.getOwner().position());
        rainfallArrow.setPierceLevel((byte) 3);
        rainfallArrow.setImbueQuasar(true);
        rainfallArrow.setStrong(true);

        return rainfallArrow;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        Entity owner = entity.level().getEntity(attackExtras(stack).getInt("ownerRF"));
        if (entity.onGround() && owner != null && stack.getDamageValue() < stack.getMaxDamage() - 1) {
            entity.playSound(SoundEvents.ENDER_EYE_DEATH);
            if (!entity.level().isClientSide) {
                if (owner instanceof Player player) {
                    RainfallTurret turret = CSEntityTypes.RAINFALL_TURRET.get().create(entity.level());
                    turret.moveTo(entity.position());
                    turret.setOwner(player);
                    double healthAdd = turret.getMaxHealth() + (EnchantLevels.level(stack, Enchantments.UNBREAKING) * 50);
                    turret.getAttribute(Attributes.MAX_HEALTH).setBaseValue(healthAdd);
                    turret.setHealth(turret.getMaxHealth());
                    entity.level().addFreshEntity(turret);
                    turret.setBowStack(stack);
                    for (int i = 0; i < 16; i++) {
                        ParticleUtil.sendParticle(entity.level(), CSParticleTypes.RAINFALL_ENERGY_SMALL.get(),
                                entity.position().add(entity.level().random.nextGaussian() * 0.4, 0, entity.level().random.nextGaussian() * 0.4),
                                Vec3.ZERO.add(0, entity.level().random.nextDouble() * 0.65, 0));
                    }
                    entity.remove(Entity.RemovalReason.DISCARDED);
                }
            }
        }
        return super.onEntityItemUpdate(stack, entity);
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        attackExtras(stack).putInt("ownerRF", player.getId());
        return super.onDroppedByPlayer(stack, player);
    }

    private static final List<ResourceKey<Enchantment>> BOW_ENCHANTMENTS = List.of(Enchantments.POWER, Enchantments.PUNCH,
            Enchantments.FLAME, Enchantments.MULTISHOT, Enchantments.PIERCING, Enchantments.QUICK_CHARGE);

    /** Upstream's canApplyAtEnchantingTable: crossbow enchantments allowed, Piercing exclusive with Multishot and Quick Charge. */
    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        if (enchantment.is(Enchantments.MULTISHOT) || enchantment.is(Enchantments.QUICK_CHARGE)) {
            if (EnchantLevels.level(stack, Enchantments.PIERCING) > 0) return false;
        }
        if (enchantment.is(Enchantments.PIERCING)) {
            if (EnchantLevels.level(stack, Enchantments.MULTISHOT) > 0 || EnchantLevels.level(stack, Enchantments.QUICK_CHARGE) > 0) return false;
        }
        if (BOW_ENCHANTMENTS.stream().anyMatch(enchantment::is)) return true;
        return super.supportsEnchantment(stack, enchantment);
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        if (BOW_ENCHANTMENTS.stream().anyMatch(enchantment::is)) return supportsEnchantment(stack, enchantment);
        return super.isPrimaryItemFor(stack, enchantment);
    }

    public float getDrawSpeed(LivingEntity entity, ItemStack stack) {
        float piercingEnchLvl = EnchantLevels.level(stack, Enchantments.PIERCING);
        float quickEnchLvl = EnchantLevels.level(stack, Enchantments.QUICK_CHARGE);

        return (7.5F + (piercingEnchLvl * 10)) / ((quickEnchLvl + 1) * 0.6f);
    }

    public static float getPowerForTime(LivingEntity pEntityLiving, ItemStack stack, int pCharge) {
        float totalCharge = (float) pCharge / ((RainfallSerenityItem) CSItems.RAINFALL_SERENITY.get()).getDrawSpeed(pEntityLiving, stack);
        totalCharge = (totalCharge * totalCharge + totalCharge * 2.0F) / 3.0F;

        if (totalCharge > 1.0F) totalCharge = 1.0F;

        return totalCharge;
    }

    @Override
    public int getUseDuration(ItemStack pStack, LivingEntity entity) {
        return 72000;
    }

    public UseAnim getUseAnimation(ItemStack pStack) {
        return UseAnim.NONE;
    }
}
