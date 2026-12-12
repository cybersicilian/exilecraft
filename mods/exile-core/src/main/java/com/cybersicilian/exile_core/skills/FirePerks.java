package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks for a player on fire (#2421, #1821): Emberskin's Pat It Out (crouch and pat the flames down), Flare (whoever
 * strikes you while you burn catches), and Hot Hands (take a lit log/charcoal off a campfire or touch hot blocks
 * bare-handed without burning); Clumsiness's Stop, Drop and Roll (crawl on the ground and the fire is out at once);
 * and Improvised Armour's Full Bucket (a water bucket worn on the head tips over you). Firemaking's Fire Walk is data
 * only: two harm rows on its node.
 */
public final class FirePerks {
    public static final String PAT_IT_OUT = "emberskin.pat_it_out", FLARE = "emberskin.flare",
            HOT_HANDS = "emberskin.hot_hands",
            STOP_DROP_AND_ROLL = "clumsiness.stop_drop_and_roll", FULL_BUCKET = "improvised_armour.full_bucket";
    /** Pat It Out: each crouched tick takes this many more ticks off the fire (8 s of fire is out in about a second). */
    static final int PAT = 6, PAT_SOUND_EVERY = 8;
    /** Flare: how long a striker burns. */
    static final int FLARE_SECONDS = 4;

    private FirePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FirePerks::onTick);
        NeoForge.EVENT_BUS.addListener(FirePerks::onHurt);
        NeoForge.EVENT_BUS.addListener(FirePerks::onHotFloor);
        NeoForge.EVENT_BUS.addListener(FirePerks::onUseHot);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isOnFire() || p.isInLava() || !NicheActs.real(p)) return;
        if (p.getItemBySlot(EquipmentSlot.HEAD).is(Items.WATER_BUCKET) && ExileSkills.has(p, FULL_BUCKET)) {
            // Improvised Armour's Full Bucket: the bucket worn on your head tips over you, and is empty after.
            p.clearFire();
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.BUCKET));
            p.level().playSound(null, p.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1.0F, 1.0F);
            p.level().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.2F);
        } else if (p.getPose() == Pose.SWIMMING && !p.isInWater() && p.onGround() && ExileSkills.has(p, STOP_DROP_AND_ROLL)) {
            p.clearFire();
            p.level().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.3F);
        } else if (p.isCrouching() && ExileSkills.has(p, PAT_IT_OUT)) {
            p.setRemainingFireTicks(Math.max(0, p.getRemainingFireTicks() - PAT));
            if (p.tickCount % PAT_SOUND_EVERY == 0) {
                p.level().playSound(null, p.blockPosition(), SoundEvents.WOOL_HIT, SoundSource.PLAYERS, 0.7F, 0.8F);
            }
            if (p.getRemainingFireTicks() == 0) {
                p.level().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.5F);
            }
        }
    }

    /** Flare: a blow struck in hand (not a shot) on a burning player sets the striker alight. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isOnFire() || e.getNewDamage() <= 0) return;
        if (!(e.getSource().getDirectEntity() instanceof LivingEntity striker) || striker == p || striker.fireImmune()
                || !NicheActs.real(p) || !ExileSkills.has(p, FLARE)) return;
        striker.igniteForSeconds(FLARE_SECONDS);
    }

    /** Hot Hands: touching hot blocks (magma) bare-handed does not burn you. */
    private static void onHotFloor(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (e.getSource().is(DamageTypes.HOT_FLOOR) && p.getMainHandItem().isEmpty() && ExileSkills.has(p, HOT_HANDS)) {
            e.setCanceled(true);
        }
    }

    /** Hot Hands: right-click a lit campfire bare-handed to lift a charred log off cleanly without extinguishing tools. */
    private static void onUseHot(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !p.getMainHandItem().isEmpty() || !NicheActs.real(p) || !ExileSkills.has(p, HOT_HANDS)) return;
        BlockPos pos = e.getPos();
        BlockState state = p.level().getBlockState(pos);
        if (!state.is(BlockTags.CAMPFIRES) || !state.hasProperty(CampfireBlock.LIT) || !state.getValue(CampfireBlock.LIT)) return;
        p.level().setBlock(pos, state.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
        ItemStack ember = new ItemStack(Items.CHARCOAL);
        if (!p.getInventory().add(ember)) p.drop(ember, false);
        p.level().playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.1F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
