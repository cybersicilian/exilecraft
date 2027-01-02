package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.combat.WieldRules;
import com.cybersicilian.exile.rules.combat.WieldRules.Wield;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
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
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Only melee recovery changes with handling. Bow sway and gun handling have their own aim model. */
public final class Wielding {
    static final TagKey<Item> ARCHERY = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/archery"));
    static final ResourceLocation SPEED = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "wield_slow");

    private static final Map<UUID, Held> HELD = new HashMap<>();
    private record Held(ItemStack stack, boolean slowed) {}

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
        if (skill == null || skill == Skill.ARCHERY || skill == Skill.GUNNERY) return Wield.FINE;
        int ease = (int) Math.floor(Math.max(0.0,
                com.cybersicilian.exile_core.skills.SkillStats.hook(player, com.cybersicilian.exile_core.skills.SkillStats.WIELD_EASE)) + 1e-6);
        return WieldRules.assess(WieldLevels.rating(stack), ExileXp.of(player).level(skill) + ease, CombatConfig.wield());
    }

    /** Refresh on a hand change and once per second for practice and equipment bonuses. */
    public static void refresh(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        Held prev = HELD.get(player.getUUID());
        if (prev != null && prev.stack() == held && player.tickCount % 20 != 0) return;
        Wield w = assess(player, held);
        setSpeed(player.getAttribute(Attributes.ATTACK_SPEED), w.speedModifier());
        if (w.slowed() && (prev == null || !prev.slowed() || prev.stack().getItem() != held.getItem())) {
            player.playNotifySound(SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6f, 0.6f);
            Cue.glance(player, Cue.hands(player), Cue.Gauge.PROGRESS, w.attackSpeed(), held);
        }
        HELD.put(player.getUUID(), new Held(held, w.slowed()));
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

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer p) refresh(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        HELD.remove(event.getEntity().getUUID());
    }
}
