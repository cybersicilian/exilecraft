package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.combat.WieldRules;
import com.cybersicilian.exile.rules.combat.WieldRules.Wield;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.enchanting.GetEnchantmentLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Gear asks for skill (design bible: Combat skills, the bestiary and the map). The weapon in a player's main hand
 * is checked against their skill in its class: above it, the weapon swings slower (a transient attack speed
 * modifier) and misses its special effects (its enchantments read as none), and the player is told once. A weapon in
 * the offhand is checked too: it does not swing, so only its effects go (#241).
 * <p>
 * The enchantment half works by identity. {@link GetEnchantmentLevelEvent} names the stack but not its holder, so the
 * held stack is put in a weak identity set while its effects are off and taken out when the hand or the skill
 * changes. Nothing is written to the item, so a stack that leaves the hand is whole again and nothing persists.
 * Tinkers modifiers and Apotheosis affixes are not enchantments and are not touched here; {@link #effectsOff} is the
 * test their bridges ask (Exile Tinkers' Wield*Mixin, #2945). The check runs at the start of the player's tick, before
 * the game collects the hands' attribute modifiers, so a weapon taken up underskilled brings no modifier or affix
 * attributes either; they come back when it next changes hands after the skill catches up.
 */
public final class Wielding {
    static final TagKey<Item> ARCHERY = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/archery"));
    static final ResourceLocation SPEED = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "wield_slow");

    /** Stacks whose enchantments are off. Weak, by identity (ItemStack does not override equals). */
    private static final Set<ItemStack> EFFECTS_OFF = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Map<UUID, Held> HELD = new HashMap<>();

    private record Held(ItemStack stack, boolean under, ItemStack off) {}

    /** True while this stack is held by a player too unskilled for it: its special effects should read as none. */
    public static boolean effectsOff(ItemStack stack) {
        return EFFECTS_OFF.contains(stack);
    }

    /** The combat skill a held item belongs to: Warrior for a melee weapon, Archery for a bow, Gunnery for a gun. */
    public static Skill classOf(ItemStack stack) {
        Skill melee = CombatEvents.classOf(stack);
        if (melee != null) return melee;
        if (stack.is(ARCHERY)) return Skill.ARCHERY;
        return CombatEvents.isGun(stack) ? Skill.GUNNERY : null;
    }

    /** What the held stack costs this player right now. */
    public static Wield assess(ServerPlayer player, ItemStack stack) {
        Skill skill = stack.isEmpty() ? null : classOf(stack);
        if (skill == null) return Wield.FINE;
        int ease = (int) Math.floor(Math.max(0.0,
                com.cybersicilian.exile_core.skills.SkillStats.hook(player, com.cybersicilian.exile_core.skills.SkillStats.WIELD_EASE)) + 1e-6);
        return WieldRules.assess(WieldLevels.required(stack), ExileXp.of(player).level(skill) + ease, CombatConfig.wield());
    }

    /** Re-checks the player's hands when either changed, and once a second for skill levels gained since. */
    public static void refresh(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        Held prev = HELD.get(player.getUUID());
        if (prev != null && prev.stack() == held && prev.off() == off && player.tickCount % 20 != 0) return;
        Wield w = assess(player, held);
        if (prev != null && prev.stack() != held && prev.stack() != off) EFFECTS_OFF.remove(prev.stack());
        if (prev != null && prev.off() != off && prev.off() != held) EFFECTS_OFF.remove(prev.off());
        if (!off.isEmpty()) {
            if (assess(player, off).effectsOff()) EFFECTS_OFF.add(off); else EFFECTS_OFF.remove(off);
        }
        if (!held.isEmpty()) {
            if (w.effectsOff()) EFFECTS_OFF.add(held); else EFFECTS_OFF.remove(held);
        }
        // A bow's attack speed only swings the bow as a club; its draw is not slowed.
        setSpeed(player.getAttribute(Attributes.ATTACK_SPEED), classOf(held) == Skill.ARCHERY || classOf(held) == Skill.GUNNERY ? 0 : w.speedModifier());
        boolean toldAlready = prev != null && prev.under() && prev.stack().getItem() == held.getItem();
        if (w.underskilled() && !toldAlready) tell(player, held, w);
        HELD.put(player.getUUID(), new Held(held, w.underskilled(), off));
    }

    private static void setSpeed(AttributeInstance inst, double amount) {
        if (inst == null) return;
        if (amount >= 0) {
            inst.removeModifier(SPEED);
            return;
        }
        AttributeModifier old = inst.getModifier(SPEED);
        if (old != null && Math.abs(old.amount() - amount) < 1e-6) return;
        inst.addOrUpdateTransientModifier(new AttributeModifier(SPEED, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void tell(ServerPlayer player, ItemStack held, Wield w) {
        // Felt, not read: too heavy to use at all knocks; merely strained is a dull clank. A dial at the hands, with
        // the weapon in its face, fills to the share of the need the player's skill meets; the tooltip and Ledger
        // say the level it needs.
        if (w.effectsOff()) Cue.no(player, Why.UNSKILLED);
        else player.playNotifySound(SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6f, 0.6f);
        int ease = (int) Math.floor(Math.max(0.0,
                com.cybersicilian.exile_core.skills.SkillStats.hook(player, com.cybersicilian.exile_core.skills.SkillStats.WIELD_EASE)) + 1e-6);
        int have = ExileXp.of(player).level(classOf(held)) + ease;
        Cue.glance(player, Cue.hands(player), Cue.Gauge.PROGRESS, (double) have / Math.max(1, have + w.gap()), held);
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer p) refresh(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Held gone = HELD.remove(event.getEntity().getUUID());
        if (gone != null) {
            EFFECTS_OFF.remove(gone.stack());
            EFFECTS_OFF.remove(gone.off());
        }
    }

    @SubscribeEvent
    public void onEnchantments(GetEnchantmentLevelEvent event) {
        if (EFFECTS_OFF.contains(event.getStack())) event.getEnchantments().removeIf(holder -> true);
    }
}
