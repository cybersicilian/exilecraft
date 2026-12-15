package com.cybersicilian.exile_tinkers.modifier.metal;

import com.cybersicilian.exile.rules.gear.MetalVerbs;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Nickel's trait, Disarming (Act 7, #3511): nickel is the pack's magnet metal (material-roles.md, Ian #1386), and a
 * nickel head is a magnet swung. A fully charged hit on a mob pulls what it holds out of its hand: for
 * {@link MetalVerbs#DISARM_TICKS} ticks it fights empty-handed (an archer has no bow, a brute no axe), then the weapon
 * is back in its grip. A mob that dies disarmed has its weapon back first, so its drops are what they would have been
 * and nothing is taken from it. Bosses and players keep their grip.
 *
 * <p>Not Tinkers' Magnetic (iron's and the Gnome King's gold: it gathers dropped items), Denting (takes armour off a
 * foe's count) or the Arc Wand's Magnetise (bends arrows into a foe): nothing else empties a foe's hand. The held
 * weapon is kept here, on the server, and is lost if the mob is unloaded in those five seconds.
 */
public final class DisarmingModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    private record Held(ItemStack weapon, long until) {}

    /** Disarmed mobs and what was pulled from them; server thread only. */
    private static final Map<Mob, Held> DISARMED = new WeakHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DisarmingModifier::onServerTick);
        NeoForge.EVENT_BUS.addListener(DisarmingModifier::onDeath);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target instanceof Mob mob && !mob.level().isClientSide && mob.isAlive() && context.isFullyCharged()
                && !context.isExtraAttack() && damageDealt > 0.0F) {
            disarm(mob);
        }
    }

    /** Whether {@code mob} has a weapon out of its hand. */
    static boolean disarmed(Mob mob) {
        return DISARMED.containsKey(mob);
    }

    /** Pulls what {@code mob} holds out of its main hand; false when it holds nothing, is a boss or is disarmed already. */
    static boolean disarm(Mob mob) {
        ItemStack weapon = mob.getMainHandItem();
        if (weapon.isEmpty() || disarmed(mob) || mob.getType().is(Tags.EntityTypes.BOSSES)) return false;
        DISARMED.put(mob, new Held(weapon.copy(), mob.level().getGameTime() + MetalVerbs.DISARM_TICKS));
        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        mob.level().playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
        return true;
    }

    /** Puts the weapon back in {@code mob}'s hand, unless it has picked up another meanwhile. */
    private static void rearm(Mob mob, Held held) {
        if (mob.getMainHandItem().isEmpty()) mob.setItemSlot(EquipmentSlot.MAINHAND, held.weapon());
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (DISARMED.isEmpty()) return;
        for (Iterator<Map.Entry<Mob, Held>> it = DISARMED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, Held> e = it.next();
            Mob mob = e.getKey();
            if (mob == null || !mob.isAlive()) {
                it.remove();
            } else if (!MetalVerbs.holds(mob.level().getGameTime(), e.getValue().until())) {
                it.remove();
                rearm(mob, e.getValue());
            }
        }
    }

    /** A mob that dies disarmed takes its weapon back first, so its equipment drops as it always would. */
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide) {
            Held held = DISARMED.remove(mob);
            if (held != null) rearm(mob, held);
        }
    }
}
