package com.cybersicilian.exile_core.trinket;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.gadget.Trinkets.Split;
import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The worn pieces that turn on a blow, a bar or a throw ({@link Trinkets}): the Hobnail Stompers (land on a foe and
 * it takes your fall), the Blast Boots (your own blasts throw you and don't harm you), the Flank Bracer (the front
 * guarded, the back bare), the Aegis Phylactery (mana pays for a blow first), the Bloodletter's Cuff (an empty bar is
 * filled from your health), the Mender's Cap (stand still to mend yourself and your own), the Dancer's Charm (a bare
 * bag swings faster) and the Pitcher's Mitt (what you throw flies flat and far).
 */
public final class Wards {
    private static final ResourceLocation LIGHT = Pieces.id("dancers_charm");
    private static final int BAR_EVERY = 10, LIGHT_EVERY = 20;

    /** Where a cap's wearer stood last tick, and for how many ticks they have stood there. */
    private static final class Still {
        Vec3 at = Vec3.ZERO;
        int ticks;
    }

    private static final Map<UUID, Still> STILL = new HashMap<>();
    /** Set while the cuff draws its own blood, so no ward answers it. */
    private static boolean bleeding;

    private Wards() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Wards::onFall);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, Wards::onBlow);
        NeoForge.EVENT_BUS.addListener(Wards::onTick);
        NeoForge.EVENT_BUS.addListener(Wards::onThrow);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> STILL.remove(e.getEntity().getUUID()));
    }

    private static void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && stomp(p, e.getDistance())) e.setCanceled(true);
    }

    /**
     * The stomp: a wearer who lands on a living thing after a fall of {@code distance} gives it the fall and bounces
     * off unharmed. True when something was landed on.
     */
    public static boolean stomp(ServerPlayer p, float distance) {
        float harm = Trinkets.stomp(distance);
        if (harm <= 0 || !Pieces.wears(p, Verb.STOMP)) return false;
        List<LivingEntity> under = p.level().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(0.35, 0, 0.35).expandTowards(0, -0.75, 0),
                o -> o != p && o.isAlive() && !o.isSpectator() && !p.isAlliedTo(o) && o.getVehicle() != p && p.getVehicle() != o);
        if (under.isEmpty()) return false;
        for (LivingEntity foe : under) foe.hurt(p.damageSources().playerAttack(p), harm);
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, 0.5, v.z);
        p.hurtMarked = true;
        p.resetFallDistance();
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 1.4f);
        return true;
    }

    private static void onBlow(LivingIncomingDamageEvent e) {
        if (bleeding || !(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0) return;
        DamageSource source = e.getSource();
        if (ownBlast(p, source)) {
            e.setCanceled(true);   // the blast's push is given apart from its harm, and stays
            return;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        e.setAmount(warded(p, source, e.getAmount()));
    }

    /** Whether {@code source} is a blast the wearer of Blast Boots set off themself. */
    public static boolean ownBlast(ServerPlayer p, DamageSource source) {
        return source.is(DamageTypeTags.IS_EXPLOSION) && source.getEntity() == p && Pieces.wears(p, Verb.BLAST);
    }

    /**
     * What is left of a blow of {@code amount} once the wearer's bracer has turned on where it came from and their
     * phylactery has paid what mana can; the mana is spent here.
     */
    public static float warded(ServerPlayer p, DamageSource source, float amount) {
        Vec3 from = source.getSourcePosition();
        if (from != null && Pieces.wears(p, Verb.FLANK)) {
            Vec3 to = from.subtract(p.position()).multiply(1, 0, 1);
            Vec3 look = p.getLookAngle().multiply(1, 0, 1);
            if (to.lengthSqr() > 1e-4 && look.lengthSqr() > 1e-4) {
                amount = Trinkets.flank(amount, to.normalize().dot(look.normalize()));
            }
        }
        SpellBody body = Spellcraft.body();
        if (amount > 0 && Pieces.wears(p, Verb.AEGIS)) {
            Split split = Trinkets.aegis(amount, body.mana(p));
            if (split.mana() > 0) {
                body.addMana(p, -split.mana());
                p.serverLevel().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 8, 0.3, 0.4, 0.3, 0.5);
                amount = split.health();
            }
        }
        return amount;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return;
        if (p.tickCount % BAR_EVERY == 0) bleed(p);
        if (p.tickCount % LIGHT_EVERY == 0) lighten(p);
        mend(p);
    }

    /** The cuff: an all but empty bar is filled from the wearer's health. True when it bled. */
    public static boolean bleed(ServerPlayer p) {
        if (!Pieces.wears(p, Verb.BLOOD)) return false;
        SpellBody body = Spellcraft.body();
        float max = body.maxMana(p);
        if (!Trinkets.bleeds(body.mana(p), max, p.getHealth())) return false;
        bleeding = true;
        try {
            p.hurt(p.damageSources().magic(), Trinkets.BLOOD_PRICE);
        } finally {
            bleeding = false;
        }
        body.addMana(p, max * Trinkets.BLOOD_GIVES);
        return true;
    }

    /** The charm: swing speed by how bare the bag is; the bonus leaves with the charm. */
    public static void lighten(ServerPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.ATTACK_SPEED);
        if (speed == null) return;
        if (!Pieces.wears(p, Verb.LIGHT)) {
            if (speed.hasModifier(LIGHT)) speed.removeModifier(LIGHT);
            return;
        }
        List<ItemStack> bag = p.getInventory().items;
        int empty = 0;
        for (ItemStack s : bag) if (s.isEmpty()) empty++;
        double share = Trinkets.light(empty, bag.size());
        speed.addOrUpdateTransientModifier(new AttributeModifier(LIGHT, share, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void mend(ServerPlayer p) {
        if (!Pieces.wears(p, Verb.MEND)) {
            if (!STILL.isEmpty()) STILL.remove(p.getUUID());
            return;
        }
        Still s = STILL.computeIfAbsent(p.getUUID(), id -> new Still());
        s.ticks = p.position().distanceToSqr(s.at) > 1e-4 ? 0 : s.ticks + 1;
        s.at = p.position();
        if (Trinkets.mends(s.ticks)) mendNow(p);
    }

    /** One beat of the cap: the wearer, their party and their own animals within reach mend a little. */
    public static void mendNow(ServerPlayer p) {
        double r = Trinkets.MEND_RANGE;
        List<LivingEntity> mended = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                o -> o != p && o.isAlive() && own(p, o));
        mended.add(p);
        for (LivingEntity a : mended) {
            if (a.getHealth() >= a.getMaxHealth()) continue;
            a.heal(Trinkets.MEND_AMOUNT);
            p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, a.getX(), a.getY() + a.getBbHeight() * 0.6, a.getZ(), 3, 0.3, 0.3, 0.3, 0);
        }
    }

    private static boolean own(ServerPlayer p, Entity o) {
        if (o instanceof ServerPlayer other) return Fellows.sameParty(p, other);
        return o instanceof TamableAnimal pet && pet.isOwnedBy(p);
    }

    private static void onThrow(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile shot)) return;
        if (shot.getOwner() instanceof ServerPlayer p) pitch(p, shot);
    }

    /** The mitt: a thing its wearer throws leaves the hand faster. True when it did. */
    public static boolean pitch(ServerPlayer p, Projectile shot) {
        boolean thrown = shot instanceof ThrowableItemProjectile || CombatEvents.shotSkill(shot, p) == Skill.THROWING;
        if (!thrown || !Pieces.wears(p, Verb.PITCH)) return false;
        shot.setDeltaMovement(shot.getDeltaMovement().scale(Trinkets.PITCH_SPEED));
        return true;
    }
}
