package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Spell systems provide typed sources and flight models. Only the actual victim gets credit. */
public final class SpellContact {
    public interface Guided { void exile$turn(net.minecraft.world.entity.Entity next); }
    public interface School {
        boolean hit(DamageSource source);
        boolean projectile(Projectile shot);
        void turn(Projectile shot,ServerPlayer defender,LivingEntity caster);
        boolean applying(Class<?> frame);
        default Component name(ServerPlayer target,DamageSource source) { return null; }
    }

    private static final List<School> schools = new ArrayList<>();
    private static final String LINGER = "lingeringSpells", AIR = "spellShelter";
    private static final StackWalker calls = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private record Named(java.lang.ref.WeakReference<DamageSource> source,long tick,Component name) {}
    private static final Map<ServerPlayer,Named> names = new WeakHashMap<>();

    private SpellContact() {}
    public static void register(School school) { schools.add(school); }
    public static void named(ServerPlayer p,DamageSource source,Component name) {
        if (has(p,AffinityPerks.READ_IT)) names.put(p,new Named(new java.lang.ref.WeakReference<>(source),p.level().getGameTime(),name));
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,SpellContact::landed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,SpellContact::applied);
        NeoForge.EVENT_BUS.addListener((MobEffectEvent.Expired e) -> forget(e));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,(MobEffectEvent.Remove e) -> forget(e));
    }

    public static boolean spell(DamageSource source) {
        if (source.is(SkillEffects.SPELLS) || source.is(Tags.DamageTypes.IS_MAGIC)) return true;
        for (School s : schools) if (s.hit(source)) return true;
        return false;
    }

    public static boolean holds(ServerPlayer p,DamageSource hit) {
        return spell(hit) && has(p,AffinityPerks.HOLD_THE_THOUGHT);
    }

    public static boolean sheltered(ServerPlayer p) { return active(p,AIR) && has(p,"spellshock.dead_air"); }

    private static void landed(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getNewDamage()<=0 || !NicheActs.real(p)
                || !spell(e.getSource())) return;
        if (has(p,"spellshock.dead_air")) start(p,AIR,40);
        if (has(p,AffinityPerks.READ_IT)) {
            var src = e.getSource();
            var known = names.remove(p);
            Component title = known!=null && known.source.get()==src && known.tick==p.level().getGameTime() ? known.name : null;
            for (School s:schools) if (title==null && s.hit(src)) title=s.name(p,src);
            Cue.overheard(p,src.getEntity()==null?p:src.getEntity(),title==null?AffinityPerks.spellName(src):title);
        }
        if (!p.isAlive() || !has(p,"spellshock.drink_it_in")) return;
        var body = Spellcraft.body();
        float max = body.maxMana(p);
        float pay = Math.min(max-body.mana(p),Math.min(e.getNewDamage()*5,max*.2f));
        if (pay>0) body.addMana(p,pay);
    }

    static School school(Projectile shot) {
        for (School s:schools) if (s.projectile(shot)) return s;
        return null;
    }

    static boolean aimed(Vec3 eye,Vec3 look,AABB box) {
        return box.inflate(.15).clip(eye,eye.add(look.scale(48))).isPresent();
    }

    /** Called at initiation, before a projectile exists. A mob's selected target overrides its current head pose. */
    public static void casting(LivingEntity caster) {
        if (!(caster.level() instanceof ServerLevel world)) return;
        ServerPlayer target = null;
        double best = 48*48;
        for (var p:world.players()) {
            if (p==caster || !p.isAlive() || p.isSpectator() || p.distanceToSqr(caster)>best) continue;
            if (caster instanceof Mob mob ? mob.getTarget()!=p
                    : !aimed(caster.getEyePosition(),caster.getLookAngle(),p.getBoundingBox())) continue;
            target=p;
            best=p.distanceToSqr(caster);
        }
        if (target==null || !has(target,"spellshock.hackles")) return;
        if (target.hasLineOfSight(caster) && !caster.isInvisibleTo(target)
                && target.getLookAngle().dot(caster.getEyePosition().subtract(target.getEyePosition()))>0) return;
        if (ready(target,"hackles",10)) target.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,
                net.minecraft.sounds.SoundSource.PLAYERS,.8F,2F);
    }

    private static String key(MobEffectInstance effect) {
        return effect.getEffect().unwrapKey().orElseThrow().location().toString();
    }

    private static void forget(MobEffectEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getEffectInstance()!=null && state(p).contains(LINGER))
            state(p).getCompound(LINGER).remove(key(e.getEffectInstance()));
    }

    private static void applied(MobEffectEvent.Added e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !has(p,"spellshock.ground_out")) return;
        var effect = e.getEffectInstance();
        if (effect.getEffect().value().getCategory()!=MobEffectCategory.HARMFUL) return;
        // Vanilla status IDs alone cannot distinguish a potion from the same curse applied by a glyph.
        boolean spell = e.getEffectSource() instanceof Projectile shot && (school(shot)!=null || shot instanceof Guided)
                || e.getEffectSource() instanceof net.minecraft.world.entity.monster.SpellcasterIllager caster && caster.isCastingSpell()
                || calls.walk(frames -> frames.limit(48).anyMatch(frame -> applying(frame.getDeclaringClass())));
        if (!spell) { forget(e); return; }
        var d=state(p);
        if (!d.contains(LINGER)) d.put(LINGER,new net.minecraft.nbt.CompoundTag());
        d.getCompound(LINGER).putInt(key(effect),effect.getAmplifier());
    }

    private static boolean applying(Class<?> frame) {
        if (net.minecraft.world.entity.ai.goal.Goal.class.isAssignableFrom(frame) && frame.getEnclosingClass()!=null
                && net.minecraft.world.entity.monster.SpellcasterIllager.class.isAssignableFrom(frame.getEnclosingClass())) return true;
        for (School school:schools) if (school.applying(frame)) return true;
        return false;
    }

    static MobEffectInstance lingering(ServerPlayer p) {
        if (!p.onGround() || p.level().getBlockState(p.getOnPos()).getCollisionShape(p.level(),p.getOnPos()).isEmpty()) return null;
        var known=state(p).getCompound(LINGER);
        for (var active:p.getActiveEffects()) {
            var id=key(active);
            if (known.contains(id) && known.getInt(id)==active.getAmplifier()) return active;
        }
        return null;
    }

    static boolean ground(PerkAction c) {
        var effect = lingering(c.p);
        if (effect==null || !c.p.removeEffect(effect.getEffect())) return false;
        c.l.sendParticles(ParticleTypes.ENCHANT,c.p.getX(),c.p.getY()+.05,c.p.getZ(),9,.25,.04,.25,.01);
        return true;
    }
}
