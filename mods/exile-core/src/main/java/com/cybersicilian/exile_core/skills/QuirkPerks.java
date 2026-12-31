package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheTicks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Odd-job perks with small verbs of their own (#2421):
 * <ul>
 *   <li><b>Allergies' Snot Rocket</b>: a sneeze blinds the creature in front of you, two seconds.</li>
 *   <li><b>Allergies' Sneeze of Doom</b>: once a day a sneeze knocks everything within 4 blocks flat.</li>
 *   <li><b>Allergies' Honey Cure</b>: a honey bottle stops your sneezing for a day.</li>
 *   <li><b>Allergies' Pollen Cloud</b>: strike a flower and everyone within 4 blocks sneezes; creatures stagger.</li>
 *   <li><b>Bird Feeding's Trinket</b>: a fed bird sometimes (one in five) drops a gold nugget or a seed.</li>
 *   <li><b>Rotproof's Sour Blood</b>: whatever drinks your blood sickens (a vampire's feed on you: poison and nausea).</li>
 *   <li><b>Running Away's Scream</b>: hit while under half health and running, you shriek: iron golems and your pets
 *       within 32 blocks go for whoever hit you (once a minute).</li>
 *   <li><b>Standing Still's Moss</b>: stand still a minute underground or in a forest and moss hides you: nothing
 *       takes you as its mark until you move.</li>
 *   <li><b>Allergies' Clear the Air</b>: each sneeze blows apart the lingering clouds within 5 blocks in front of you.</li>
 *   <li><b>Antivenom's Spit It Out</b>: poisoned, crouch and use an empty hand at nothing and you spit your poison at
 *       the creature you look at within 6 blocks: it takes the rest of your dose.</li>
 *   <li><b>Cursed's Mirror Curse</b>: a hostile cast rebounds before it can take hold.</li>
 *   <li><b>Getting Ambushed's I Knew It</b>: once a day, whatever hits you from where you couldn't see glows for
 *       thirty seconds, for you and your party.</li>
 * </ul>
 */
public final class QuirkPerks {
    public static final String SNOT = "allergies.snot_rocket", DOOM = "allergies.sneeze_of_doom", HONEY = "allergies.honey_cure",
            POLLEN = "allergies.pollen_cloud", CLEAR_THE_AIR = "allergies.clear_the_air", TRINKET = "bird_feeding.trinket", SOUR = "rotproof.sour_blood",
            SCREAM = "running_away.scream", MOSS = "standing_still.moss", SPIT = "antivenom.spit_it_out",
            MIRROR = "cursed.mirror_curse", KNEW_IT = "getting_ambushed.i_knew_it";
    static final double CLEAR_REACH = 5;
    static final double SNOT_REACH = 3, DOOM_REACH = 4, POLLEN_REACH = 4, SCREAM_REACH = 32, SPIT_REACH = 6;
    static final int BLIND = 40, SCREAM_EVERY = 1200, MOSS_TICKS = 1200, MARKED = 600, POLLEN_EVERY = 200;
    private static final String HONEY_DAY = "exile_honey_day", DOOM_DAY = "exile_doom_day", KNEW_DAY = "exile_knew_it_day";
    /** Mirror Curse's own echo, so a curse never bounces back and forth. */
    private static boolean mirroring;

    private QuirkPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(QuirkPerks::onDrink);
        NeoForge.EVENT_BUS.addListener(QuirkPerks::onStrikeBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, QuirkPerks::onHurt);
        NeoForge.EVENT_BUS.addListener(QuirkPerks::afterAmbush);
        NeoForge.EVENT_BUS.addListener(QuirkPerks::onTarget);
        ServerPerkTicks.add(e -> {
            var p = (ServerPlayer)e.getEntity();
            int still = StillnessPerks.stillTicks(p);
            if (still<MOSS_TICKS || still%20!=0 || !mossed(p)) return;
            var level = p.serverLevel();
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.MOSS_BLOCK.defaultBlockState()),p.getX(),p.getY(.55),p.getZ(),
                    still==MOSS_TICKS ? 24 : 3,.26,.52,.26,.005);
            for (var m : MovePerks.chasers(p))
                if (!m.getType().is(Tags.EntityTypes.BOSSES)) MovePerks.lose(m);
        });
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static long day(Entity e) { return e.level().getDayTime() / 24000L; }

    /** Once a day: true the first time today, and marks it. */
    private static boolean today(ServerPlayer p, String key) {
        var d = p.getPersistentData();
        if (d.contains(key) && d.getLong(key) == day(p)) return false;
        d.putLong(key, day(p));
        return true;
    }

    // ---- Allergies -------------------------------------------------------------------------------------------------

    /** Honey Cure: whether today's honey keeps this sneeze away. */
    public static boolean honeyed(ServerPlayer p) {
        var d = p.getPersistentData();
        boolean protectedNow=d.contains("exile_honey_until") ? p.level().getGameTime()<d.getLong("exile_honey_until")
                : d.contains(HONEY_DAY) && day(p) == d.getLong(HONEY_DAY);
        return protectedNow && ExileSkills.has(p,HONEY);
    }

    private static boolean exposed(ServerPlayer p, LivingEntity target, double range) {
        return target!=p && target.isAlive() && !target.isSpectator() && !target.isInvulnerable()
                && !target.getType().is(Tags.EntityTypes.BOSSES) && !SentinelPerks.ally(p,target) && !p.isAlliedTo(target)
                && p.distanceToSqr(target)<=range*range && p.hasLineOfSight(target);
    }

    /** After a sneeze (OddJobs.sneezed). */
    public static void sneezed(ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        if (has(p, CLEAR_THE_AIR)) {   // lingering clouds in front of you blow apart (#2421)
            for (net.minecraft.world.entity.AreaEffectCloud c : p.level().getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class,
                    p.getBoundingBox().inflate(CLEAR_REACH))) {
                Vec3 to = c.position().subtract(p.position()).multiply(1, 0, 1);
                if (to.lengthSqr()<=CLEAR_REACH*CLEAR_REACH && p.hasLineOfSight(c)
                        && (to.lengthSqr()<1e-4 || to.normalize().dot(look)>.5)) c.discard();
            }
        }
        if (has(p, SNOT)) {
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SNOT_REACH), e -> e != p)) {
                Vec3 to = e.position().subtract(p.position()).multiply(1, 0, 1);
                if (to.lengthSqr()>0 && to.normalize().dot(look)>.7 && exposed(p,e,SNOT_REACH)) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,BLIND,0),p);
                    if (e instanceof net.minecraft.world.entity.Mob mob) {
                        mob.getNavigation().stop();
                        mob.setTarget(null);
                        CombatBalance.stagger(mob,BLIND,2,0);
                    }
                }
            }
        }
        if (has(p, DOOM)) {
            var targets=p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(DOOM_REACH),
                    e -> exposed(p,e,DOOM_REACH));
            if (targets.isEmpty() || !today(p,DOOM_DAY)) return;
            for (LivingEntity e : targets) {
                Vec3 away = e.position().subtract(p.position()).multiply(1, 0, 1);
                if (away.lengthSqr() < 1e-4) away=look;
                away = away.normalize();
                e.knockback(1.5, -away.x, -away.z);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BLIND, 3), p);
            }
            p.level().playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.0F, 1.6F);
        }
    }

    /** Honey Cure: the honey drunk. */
    private static void onDrink(LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getItem().is(Items.HONEY_BOTTLE) && has(p, HONEY)) {
            p.getPersistentData().putLong("exile_honey_until",p.level().getGameTime()+24000L);
        }
    }

    /** Pollen Cloud: a flower struck. */
    private static void onStrikeBlock(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer p)
                || !p.level().getBlockState(e.getPos()).is(BlockTags.FLOWERS) || !has(p, POLLEN)
                || !NicheActs.rationed(p, "pollen_cloud", POLLEN_EVERY)) return;
        BlockPos at = e.getPos();
        if (!PerkAction.allowed(p,at)) return;
        AABB cloud = new AABB(at).inflate(POLLEN_REACH);
        if (p.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 30, 1.5, 0.6, 1.5, 0);
        for (LivingEntity w : p.level().getEntitiesOfClass(LivingEntity.class, cloud, LivingEntity::isAlive)) {
            if (!p.hasLineOfSight(w) && w!=p || SentinelPerks.ally(p,w) || w!=p && p.isAlliedTo(w)) continue;
            if (w instanceof ServerPlayer other) {
                if (!honeyed(other)) NicheTicks.sneeze(other);
            } else if (!w.getType().is(Tags.EntityTypes.BOSSES)) {
                CombatBalance.stagger(w, BLIND, 2, 0);
            }
        }
    }

    // ---- Bird Feeding, Rotproof ------------------------------------------------------------------------------------

    /** Trinket: a bird fed (OddJobs.fedBird). */
    public static void fedBird(ServerPlayer p, Entity bird) {
        if (!has(p, TRINKET) || p.getRandom().nextInt(5) != 0) return;
        if (p.getRandom().nextBoolean()) {
            bird.spawnAtLocation(Items.GOLD_NUGGET);
            return;
        }
        var seeds = net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(ItemTags.VILLAGER_PLANTABLE_SEEDS);
        var data = PerkAction.state(p);
        var known = data.getCompound("birdSeeds");
        ItemStack picked = ItemStack.EMPTY;
        int eligible = 0;
        if (seeds.isPresent()) for (var seed : seeds.get()) {
            var item = seed.value();
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
            if (known.contains(key) || data.getCompound("collection").contains(key)
                    || p.getInventory().contains(new ItemStack(item))
                    || p.getStats().getValue(net.minecraft.stats.Stats.ITEM_PICKED_UP, item) > 0
                    || p.getStats().getValue(net.minecraft.stats.Stats.ITEM_CRAFTED, item) > 0
                    || p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED, item) > 0) continue;
            if (p.getRandom().nextInt(++eligible) == 0) picked = new ItemStack(item);
        }
        if (picked.isEmpty()) {
            bird.spawnAtLocation(Items.GOLD_NUGGET);
            return;
        }
        known.putBoolean(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(picked.getItem()).toString(), true);
        data.put("birdSeeds", known);
        bird.spawnAtLocation(picked);
    }

    /** Sour Blood: called by the vampire's feed with the one fed upon. */
    public static void drunkFrom(LivingEntity drinker, LivingEntity target) {
        if (target instanceof ServerPlayer p && has(p, SOUR)) {
            drinker.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1), p);
            drinker.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0), p);
        }
    }

    // ---- Running Away, Getting Ambushed ----------------------------------------------------------------------------

    static boolean scream(ServerPlayer p, LivingEntity threat) {
        if (!NicheActs.rationed(p,"scream",SCREAM_EVERY)) return false;
        p.level().playSound(null,p.blockPosition(),SoundEvents.GOAT_SCREAMING_AMBIENT,SoundSource.PLAYERS,2F,1.2F);
        for (var ally:p.serverLevel().players()) {
            if (ally!=p && ally.distanceToSqr(p)<=SCREAM_REACH*SCREAM_REACH
                    && (SentinelPerks.ally(p,ally) || p.isAlliedTo(ally))) {
                com.cybersicilian.exile_core.cue.Cue.mark(ally,p.blockPosition());
                ally.displayClientMessage(net.minecraft.network.chat.Component.literal("⚠ ").append(p.getDisplayName())
                        .append("  "+p.blockPosition().toShortString()),true);
            }
        }
        for (Mob guard:p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(SCREAM_REACH),
                m -> m.isAlive() && m.getTarget()!=p && m.distanceToSqr(p)<=SCREAM_REACH*SCREAM_REACH
                        && (m instanceof IronGolem || m instanceof TamableAnimal t && t.isOwnedBy(p) && !t.isOrderedToSit()
                            || FieldSociety.host!=null && FieldSociety.host.guard(m)))) {
            if (threat instanceof Mob foe && MishapPerks.foe(p,foe) && guard.canAttack(foe)) guard.setTarget(foe);
            guard.getNavigation().moveTo(p,1.25);
        }
        return true;
    }

    private static void onHurt(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer p)
                || !(e.getSource().getEntity() instanceof LivingEntity foe) || foe == p) return;
        if (p.getHealth() < p.getMaxHealth()/2 && p.isSprinting() && has(p,SCREAM)) scream(p,foe);
    }

    private static void afterAmbush(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0 || !(e.getEntity() instanceof ServerPlayer p)
                || !(e.getSource().getEntity() instanceof LivingEntity foe) || foe == p || !foe.isAlive()) return;
        Vec3 to = foe.position().subtract(p.position());
        boolean unseen = to.lengthSqr() > 1e-4 && (p.getLookAngle().dot(to.normalize()) < 0 || !p.hasLineOfSight(foe));
        if (unseen && has(p, KNEW_IT) && today(p, KNEW_DAY)) AmbushSense.warn(p, foe, MARKED);
    }

    // ---- Standing Still --------------------------------------------------------------------------------------------

    private static boolean mossed(ServerPlayer p) {
        if (StillnessPerks.stillTicks(p) < MOSS_TICKS || !ExileSkills.has(p, MOSS)) return false;
        BlockPos at = p.blockPosition();
        return !p.level().canSeeSky(at) || p.level().getBiome(at).is(BiomeTags.IS_FOREST);
    }

    private static void onTarget(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && !e.getEntity().getType().is(Tags.EntityTypes.BOSSES)
                && NicheActs.real(p) && mossed(p)) {
            e.setCanceled(true);
        }
    }

    // ---- Antivenom, Cursed -----------------------------------------------------------------------------------------

    static MobEffectInstance poison(LivingEntity host) {
        var ordinary = host.getEffect(MobEffects.POISON);
        if (ordinary != null) return ordinary;
        for (var effect : host.getActiveEffects()) {
            if (effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) continue;
            var key = effect.getEffect().unwrapKey().orElse(null);
            if (key != null && key.location().getPath().matches("(?:.+_)?(?:poison|venom|poisoning)(?:_.+)?")) return effect;
        }
        return null;
    }

    static boolean transfer(LivingEntity source, LivingEntity recipient, MobEffectInstance dose) {
        if (dose == null || recipient.hasEffect(dose.getEffect()) || !recipient.canBeAffected(dose)) return false;
        var copy = new MobEffectInstance(dose);
        if (!source.removeEffect(dose.getEffect())) return false;
        if (recipient.addEffect(copy, source)) return true;
        source.addEffect(new MobEffectInstance(dose));
        return false;
    }

    /** Spit It Out: StrikeVerbs relays a crouched, empty-handed use at nothing while poisoned here. */
    public static void spit(ServerPlayer p) {
        MobEffectInstance dose = poison(p);
        if (dose == null || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !has(p, SPIT)) return;
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(SPIT_REACH));
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                o -> o instanceof LivingEntity && o.isAlive() && o != p, SPIT_REACH * SPIT_REACH);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity foe) || !p.hasLineOfSight(foe)
                || p.isAlliedTo(foe) || SentinelPerks.ally(p, foe)
                || foe instanceof ServerPlayer other && !p.canHarmPlayer(other) || !transfer(p, foe, dose)) return;
        p.level().playSound(null, p.blockPosition(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Redirect before vanilla installs or extends an effect. Avoid erasing a prior dose on the victim. */
    public static boolean mirror(ServerPlayer p, MobEffectInstance fx, net.minecraft.world.entity.Entity source) {
        if (mirroring || !(source instanceof LivingEntity caster) || caster == p
                || fx.getEffect().value().getCategory() != MobEffectCategory.HARMFUL || !has(p,MIRROR)) return false;
        if (p.isAlliedTo(caster) || SentinelPerks.ally(p,caster)
                || caster instanceof ServerPlayer other && !p.canHarmPlayer(other)) return false;
        mirroring = true;
        try {
            caster.addEffect(new MobEffectInstance(fx),p);
            return true;
        } finally {
            mirroring = false;
        }
    }
}
