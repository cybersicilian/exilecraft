package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.alchemy.SplashMarks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Small handy verbs (#2421):
 * <ul>
 *   <li><b>Eating's Pie Face</b>: crouch and use a pie to throw it; whoever it hits is blinded and slowed for three
 *       seconds.</li>
 *   <li><b>Firemaking's Tame the Blaze</b>: hold an open flame in a temporary firebreak without dousing it.</li>
 *   <li><b>Deep Breaths' Blow It Back</b>: crouch and use an empty hand at nothing while you stand in a cloud (smoke,
 *       a lingering brew, gas) and you blow it five blocks the way you face.</li>
 *   <li><b>Artisan's Mend in Passing</b>: finishing a piece at a station mends the tool in your hand by a
 *       hundredth of its wear.</li>
 * </ul>
 */
public final class HandyPerks {
    public static final String PIE_FACE = "eating.pie_face", TAME_BLAZE = "firemaking.tame_the_blaze",
            BLOW_BACK = "deep_breaths.blow_it_back", MEND = "artisan.mend_in_passing";
    static final int PIED = 60, BLOW_EVERY = 40;
    static final double BLOW = 5;
    private static final String PIE_TAG = "exile_pie";

    private HandyPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HandyPerks::onUseItem);
        NeoForge.EVENT_BUS.addListener(HandyPerks::onImpact);
        NeoForge.EVENT_BUS.addListener(HandyPerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(HandyPerks::onCrafted);
    }

    private static boolean pie(ItemStack s) {
        String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return path.equals("pie") || path.endsWith("_pie") || path.endsWith("_pie_slice") || path.endsWith("_slice_of_pie");
    }

    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !pie(e.getItemStack()) || !NicheActs.real(p)
                || !ExileSkills.has(p, PIE_FACE)) return;
        Snowball thrown = new Snowball(p.level(), p);
        thrown.setItem(e.getItemStack().copyWithCount(1));
        thrown.addTag(PIE_TAG);
        thrown.shootFromRotation(p, p.getXRot(), p.getYRot(), 0F, 1.2F, 1F);
        if (!p.level().addFreshEntity(thrown)) return;
        if (!p.getAbilities().instabuild) e.getItemStack().shrink(1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6F, 0.6F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball s) || !s.getTags().contains(PIE_TAG) || !(e.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity face)) return;
        face.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, PIED, 0), s.getOwner());
        face.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PIED, 1), s.getOwner());
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !p.getMainHandItem().isEmpty() || !NicheActs.real(p) || !ExileSkills.has(p, TAME_BLAZE)) return;
        var level = p.serverLevel();
        var at = e.getPos();
        if (!level.getBlockState(at).is(Blocks.FIRE) && e.getFace()!=null) at=at.relative(e.getFace());
        if (!tame(p,at)) return;
        level.playSound(null,at,SoundEvents.FIRE_EXTINGUISH,SoundSource.PLAYERS,0.8F,1F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Vanilla fire can leap four blocks above its source. Keep the flame, protect that whole box. */
    static boolean tame(ServerPlayer p,BlockPos fire) {
        var level = p.serverLevel();
        if (!level.getBlockState(fire).is(Blocks.FIRE) || !BuilderPlans.mayEdit(p,fire)
                || SplashMarks.in(level,SplashMarks.Kind.FIREPROOF,fire)) return false;
        SplashMarks.add(level,SplashMarks.Kind.FIREPROOF,fire,4,20*60);
        com.cybersicilian.exile_core.cue.Cue.mark(p,fire);
        return true;
    }

    /** Blow It Back, from the empty-handed crouch-use relay ({@code StrikeVerbs}). */
    public static void blow(ServerPlayer p) {
        if (!p.isAlive() || !ExileSkills.has(p, BLOW_BACK) || !NicheActs.real(p)) return;
        var eye = p.getEyePosition();
        var gaze = p.getLookAngle();
        var target = p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(BLOW),
                foe -> MishapPerks.hostile(p,foe) && p.distanceToSqr(foe)<=BLOW*BLOW && TrackPerks.clearPath(p,foe)
                        && foe.getBoundingBox().inflate(.45).clip(eye,eye.add(gaze.scale(BLOW))).isPresent())
                .stream().min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (target == null) return;
        boolean blew = false;
        for (AreaEffectCloud c : p.level().getEntitiesOfClass(AreaEffectCloud.class, p.getBoundingBox().inflate(8),
                c -> c.distanceToSqr(p) <= c.getRadius() * c.getRadius())) {
            if (!blew && !NicheActs.rationed(p, "blow_it_back", BLOW_EVERY)) return;
            blew = true;
            c.setPos(target.position());
        }
        if (blew) p.level().playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    private static void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || p.containerMenu == p.inventoryMenu || e.getCrafting().isEmpty() || !ExileSkills.has(p, MEND)) return;
        ItemStack tool = p.getMainHandItem();
        if (!tool.isDamageableItem() || !tool.isDamaged()) return;
        tool.setDamageValue(Math.max(0, tool.getDamageValue() - Math.max(1, tool.getMaxDamage() / 100)));
    }
}
