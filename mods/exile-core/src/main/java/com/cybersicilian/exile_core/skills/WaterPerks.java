package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Iterator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Perks in the water (#2421):
 * <ul>
 *   <li><b>Swimming's Undertow</b>: a melee hit on a foe in the water with you pulls it under, and it can't surface
 *       for three seconds (not a boss).</li>
 *   <li><b>Under Pressure's Pop the Cork</b>: burst up out of the water fast and foes within 4 blocks are thrown back
 *       (once every ten seconds).</li>
 *   <li><b>Under Pressure's Tremor</b>: in the water, you feel big creatures (two blocks across or more) moving in the
 *       water within 32 blocks: a low thrum from where each one is, only you hear it.</li>
 * </ul>
 */
public final class WaterPerks {
    public static final String UNDERTOW = "swimming.undertow", WATER_FIGHT = "swimming.water_fight",
            POP = "under_pressure.pop_the_cork", TREMOR = "under_pressure.tremor";
    static final int UNDER = 60, POP_EVERY = 200;
    static final double POP_REACH = 4, POP_RISE = 0.3, TREMOR_RANGE = 32, BIG = 2;
    private static final net.minecraft.resources.ResourceLocation WATER_SWING_MOD =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core", "water_fight_swing");

    /** Undertow: who is held under, and until what game time. */
    private static final Map<LivingEntity, Long> HELD = new WeakHashMap<>();
    /** Pop the Cork: each player's height last tick, and whether they were in the water (1) or not (0). */
    private static final Map<ServerPlayer, double[]> LAST = new WeakHashMap<>();

    private WaterPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(WaterPerks::onHit);
        NeoForge.EVENT_BUS.addListener(WaterPerks::onTick);
        NeoForge.EVENT_BUS.addListener(WaterPerks::onServerTick);
    }

    /** Undertow. */
    private static void onHit(LivingIncomingDamageEvent e) {
        LivingEntity foe = e.getEntity();
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p || foe == p
                || !p.isInWater() || !foe.isInWater() || foe.getType().is(Tags.EntityTypes.BOSSES) || !NicheActs.real(p)
                || !ExileSkills.has(p, UNDERTOW)) return;
        if (HELD.put(foe, foe.level().getGameTime() + UNDER)==null && foe instanceof ServerPlayer sp)
            FightSync.send(sp,false);
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        if (HELD.isEmpty()) return;
        for (Iterator<Map.Entry<LivingEntity, Long>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Long> held = it.next();
            LivingEntity foe = held.getKey();
            if (!foe.isAlive() || !foe.isInWater() || foe.level().getGameTime() >= held.getValue()) {
                it.remove();
                if (foe instanceof ServerPlayer sp && sp.isAlive()) FightSync.send(sp,false);
                continue;
            }
            Vec3 v = foe.getDeltaMovement();
            foe.setDeltaMovement(v.x, Math.min(v.y, -0.08), v.z);
            foe.hurtMarked = true;
        }
    }

    static boolean canTread(ServerPlayer p) {
        return !HELD.containsKey(p) && ExileSkills.has(p,"swimming.tread_water");
    }

    public static boolean treading(ServerPlayer p) {
        return p.isInWater() && !p.isUnderWater() && !p.isShiftKeyDown() && !p.isPassenger()
                && p.getDeltaMovement().horizontalDistanceSqr()<.01 && canTread(p);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!NicheActs.real(p)) { syncWaterFight(p,false); return; }
        boolean wet = p.isInWater();
        if (wet && p.getDeltaMovement().y<0 && treading(p)) {
            Vec3 v=p.getDeltaMovement();
            p.setDeltaMovement(v.x,0,v.z);
        }
        double[] last = LAST.computeIfAbsent(p, k -> new double[] {p.getY(), 0});
        boolean popped = last[1] > 0 && !wet && p.getY() - last[0] > POP_RISE;
        last[0] = p.getY();
        last[1] = wet ? 1 : 0;
        if (popped && ExileSkills.has(p, POP) && NicheActs.rationed(p, "pop_the_cork", POP_EVERY)) pop(p);
        if (wet && p.tickCount % 40 == 0 && ExileSkills.has(p, TREMOR)) tremor(p);
        syncWaterFight(p, wet && ExileSkills.has(p, WATER_FIGHT));
    }

    /** Keep the unencumbered hand speed in water. Copy only the held weapon's penalties
     * in reverse, leaving haste, wounds, training and equipment on other slots alone. */
    static void syncWaterFight(ServerPlayer p, boolean active) {
        var speed=net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED;
        var atk=p.getAttribute(speed);
        if (atk==null) return;
        if (!active && !atk.hasModifier(WATER_SWING_MOD) && !atk.hasModifier(WATER_BASE) && !atk.hasModifier(WATER_TOTAL)) return;
        double[] adjustment={0,0,1};
        if (active) p.getMainHandItem().forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND,(attr,mod)->{
            if (!attr.equals(speed) || mod.amount()>=0 || !atk.hasModifier(mod.id())) return;
            switch (mod.operation()) {
                case ADD_VALUE -> adjustment[0]-=mod.amount();
                case ADD_MULTIPLIED_BASE -> adjustment[1]-=mod.amount();
                case ADD_MULTIPLIED_TOTAL -> {
                    if (mod.amount()>-1) adjustment[2]/=1+mod.amount();
                }
            }
        });
        restore(atk,WATER_SWING_MOD,adjustment[0],AttributeModifier.Operation.ADD_VALUE);
        restore(atk,WATER_BASE,adjustment[1],AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        restore(atk,WATER_TOTAL,adjustment[2]-1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static final ResourceLocation WATER_BASE=WATER_SWING_MOD.withSuffix("_base");
    private static final ResourceLocation WATER_TOTAL=WATER_SWING_MOD.withSuffix("_total");

    private static void restore(AttributeInstance attr, ResourceLocation id,double amount,AttributeModifier.Operation op) {
        var old=attr.getModifier(id);
        if (old!=null) {
            if (old.amount()==amount && old.operation()==op) return;
            attr.removeModifier(id);
        }
        if (amount!=0) attr.addTransientModifier(new AttributeModifier(id,amount,op));
    }

    private static void pop(ServerPlayer p) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(POP_REACH), m -> m instanceof Enemy && m.isAlive())) {
            Vec3 away = m.position().subtract(p.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) continue;
            away = away.normalize();
            m.knockback(1.2, -away.x, -away.z);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    private static void tremor(ServerPlayer p) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TREMOR_RANGE),
                m -> m.isAlive() && m.isInWater() && m.getBbWidth() >= BIG && m.getDeltaMovement().lengthSqr() > 1e-3)) {
            p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.NOTE_BLOCK_BASEDRUM.value()),
                    SoundSource.HOSTILE, m.getX(), m.getY(), m.getZ(), 0.6F, 0.5F, p.getRandom().nextLong()));
        }
    }
}
