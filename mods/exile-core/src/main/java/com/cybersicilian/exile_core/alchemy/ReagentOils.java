package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The reagent wave's weapon oils (#2190, {@code tools/alchemy_reagents.py}; roster {@code on_hit: {custom: true}}),
 * called from {@link OilVerbs#hit} for each coated hit. Terraria's two missing imbues, and the crab's pinch:
 * <ul>
 *   <li>verdigris (Flask of Ichor): each hit strips {@link #CORRODE_STEP} armour for {@link #CORRODE_TICKS}, up to
 *       {@link #CORRODE_MAX}; metal bodies ({@link #CORRODES_DOUBLE}) lose twice as much.</li>
 *   <li>leaden (Flask of Nanites; litharge's lead): the third hit muddles a creature for {@link #MUDDLE_TICKS}: it turns on
 *       the nearest of its own kind, or wanders off, and won't take any other target while it lasts. Bosses shrug it off.</li>
 *   <li>pinch (crab claw): each hit has a {@link #PINCH_CHANCE} chance per grade to make a creature drop what it holds.</li>
 * </ul>
 */
public final class ReagentOils {
    static final double CORRODE_STEP = 1, CORRODE_MAX = 10, MUDDLE_KIN_RANGE = 8;
    static final int CORRODE_TICKS = 160, MUDDLE_TICKS = 80, LEADEN_HITS = 3;
    static final float PINCH_CHANCE = 0.15f;
    /** Bodies of metal: verdigris strips them twice as fast (iron golems; machines as they come). */
    public static final TagKey<EntityType<?>> CORRODES_DOUBLE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "corrodes_double"));
    private static final ResourceLocation CORRODE_ID = AlchemyEffects.modifierId("verdigris_corrode");

    /** Corroded creatures: the game tick their armour comes back. */
    private static final Map<LivingEntity, Long> CORRODED = new WeakHashMap<>();
    /** Creatures hit with leaden oil: hits so far. */
    private static final Map<LivingEntity, Integer> LEADED = new WeakHashMap<>();
    /** Muddled creatures: the game tick they come to. */
    private static final Map<Mob, Long> MUDDLED = new WeakHashMap<>();

    private ReagentOils() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(ReagentOils::tick);
        NeoForge.EVENT_BUS.addListener(ReagentOils::onTarget);
    }

    /** One coated hit; does nothing for an oil not of this wave. */
    static void hit(LivingEntity attacker, LivingEntity target, AlchemyComponents.Coating coating) {
        switch (coating.effect()) {
            case "verdigris_oil" -> corrode(target);
            case "leaden_oil" -> lead(target);
            case "pinch_oil" -> pinch(target, coating.grade());
            default -> {}
        }
    }

    private static void corrode(LivingEntity target) {
        AttributeInstance armor = target.getAttribute(Attributes.ARMOR);
        if (armor == null) return;
        AttributeModifier old = armor.getModifier(CORRODE_ID);
        double step = target.getType().is(CORRODES_DOUBLE) ? 2 * CORRODE_STEP : CORRODE_STEP;
        double amount = Math.max(-CORRODE_MAX, (old == null ? 0 : old.amount()) - step);
        armor.addOrUpdateTransientModifier(new AttributeModifier(CORRODE_ID, amount, AttributeModifier.Operation.ADD_VALUE));
        CORRODED.put(target, target.level().getGameTime() + CORRODE_TICKS);
    }

    private static void lead(LivingEntity target) {
        if (!(target instanceof Mob m) || m.getType().is(Tags.EntityTypes.BOSSES)) return;
        int n = LEADED.merge(m, 1, Integer::sum);
        if (n < LEADEN_HITS) return;
        LEADED.remove(m);
        MUDDLED.put(m, m.level().getGameTime() + MUDDLE_TICKS);
        Mob kin = m.level().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(MUDDLE_KIN_RANGE),
                        o -> o != m && o.isAlive() && o.getType() == m.getType())
                .stream().min(Comparator.comparingDouble(o -> o.distanceToSqr(m))).orElse(null);
        m.setTarget(kin);
        if (kin == null && m instanceof PathfinderMob pm) {
            Vec3 to = DefaultRandomPos.getPos(pm, 8, 4);
            if (to != null) pm.getNavigation().moveTo(to.x, to.y, to.z, 1.0);
        }
    }

    private static void pinch(LivingEntity target, int grade) {
        if (!(target instanceof Mob m) || m.getType().is(Tags.EntityTypes.BOSSES) || m.getRandom().nextFloat() >= PINCH_CHANCE * grade) return;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack held = m.getItemBySlot(slot);
            if (held.isEmpty()) continue;
            m.spawnAtLocation(held.copy());
            m.setItemSlot(slot, ItemStack.EMPTY);
            m.level().playSound(null, m.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.HOSTILE, 0.8f, 0.6f);
            return;
        }
    }

    /** A muddled creature takes only its own kind as a target. */
    private static void onTarget(LivingChangeTargetEvent e) {
        if (MUDDLED.isEmpty() || !(e.getEntity() instanceof Mob m)) return;
        Long until = MUDDLED.get(m);
        if (until == null || until <= m.level().getGameTime()) return;
        LivingEntity to = e.getNewAboutToBeSetTarget();
        if (to != null && to.getType() != m.getType()) e.setCanceled(true);
    }

    /** Once a second: corroded armour comes back, muddled creatures come to. */
    private static void tick(EntityTickEvent.Post e) {
        if ((CORRODED.isEmpty() && MUDDLED.isEmpty()) || !(e.getEntity() instanceof LivingEntity l)
                || !(l.level() instanceof ServerLevel level) || l.tickCount % 20 != 0) return;
        long now = level.getGameTime();
        Long corroded = CORRODED.get(l);
        if (corroded != null && corroded <= now) {
            CORRODED.remove(l);
            AttributeInstance armor = l.getAttribute(Attributes.ARMOR);
            if (armor != null) armor.removeModifier(CORRODE_ID);
        }
        if (l instanceof Mob m) {
            Long muddled = MUDDLED.get(m);
            if (muddled != null && muddled <= now) {
                MUDDLED.remove(m);
                if (m.getTarget() != null && m.getTarget().getType() == m.getType()) m.setTarget(null);
            }
        }
    }
}
