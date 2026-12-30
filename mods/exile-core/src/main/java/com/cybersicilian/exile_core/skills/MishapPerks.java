package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks for when things go wrong (#2421, #1821), each on one event:
 * <ul>
 *   <li><b>Falling's Soft Target</b>: land on a creature and it takes the fall's damage instead of you.</li>
 *   <li><b>Falling's Spring Heels</b>: land on a bed, hay bale, wool or slime and bounce {@link #SPRING} of the way
 *       back up, unhurt (crouch to land without the bounce).</li>
 *   <li><b>Bomb Squad's Hit the Deck</b>: crouching when a blast goes off halves its knockback and its damage.</li>
 *   <li><b>Cursed's Bad Luck Charm</b>: take a blow with your main hand free to disarm the attacker. Bosses keep their gear.</li>
 *   <li><b>Getting Ambushed's Back to the Wall</b>: with a solid block at your back, a blow from behind doesn't land.</li>
 *   <li><b>Getting Ambushed's Counter-Ambush</b>: struck from behind, your next melee blow within {@link #COUNTER}
 *       ticks is a critical.</li>
 *   <li><b>Getting Ambushed's Jumpy</b>: a hostile within {@link #JUMPY_REACH} blocks that you can't see rustles, heard from
 *       where it is (you alone hear it).</li>
 *   <li><b>Falling's Comet</b>: a fall of {@link #COMET_FALL} blocks or more with both hands empty hurts you nothing and
 *       throws the creatures around the landing clear.</li>
 *   <li><b>Cursed's Thirteen</b>: every thirteenth blow a creature lands on you, it takes instead.</li>
 *   <li><b>Clumsiness's Fumble</b> ({@code clumsiness.fumble}): a tool you toss/fumble flies straight at the creature
 *       in front of you, dealing impact damage and knockback.</li>
 *   <li><b>Clumsiness's Chain of Events</b> ({@code clumsiness.chain_of_events}): a mishap knocks enemies back in sequence
 *       along a ten-block line. A gap in the line stops the cascade.</li>
 * </ul>
 */
public final class MishapPerks {
    public static final String SOFT_TARGET = "falling.soft_target", SPRING_HEELS = "falling.spring_heels",
            HIT_THE_DECK = "bomb_squad.hit_the_deck", BAD_LUCK_CHARM = "cursed.bad_luck_charm",
            BACK_TO_THE_WALL = "getting_ambushed.back_to_the_wall", COUNTER_AMBUSH = "getting_ambushed.counter_ambush",
            JUMPY = "getting_ambushed.jumpy", COMET = "falling.comet", THIRTEEN = "cursed.thirteen",
            CLUMSY_FUMBLE = "clumsiness.fumble", CHAIN_OF_EVENTS = "clumsiness.chain_of_events";
    /** Falls shorter than this many blocks hurt nobody, so they pass nothing on and bounce no one. */
    static final float SAFE_FALL = 3.0F;
    /** Spring Heels: the share of the fall's height the bounce gives back. */
    static final double SPRING = 0.8;
    /** Vanilla's gravity on a living body, blocks per tick squared. */
    static final double GRAVITY = 0.08;
    /** Hit the Deck: what a crouched body still takes of a blast. */
    static final float DECK = 0.5F;
    /** Bad Luck Charm: the chance a hit knocks the weapon from the striker's hand. */
    private static final int DISARM_GAP = 600;
    /** Back to the Wall: how far behind (in the look's opposite direction) a blow counts as from behind. */
    static final double BEHIND = -0.3;
    /** Counter-Ambush: ticks after a blow from behind that your own blow is a critical. */
    static final int COUNTER = 20;
    /** Jumpy: how near an unseen hostile rustles, and how often (ticks) the player listens. */
    static final double JUMPY_REACH = 6;
    static final int JUMPY_EVERY = 40;
    /** Comet: the fall it takes, and how far and hard the landing throws creatures, and what it does to them. */
    static final float COMET_FALL = 30.0F, COMET_PUSH = 1.5F, COMET_HURT = 6.0F;
    static final double COMET_REACH = 4, FUMBLE_REACH = 10;
    static final float FUMBLE_DAMAGE = 5.0F;
    static final int CHAIN_STEPS = 10, CHAIN_EVERY = 60;
    /** Thirteen: the count of creature blows, in the player's saved data. */
    static final String BLOWS = "exile_cursed_blows";
    private static final String COUNTER_READY = "counterAmbush";

    private MishapPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MishapPerks::onFall);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onBlastPush);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onHurt);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onCrit);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onTick);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onToss);
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getDistance() <= SAFE_FALL || !NicheActs.real(p)) return;
        if (!p.isCrouching() && springy(p) && ExileSkills.has(p, SPRING_HEELS)) {
            double rise = Math.sqrt(2 * GRAVITY * e.getDistance() * SPRING);
            p.setDeltaMovement(p.getDeltaMovement().x, rise, p.getDeltaMovement().z);
            p.hurtMarked = true;
            p.level().playSound(null, p.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.8F, 1.1F);
            e.setCanceled(true);
            return;
        }
        if (e.getDistance() >= COMET_FALL && p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()
                && ExileSkills.has(p, COMET)) {
            comet(p);
            e.setCanceled(true);
            return;
        }
        if (!ExileSkills.has(p, SOFT_TARGET)) return;
        var under = p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().expandTowards(0,-0.6,0),
                m -> m.getY()<p.getY() && foe(p,m)).stream()
                .min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        float damage = (e.getDistance() - SAFE_FALL) * e.getDamageMultiplier();
        if (under!=null && damage>0 && under.hurt(p.damageSources().playerAttack(p),damage)) e.setCanceled(true);
    }

    /** A shallow nine-block impact bowl in exposed terrain, using normal player breaking and claim checks. */
    private static void crater(ServerPlayer p) {
        var level = p.serverLevel();
        var center = p.getOnPos();
        for (int x=-1;x<=1;x++) for (int z=-1;z<=1;z++) {
            var pos = center.offset(x,0,z);
            if (!PerkAction.allowed(p,pos) || !level.isEmptyBlock(pos.above())
                    || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,pos,p)) continue;
            var state = level.getBlockState(pos);
            if (state.hasBlockEntity() || !state.getFluidState().isEmpty()
                    || !(state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)
                        || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER))) continue;
            if (!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)) continue;
            p.gameMode.destroyBlock(pos);
        }
    }

    /** Comet's landing throws foes away, leaving allies and bystanders in place. */
    private static void comet(ServerPlayer p) {
        crater(p);
        for (Mob le : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(COMET_REACH),
                m -> foe(p,m) && p.distanceToSqr(m)<=COMET_REACH*COMET_REACH)) {
            le.knockback(COMET_PUSH, p.getX() - le.getX(), p.getZ() - le.getZ());
            le.hurtMarked = true;
            le.hurt(p.damageSources().playerAttack(p), COMET_HURT);
        }
        if (p.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY(), p.getZ(), 3, 1.0, 0.2, 1.0, 0);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** Spring Heels' landing blocks: a bed, hay, wool or slime at the feet or just under them. */
    private static boolean springy(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        return springy(p.level().getBlockState(at)) || springy(p.level().getBlockState(at.below()));
    }

    private static boolean springy(BlockState s) {
        return s.is(BlockTags.BEDS) || s.is(BlockTags.WOOL) || s.is(Blocks.HAY_BLOCK) || s.is(Blocks.SLIME_BLOCK);
    }

    /** Hit the Deck: a crouched body is pushed half as far by a blast. */
    private static void onBlastPush(ExplosionKnockbackEvent e) {
        if (e.getAffectedEntity() instanceof ServerPlayer p && p.isCrouching() && ExileSkills.has(p, HIT_THE_DECK))
            e.setKnockbackVelocity(e.getKnockbackVelocity().scale(DECK));
    }

    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        DamageSource source = e.getSource();
        if (source.is(DamageTypeTags.IS_EXPLOSION) && p.isCrouching() && ExileSkills.has(p, HIT_THE_DECK)) {
            e.setAmount(e.getAmount() * DECK);
        }
        Entity from = source.getDirectEntity() != null ? source.getDirectEntity() : source.getEntity();
        if (from != null && from != p && fromBehind(p, from) && wallAtBack(p) && ExileSkills.has(p, BACK_TO_THE_WALL)) {
            e.setCanceled(true);
            return;
        }
        if (e.getAmount()<=0 || e.isCanceled() || !counts(p,source) || PerkAction.state(p).getInt(BLOWS)<12) return;
        PerkAction.state(p).putInt(BLOWS,0);
        e.setCanceled(true);
        source.getEntity().hurt(p.damageSources().thorns(p), e.getAmount());
        p.level().playSound(null,p.blockPosition(),SoundEvents.WITCH_CELEBRATE,SoundSource.PLAYERS,.6F,1.3F);
    }

    private static boolean counts(ServerPlayer p,DamageSource source) {
        return source.getEntity() instanceof LivingEntity striker && striker!=p
                && !source.is(net.minecraft.world.damagesource.DamageTypes.THORNS)
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && ExileSkills.has(p,THIRTEEN);
    }

    /** Counter-Ambush: a melee blow soon after one from behind is a critical. */
    private static void onCrit(CriticalHitEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ExileSkills.has(p, COUNTER_AMBUSH)
                || !PerkAction.active(p, COUNTER_READY)) return;
        PerkAction.state(p).remove(COUNTER_READY);
        if (e.isCriticalHit()) return;
        e.setCriticalHit(true);
        e.setDamageMultiplier(Math.max(e.getDamageMultiplier(), 1.5F));
    }

    /** Jumpy: an unseen hostile near you rustles where it stands; only you hear it. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % JUMPY_EVERY != 0 || !NicheActs.real(p)
                || !ExileSkills.has(p, JUMPY)) return;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(JUMPY_REACH),
                m -> m instanceof Enemy && m.isAlive() && m.distanceToSqr(p) <= JUMPY_REACH * JUMPY_REACH
                        && (fromBehind(p, m) || !p.hasLineOfSight(m)))) {
            p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.AZALEA_LEAVES_STEP),
                    SoundSource.HOSTILE, m.getX(), m.getY(), m.getZ(), 0.8F, 0.8F, p.getRandom().nextLong()));
        }
    }

    /** Whether {@code from} is behind the player's facing, on the level. */
    private static boolean fromBehind(ServerPlayer p, Entity from) {
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 to = new Vec3(from.getX() - p.getX(), 0, from.getZ() - p.getZ());
        return to.lengthSqr() > 1.0E-4 && look.dot(to.normalize()) < BEHIND;
    }

    /** A solid block right behind the player at waist height. */
    private static boolean wallAtBack(ServerPlayer p) {
        Vec3 back = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(Vec3.directionFromRotation(0, p.getYRot()).scale(0.8));
        BlockPos at = BlockPos.containing(back);
        return p.level().getBlockState(at).isCollisionShapeFullBlock(p.level(), at);
    }

    /** Bad Luck Charm and Clumsiness's Chain of Events. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0 || !NicheActs.real(p)) return;
        Entity from = e.getSource().getDirectEntity() != null ? e.getSource().getDirectEntity() : e.getSource().getEntity();
        if (from != null && from != p && e.getSource().getEntity() instanceof LivingEntity
                && fromBehind(p, from) && ExileSkills.has(p, COUNTER_AMBUSH))
            PerkAction.start(p, COUNTER_READY, COUNTER);
        if (counts(p,e.getSource())) {
            var d=PerkAction.state(p);
            int blows=Math.min(12,d.getInt(BLOWS)+1);
            d.putInt(BLOWS,blows);
            if (blows==12) {
                PerkAction.sound(p,SoundEvents.WITCH_AMBIENT,1.7f);
                p.displayClientMessage(net.minecraft.network.chat.Component.literal("12 / 13 · Next hit rebounds"),true);
            }
        }
        if (isMishap(e.getSource(), p) && ExileSkills.has(p, CHAIN_OF_EVENTS)
                && !PerkAction.active(p,"chainOfEvents") && chainOfEvents(p) > 0)
            PerkAction.start(p, "chainOfEvents", CHAIN_EVERY);
        if (!(e.getSource().getDirectEntity() instanceof Mob m) || m.getType().is(Tags.EntityTypes.BOSSES)) return;
        ItemStack weapon = m.getMainHandItem();
        if (weapon.isEmpty() || !p.getMainHandItem().isEmpty() || !ExileSkills.has(p, BAD_LUCK_CHARM)
                || !foe(p,m) || PerkAction.active(p,"disarmGap") || m.spawnAtLocation(weapon.copy())==null) return;
        PerkAction.start(p,"disarmGap",DISARM_GAP);
        m.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        p.level().playSound(null, m.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.HOSTILE, 0.7F, 1.4F);
    }

    /** Clumsiness's Fumble: a tool or weapon you toss flies straight at whatever stands in front of you. */
    private static void onToss(ItemTossEvent e) {
        if (e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, CLUMSY_FUMBLE)) return;
        ItemEntity dropped = e.getEntity();
        ItemStack stack = dropped.getItem();
        if (stack.isEmpty() || !stack.isDamageableItem()) return;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity mark = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity le : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(FUMBLE_REACH),
                le -> le instanceof Mob m && foe(p, m))) {
            Vec3 to = le.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > 0.1 && dist <= FUMBLE_REACH && look.dot(to.normalize()) >= 0.85 && dist < bestDist) {
                bestDist = dist;
                mark = le;
            }
        }
        if (mark == null) return;
        Vec3 dir = mark.getBoundingBox().getCenter().subtract(eye).normalize();
        dropped.setDeltaMovement(dir.scale(1.15));
        dropped.setPickUpDelay(20);
        mark.hurt(p.damageSources().thrown(dropped, p), FUMBLE_DAMAGE);
        mark.knockback(0.55, -dir.x, -dir.z);
        p.level().playSound(null, mark.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    /** A personal accident must have cost health. Hunger, ordinary attacks and a bystander's damage do not count. */
    static boolean isMishap(DamageSource src, ServerPlayer p) {
        return src.getEntity() == p || src.is(DamageTypeTags.IS_FALL) || src.is(DamageTypeTags.IS_FIRE)
                || src.is(DamageTypeTags.IS_EXPLOSION) || src.is(DamageTypeTags.IS_LIGHTNING);
    }

    static boolean foe(ServerPlayer p, Mob m) {
        return hostile(p,m) && p.hasLineOfSight(m);
    }

    public static boolean hostile(ServerPlayer p, Mob m) {
        return m.isAlive() && (m instanceof Enemy || m.getTarget() == p) && !m.isAlliedTo(p)
                && !m.getType().is(Tags.EntityTypes.BOSSES)
                && !(m instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerUUID() != null);
    }

    /** Closest first, one turnover per enemy. Hazard rewards never light a stranger's explosives. */
    static int chainOfEvents(ServerPlayer p) {
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot()).normalize();
        var line = PerkAction.near(p, Mob.class, CHAIN_STEPS).stream().filter(m -> {
            Vec3 offset = m.position().subtract(p.position());
            double along = offset.dot(forward);
            return along > 0 && offset.subtract(forward.scale(along)).lengthSqr() <= 2.25 && foe(p,m);
        }).sorted(java.util.Comparator.comparingDouble(m -> m.position().subtract(p.position()).dot(forward))).toList();
        int count = 0;
        LivingEntity previous = p;
        for (Mob m : line) {
            if (m.distanceToSqr(previous) > 16 || !previous.hasLineOfSight(m)) break;
            m.knockback(.7, -forward.x, -forward.z);
            m.getNavigation().stop();
            PerkAction.fx(m, net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40);
            p.serverLevel().sendParticles(ParticleTypes.CRIT, m.getX(), m.getY()+.6, m.getZ(), 4, .15, .15, .15, .05);
            previous = m;
            count++;
        }
        return count;
    }
}
