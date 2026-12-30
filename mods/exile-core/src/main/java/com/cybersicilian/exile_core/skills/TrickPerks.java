package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Tricks of odd trades (#2421):
 * <ul>
 *   <li><b>Husbandry's Gentle Touch</b>: crouch and touch an animal with an empty hand and it follows you, no lead,
 *       until you touch it again (or five minutes pass).</li>
 *   <li><b>Hats' Boomerang Brim</b>: crouch and use a hat in your hand to throw it; it knocks whatever it hits for one
 *       heart and comes back to you.</li>
 *   <li><b>Pyrotechnics' Finale</b>: thirty rockets of yours within a minute, at night, and every hostile within 48
 *       blocks flees the show.</li>
 *   <li><b>Vandalism's Tip Over</b>: crouch and use an empty hand on a bookshelf, barrel or crate and it topples onto
 *       the foe behind it: four harm, pinned three seconds. The piece breaks as it falls.</li>
 * </ul>
 */
public final class TrickPerks {
    public static final String GENTLE = "husbandry.gentle_touch", BRIM = "hats.boomerang_brim", FINALE = "pyrotechnics.finale",
            TIP_OVER = "vandalism.tip_over";
    static final int LED = 6000, SHOW = 1200, ROCKETS = 30, PINNED = 60;
    static final double FLEE = 48;
    static final float BRIM_HARM = 2F, TIP_HARM = 4F;
    private static final String BRIM_TAG = "exile_brim";
    static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> PACK_CRATES =
            BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core", "pack_wood_crates")),
            FRUIT_CRATES = BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core", "fruit_wood_crates"));

    private record Lead(ServerPlayer by, long until) {}
    private static final Map<Animal, Lead> LED_BY = new WeakHashMap<>();
    /** Finale: each player's rocket times in the last minute. */
    private record Show(UUID character, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level,
                        BlockPos origin, Deque<Long> times) {}
    private static final Map<ServerPlayer, Show> SHOWS = new java.util.WeakHashMap<>();

    private TrickPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TrickPerks::onTouch);
        NeoForge.EVENT_BUS.addListener(TrickPerks::onServerTick);
        NeoForge.EVENT_BUS.addListener(TrickPerks::onUseItem);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, TrickPerks::onImpact);

        NeoForge.EVENT_BUS.addListener(TrickPerks::onUseBlock);
    }

    private static void onTouch(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !p.isShiftKeyDown() || !e.getItemStack().isEmpty() || !(e.getTarget() instanceof Animal a)
                || !NicheActs.real(p) || !ExileSkills.has(p,GENTLE) || !StockHandling.free(p,a)) return;
        Lead was = LED_BY.get(a);
        if (was != null && was.by() != p) return;
        if (was == null) {
            LED_BY.values().removeIf(old -> old.by() == p);
            LED_BY.put(a,new Lead(p,p.level().getGameTime()+LED));
        }
        else {
            LED_BY.remove(a);
            a.getNavigation().stop();
        }
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        if (LED_BY.isEmpty() || e.getServer().getTickCount() % 10 != 0) return;
        for (Iterator<Map.Entry<Animal, Lead>> it = LED_BY.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Animal, Lead> l = it.next();
            Animal a = l.getKey();
            ServerPlayer by = l.getValue().by();
            if (!a.isAlive() || by.isRemoved() || a.level() != by.level() || a.level().getGameTime() > l.getValue().until() || a.isLeashed()) {
                it.remove();
                continue;
            }
            double d = a.distanceToSqr(by);
            if (d > 24 * 24 || !StockHandling.free(by,a) || !ExileSkills.has(by,GENTLE)) it.remove();
            else if (d > 9) a.getNavigation().moveTo(by, 1.2);
        }
    }

    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        ItemStack hat = e.getItemStack();
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !OddJobsWaveFourPerks.isHat(hat)
                || hat.isEmpty() || !NicheActs.real(p) || !ExileSkills.has(p, BRIM)) return;
        Snowball thrown = new Snowball(p.level(), p);
        thrown.setItem(hat.copyWithCount(1));
        thrown.getPersistentData().putUUID(BRIM_TAG,com.cybersicilian.exile_core.character.Characters.id(p));
        thrown.addTag(BRIM_TAG);
        thrown.shootFromRotation(p, p.getXRot(), p.getYRot(), 0F, 1.3F, 0.5F);
        if (!p.level().addFreshEntity(thrown)) return;
        hat.shrink(1);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    static ServerPlayer thrower(Snowball s) {
        if (!(s.getOwner() instanceof ServerPlayer p) || !p.isAlive() || p.level() != s.level()) return null;
        var tag = s.getPersistentData();
        if (!tag.hasUUID(BRIM_TAG) || !com.cybersicilian.exile_core.character.Characters.is(p,tag.getUUID(BRIM_TAG))) return null;
        return p;
    }

    /** The brim strikes, then flies home: the hat lands at its thrower's feet. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball s) || !s.getTags().contains(BRIM_TAG) || s.level().isClientSide()) return;
        s.removeTag(BRIM_TAG);
        if (e.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity struck && s.getOwner() != struck) {
            struck.hurt(s.damageSources().thrown(s, s.getOwner()), BRIM_HARM);
        }
        ItemStack hat = s.getItem().copy();
        ServerPlayer home = thrower(s);
        Vec3 at = home != null ? home.position() : s.position();
        ItemEntity back = new ItemEntity(s.level(), at.x, at.y + 0.5, at.z, hat);
        if (home != null) back.setTarget(home.getUUID());
        back.setNoPickUpDelay();
        if (!s.level().addFreshEntity(back) && home != null) home.getInventory().placeItemBackInInventory(hat);
    }

    /** Count a single local show for this character, excluding boosts, bolts and unloaded rockets. */
    static boolean finale(ServerPlayer p, FireworkRocketEntity rocket) {
        if (!LocalSky.isNightAt(p.level(), rocket.blockPosition()) || !ExileSkills.has(p, FINALE)) return false;
        long now = p.level().getGameTime();
        var who = com.cybersicilian.exile_core.character.Characters.id(p);
        var last = SHOWS.get(p);
        if (last == null || !who.equals(last.character) || last.level != p.level().dimension()
                || !last.origin.closerThan(p.blockPosition(), FLEE)) {
            last = new Show(who,p.level().dimension(),p.blockPosition(),new ArrayDeque<>());
            SHOWS.put(p,last);
        }
        var show = last.times;
        show.addLast(now);
        while (!show.isEmpty() && now - show.peekFirst() > SHOW) show.removeFirst();
        if (show.size() < ROCKETS) return false;
        show.clear();
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(FLEE),
                m -> m instanceof Enemy && m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES))) {
            m.setTarget(null);
            if (m instanceof PathfinderMob runner) {
                Vec3 away = DefaultRandomPos.getPosAway(runner, 24, 7, rocket.position());
                if (away != null) m.getNavigation().moveTo(away.x, away.y, away.z, 1.4);
            }
        }
        return true;
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !p.getMainHandItem().isEmpty() || !NicheActs.real(p) || !ExileSkills.has(p, TIP_OVER)) return;
        BlockPos pos = e.getPos();
        BlockState s = p.level().getBlockState(pos);
        boolean tippable = s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF) || s.is(Tags.Blocks.BARRELS) || s.is(Tags.Blocks.BOOKSHELVES)
                || s.is(PACK_CRATES) || s.is(FRUIT_CRATES);
        if (!tippable) return;
        Vec3 away = Vec3.atCenterOf(pos).subtract(p.position()).multiply(1, 0, 1).normalize();
        Vec3 fall = Vec3.atCenterOf(pos).add(away.scale(1.5));
        LivingEntity foe = p.level().getEntitiesOfClass(LivingEntity.class, new AABB(fall, fall).inflate(1.2, 1.5, 1.2),
                o -> o != p && o.isAlive() && o instanceof Enemy).stream().findFirst().orElse(null);
        if (foe == null) return;
        p.level().destroyBlock(pos, true, p);
        foe.hurt(p.damageSources().playerAttack(p), TIP_HARM);
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PINNED, 9), p);
        p.level().playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1F, 0.6F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
