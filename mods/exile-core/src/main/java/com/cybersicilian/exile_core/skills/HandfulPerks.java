package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Perks done with a handful of something (#2421):
 * <ul>
 *   <li><b>Bartering's Bulk Deal</b>: offer a piglin a stack of gold (two or more) and it barters it all at once.</li>
 *   <li><b>Bartering's Gold Standard</b>: a piglin takes a coin as it would gold: one bead, one barter.</li>
 *   <li><b>Bird Feeding's Molt</b>: a bird you feed always drops a feather, at your feet.</li>
 *   <li><b>Throwing's Dirty Fighting</b>: use a handful of sand or ash at a foe within 4 blocks to blind it (a mob
 *       loses its mark and stumbles) for three seconds.</li>
 *   <li><b>Burglary's Window Work</b>: break a glass pane with an empty hand and it lifts out whole, and quietly.</li>
 * </ul>
 */
public final class HandfulPerks {
    public static final String BULK_DEAL = "bartering.bulk_deal", GOLD_STANDARD = "bartering.gold_standard", MOLT = "bird_feeding.molt",
            DIRTY_FIGHTING = "throwing.dirty_fighting", WINDOW_WORK = "burglary.window_work";
    static final double THROW_REACH = 4, THROW_CONE = 0.9;
    static final int BLIND = 60, THROW_EVERY = 20;

    private HandfulPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, HandfulPerks::onTouch);
        NeoForge.EVENT_BUS.addListener(HandfulPerks::onUseItem);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, HandfulPerks::onBreak);
    }

    /** Molt, from Bird Feeding's own hook ({@code OddJobs.fedBird}). */
    public static void fedBird(ServerPlayer p, Entity bird) {
        if (!ExileSkills.has(p, MOLT) || !NicheActs.real(p)) return;
        ItemStack feather = new ItemStack(Items.FEATHER);
        if (bird instanceof net.minecraft.world.entity.Mob source) FeatWild.feather(source, feather);
        p.spawnAtLocation(feather);
    }

    private static boolean coin(ItemStack s) {
        for (Purse.Kind k : Purse.Kind.values()) if (s.is(k.tag)) return true;
        return false;
    }

    /** Bulk Deal and Gold Standard. */
    private static void onTouch(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof Piglin piglin) || piglin.isBaby() || !piglin.isAlive()
                || !NicheActs.real(p)) return;
        ItemStack held = p.getItemInHand(e.getHand());
        int trades;
        if (coin(held) && ExileSkills.has(p, GOLD_STANDARD)) {
            trades = ExileSkills.has(p, BULK_DEAL) ? held.getCount() : 1;
        } else if (held.is(Items.GOLD_INGOT) && held.getCount() > 1 && ExileSkills.has(p, BULK_DEAL)) {
            trades = held.getCount();
        } else {
            return;
        }
        if (piglin.getTarget() == p) return;   // an angry piglin trades nothing
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        ServerLevel level = p.serverLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.PIGLIN_BARTERING);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, piglin).create(LootContextParamSets.PIGLIN_BARTER);
        Vec3 to = p.position().add(0, 1, 0);
        for (int i = 0; i < trades; i++) {
            List<ItemStack> got = table.getRandomItems(params);
            for (ItemStack s : got) BehaviorUtils.throwItem(piglin, s, to);
        }
        if (!p.getAbilities().instabuild) held.shrink(trades);
        com.cybersicilian.exile_core.event.NicheMakes.bartered(p, piglin);
        level.playSound(null, piglin.blockPosition(), SoundEvents.PIGLIN_ADMIRING_ITEM, SoundSource.NEUTRAL, 1F, 1F);
    }

    private static boolean grit(ItemStack s) {
        if (s.is(ItemTags.SAND)) return true;
        String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return path.equals("ash") || path.endsWith("_ash") && !path.contains("block");
    }

    /** Dirty Fighting. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !grit(e.getItemStack()) || !ExileSkills.has(p, DIRTY_FIGHTING) || !NicheActs.real(p)) return;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity foe = null;
        for (LivingEntity o : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(THROW_REACH), o -> o != p && o.isAlive())) {
            Vec3 to = o.getEyePosition().subtract(eye);
            if (to.length() > THROW_REACH || to.normalize().dot(look) < THROW_CONE || !p.hasLineOfSight(o)) continue;
            if (foe == null || o.distanceToSqr(p) < foe.distanceToSqr(p)) foe = o;
        }
        if (foe == null || !NicheActs.rationed(p, "dirty_fighting", THROW_EVERY)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        foe.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND, 0), p);
        if (foe instanceof Mob m && !m.getType().is(Tags.EntityTypes.BOSSES)) {
            m.setTarget(null);
            m.getNavigation().stop();
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BLIND, 1), p);
        }
        var block = e.getItemStack().getItem() instanceof BlockItem b ? b.getBlock().defaultBlockState() : Blocks.SAND.defaultBlockState();
        p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, block), foe.getX(), foe.getEyeY(), foe.getZ(), 20, 0.3, 0.2, 0.3, 0);
        p.level().playSound(null, foe.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1F, 1.2F);
        if (!p.getAbilities().instabuild) e.getItemStack().shrink(1);
    }

    /** Window Work: the pane comes out whole, and nothing else hears it go. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer p) || !e.getState().is(Tags.Blocks.GLASS_PANES) || !p.getMainHandItem().isEmpty()
                || p.getAbilities().instabuild || !ExileSkills.has(p, WINDOW_WORK) || !NicheActs.real(p)) return;
        BlockPos at = e.getPos();
        ItemStack pane = new ItemStack(e.getState().getBlock().asItem());
        e.setCanceled(true);
        p.level().removeBlock(at, false);
        if (!pane.isEmpty() && !p.getInventory().add(pane)) p.drop(pane, false);
    }
}
