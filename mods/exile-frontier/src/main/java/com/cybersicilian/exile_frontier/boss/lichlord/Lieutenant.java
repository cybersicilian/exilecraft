package com.cybersicilian.exile_frontier.boss.lichlord;

import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Lich Lord's three lieutenants (docs/bosses/33-lich-lord.md § Phase 2; docs/places/fortress-of-solitude.md), a
 * layer over Vampirism's vampire baron by entity id (the Frontier does not compile against Vampirism), as the Mother's
 * fight is layered on hers. The Fortress of Solitude posts one baron in each hall under a title, and the title is what
 * makes him a lieutenant. Each has one move of his own, always shown before it lands and always answerable, and each
 * drops his Signet:
 * <ul>
 *   <li><b>The Confessor</b> kneels ({@link #KNEEL_TELL} ticks, a ring of pale motes): unless he is struck off his
 *       knees, he heals his court (a fifth of their health to himself and the vampires by him) or, on the Pale Court,
 *       the Lich Lord ({@link #CONFESSOR_LORD} of his).</li>
 *   <li><b>The Cupbearer</b>'s cup fills a third each time a player near him is hurt while Alone ({@link Company}).
 *       Full, he raises it ({@link #CUP_TELL} ticks, red motes): any blow spills it; unspilled, he drinks (a quarter
 *       of his health and strength) or passes it to the Lich Lord ({@link #CUP_LORD}).</li>
 *   <li><b>The Castellan</b> marks the largest knot of players ({@link #BARS_TELL} ticks, a ring on the floor) and
 *       drops his bars there: whoever is still in the ring is held to the spot for {@link #BARS_HOLD} ticks. Step out.</li>
 * </ul>
 * A lieutenant left alive when the Lich Lord reaches his second phase is called to the Pale Court ({@link #muster}).
 */
public final class Lieutenant {
    private Lieutenant() {
    }

    enum Office {
        CONFESSOR, CUPBEARER, CASTELLAN;

        final String key = "entity.exile_wilderness.fortress." + name().toLowerCase(Locale.ROOT);

        Item signet() {
            return switch (this) {
                case CONFESSOR -> LichLordRegistry.CONFESSORS_SIGNET.get();
                case CUPBEARER -> LichLordRegistry.CUPBEARERS_SIGNET.get();
                case CASTELLAN -> LichLordRegistry.CASTELLANS_SIGNET.get();
            };
        }
    }

    static final ResourceLocation BARON = ResourceLocation.fromNamespaceAndPath("vampirism", "vampire_baron");
    static final int KNEEL_TELL = 50, KNEEL_EVERY = 240, CUP_TELL = 40, CUP_FULL = 3, BARS_TELL = 30, BARS_EVERY = 200,
            BARS_HOLD = 60;
    static final float CONFESSOR_COURT = 0.20F, CONFESSOR_LORD = 0.04F, CUP_SELF = 0.25F, CUP_LORD = 0.05F;
    static final double NEAR = 24.0, COURT_NEAR = 10.0, BARS_RADIUS = 2.5, KNOT = 3.0, MUSTER = 96.0;

    private static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0.90F, 0.88F, 0.80F), 1.0F);
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.65F, 0.04F, 0.08F), 1.0F);
    private static final DustParticleOptions IRON = new DustParticleOptions(new Vector3f(0.35F, 0.35F, 0.40F), 1.2F);

    private static final class State {
        final Office office;
        /** Ticks to his next move; ticks left of the tell running (0 for none); whether a blow broke it. */
        int rest = 100, tell;
        boolean struck;
        int cup;
        @Nullable Vec3 bars;

        State(Office office) {
            this.office = office;
        }
    }

    private static final Map<Mob, State> HELD = new WeakHashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(Lieutenant::joined);
        NeoForge.EVENT_BUS.addListener(Lieutenant::levelTick);
        NeoForge.EVENT_BUS.addListener(Lieutenant::struck);
        NeoForge.EVENT_BUS.addListener(Lieutenant::playerHurt);
        NeoForge.EVENT_BUS.addListener(Lieutenant::died);
    }

    /** The office a creature holds by the title the fortress gave it, or null. */
    static @Nullable Office officeOf(Entity entity) {
        if (!(entity instanceof Mob) || !BARON.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) return null;
        Component name = entity.getCustomName();
        if (name == null || !(name.getContents() instanceof TranslatableContents title)) return null;
        for (Office office : Office.values()) {
            if (office.key.equals(title.getKey())) return office;
        }
        return null;
    }

    private static void joined(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof Mob mob)) return;
        Office office = officeOf(mob);
        if (office == null) return;
        mob.setPersistenceRequired();
        synchronized (HELD) {
            HELD.putIfAbsent(mob, new State(office));
        }
    }

    private static void levelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        synchronized (HELD) {
            if (HELD.isEmpty()) return;
            for (Iterator<Map.Entry<Mob, State>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<Mob, State> held = it.next();
                Mob mob = held.getKey();
                if (mob.isRemoved() || !mob.isAlive()) {
                    it.remove();
                    continue;
                }
                if (mob.level() == level) tick(level, mob, held.getValue());
            }
        }
    }

    private static List<Player> players(Mob mob, double radius) {
        return mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    private static @Nullable LichLordEntity lord(Mob mob) {
        List<LichLordEntity> lords = mob.level().getEntitiesOfClass(LichLordEntity.class,
                mob.getBoundingBox().inflate(PaleCourt.RADIUS * 2.0), LivingEntity::isAlive);
        return lords.isEmpty() ? null : lords.get(0);
    }

    private static void ring(ServerLevel level, Vec3 at, double radius, ParticleOptions mote) {
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2.0 * i / 16.0;
            level.sendParticles(mote, at.x + Math.cos(a) * radius, at.y + 0.15, at.z + Math.sin(a) * radius, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    private static void tick(ServerLevel level, Mob mob, State s) {
        if (s.tell > 0) {
            telling(level, mob, s);
            return;
        }
        List<Player> near = players(mob, NEAR);
        if (near.isEmpty()) return;
        if (s.rest > 0) s.rest--;
        switch (s.office) {
            case CONFESSOR -> {
                if (s.rest == 0) begin(level, mob, s, KNEEL_TELL, SoundEvents.EVOKER_PREPARE_SUMMON);
            }
            case CUPBEARER -> {
                if (s.cup >= CUP_FULL && s.rest == 0) begin(level, mob, s, CUP_TELL, SoundEvents.BOTTLE_FILL);
            }
            case CASTELLAN -> {
                if (s.rest == 0) {
                    Player knot = near.get(0);
                    int most = -1;
                    for (Player p : near) {
                        int by = (int) near.stream().filter(o -> o.distanceToSqr(p) <= KNOT * KNOT).count();
                        if (by > most) {
                            most = by;
                            knot = p;
                        }
                    }
                    s.bars = knot.position();
                    begin(level, mob, s, BARS_TELL, SoundEvents.CHAIN_PLACE);
                }
            }
        }
    }

    private static void begin(ServerLevel level, Mob mob, State s, int tell, net.minecraft.sounds.SoundEvent cue) {
        s.tell = tell;
        s.struck = false;
        level.playSound(null, mob.blockPosition(), cue, SoundSource.HOSTILE, 1.6F, 0.7F);
        if (s.office != Office.CASTELLAN) mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, tell, 6, false, false));
    }

    private static void telling(ServerLevel level, Mob mob, State s) {
        s.tell--;
        Vec3 at = mob.position();
        switch (s.office) {
            case CONFESSOR -> {
                if (s.tell % 4 == 0) ring(level, at, 1.6, PALE);
            }
            case CUPBEARER -> {
                if (s.tell % 4 == 0) level.sendParticles(BLOOD, at.x, at.y + mob.getBbHeight() + 0.3, at.z, 4, 0.15, 0.15, 0.15, 0.0);
            }
            case CASTELLAN -> {
                if (s.bars != null && s.tell % 3 == 0) ring(level, s.bars, BARS_RADIUS, IRON);
            }
        }
        if (s.struck && s.office != Office.CASTELLAN) { // struck off his knees, or the cup spilled
            s.tell = 0;
            s.cup = 0;
            s.rest = s.office == Office.CONFESSOR ? KNEEL_EVERY / 2 : 60;
            mob.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            level.playSound(null, mob.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2F, 0.8F);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.2, at.z, 12, 0.3, 0.4, 0.3, 0.1);
            return;
        }
        if (s.tell > 0) return;
        LichLordEntity lord = lord(mob);
        switch (s.office) {
            case CONFESSOR -> {
                s.rest = KNEEL_EVERY;
                if (lord != null) lord.heal(lord.getMaxHealth() * CONFESSOR_LORD);
                else {
                    mob.heal(mob.getMaxHealth() * CONFESSOR_COURT);
                    for (Mob kin : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(COURT_NEAR), Lieutenant::court)) {
                        kin.heal(kin.getMaxHealth() * CONFESSOR_COURT);
                        level.sendParticles(ParticleTypes.HEART, kin.getX(), kin.getY() + kin.getBbHeight(), kin.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
                    }
                }
                level.playSound(null, mob.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.6F, 0.7F);
            }
            case CUPBEARER -> {
                s.cup = 0;
                s.rest = 100;
                if (lord != null) lord.heal(lord.getMaxHealth() * CUP_LORD);
                else {
                    mob.heal(mob.getMaxHealth() * CUP_SELF);
                    mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1));
                }
                level.playSound(null, mob.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.HOSTILE, 1.6F, 0.7F);
            }
            case CASTELLAN -> {
                s.rest = BARS_EVERY;
                Vec3 bars = s.bars;
                s.bars = null;
                if (bars == null) return;
                level.playSound(null, BlockPos.containing(bars), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.2F, 0.6F);
                for (Player p : players(mob, NEAR + 8.0)) {
                    if (p.position().distanceToSqr(bars) > BARS_RADIUS * BARS_RADIUS) continue;
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BARS_HOLD, 6));
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP, BARS_HOLD, 128, false, false));
                    level.sendParticles(IRON, p.getX(), p.getY() + 1.0, p.getZ(), 24, 0.5, 0.9, 0.5, 0.0);
                }
            }
        }
    }

    /** One of the court's own: a vampire of Vampirism's, by id. */
    private static boolean court(Mob mob) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return mob.isAlive() && "vampirism".equals(id.getNamespace()) && id.getPath().contains("vampire");
    }

    /** Any blow on a lieutenant while his tell runs breaks it. */
    private static void struck(LivingIncomingDamageEvent e) {
        if (e.getEntity().level().isClientSide || !(e.getEntity() instanceof Mob mob)) return;
        State s;
        synchronized (HELD) {
            s = HELD.get(mob);
        }
        if (s != null && s.tell > 0 && e.getAmount() > 0.0F) s.struck = true;
    }

    /** A player hurt while Alone near a Cupbearer fills his cup a third. */
    private static void playerHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof Player player) || player.level().isClientSide || Company.kept(player)) return;
        synchronized (HELD) {
            for (Map.Entry<Mob, State> held : HELD.entrySet()) {
                Mob mob = held.getKey();
                State s = held.getValue();
                if (s.office != Office.CUPBEARER || s.cup >= CUP_FULL || !mob.isAlive() || mob.level() != player.level()
                        || mob.distanceToSqr(player) > NEAR * NEAR) continue;
                s.cup++;
                if (player.level() instanceof ServerLevel level) {
                    level.sendParticles(BLOOD, mob.getX(), mob.getY() + mob.getBbHeight() + 0.3, mob.getZ(), 6 * s.cup, 0.2, 0.1, 0.2, 0.0);
                    level.playSound(null, mob.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.HOSTILE, 1.0F, 0.6F + 0.2F * s.cup);
                }
            }
        }
    }

    /** Each lieutenant drops his own Signet, always. */
    private static void died(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide) return;
        Office office = officeOf(e.getEntity());
        if (office == null) return;
        Entity dead = e.getEntity();
        ItemEntity signet = new ItemEntity(dead.level(), dead.getX(), dead.getY() + 0.5, dead.getZ(), new ItemStack(office.signet()));
        signet.setUnlimitedLifetime();
        signet.setGlowingTag(true);
        dead.level().addFreshEntity(signet);
    }

    /**
     * The Lich Lord's second phase: every lieutenant still alive within {@link #MUSTER} blocks answers, set down at the
     * court's rim. How many came.
     */
    static int muster(ServerLevel level, LichLordEntity lord, BlockPos centre) {
        int came = 0;
        synchronized (HELD) {
            for (Map.Entry<Mob, State> held : HELD.entrySet()) {
                Mob mob = held.getKey();
                if (!mob.isAlive() || mob.level() != level || mob.distanceToSqr(Vec3.atCenterOf(centre)) > MUSTER * MUSTER) continue;
                double a = Math.PI * 2.0 * (held.getValue().office.ordinal() + 0.5) / Office.values().length;
                double out = PaleCourt.RADIUS - 4.0;
                mob.teleportTo(centre.getX() + 0.5 + Math.cos(a) * out, centre.getY() + 1.0, centre.getZ() + 0.5 + Math.sin(a) * out);
                mob.setTarget(lord.getTarget());
                held.getValue().rest = 60;
                level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 1.0, mob.getZ(), 20, 0.3, 0.8, 0.3, 0.02);
                came++;
            }
        }
        return came;
    }
}
