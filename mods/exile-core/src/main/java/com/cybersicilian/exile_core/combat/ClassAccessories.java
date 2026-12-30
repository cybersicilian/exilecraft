package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The class accessories (docs/progression/combat-classes.md, #2985): four Exile Core items worn in the accessory pool,
 * each with one verb. What does the verb is a worn-item tag ({@code #exile_core:class_accessory/<verb>}), so another
 * accessory can share it; the items are in {@code #exile_core:accessories}, so the pool takes them.
 * <ul>
 *   <li>Weighted pommel (lead, Act 2): a sneaking melee hit is a pommel strike that breaks the foe's cast or
 *       charge-up ({@link #interrupt}) and keeps it broken for {@link #BROKEN_TICKS}.</li>
 *   <li>Challenge gorget (bronze, Act 3): a blow you block turns its attacker onto you for {@link #TAUNT_TICKS}; it
 *       can't pick another target until then ({@link #challenge}).</li>
 *   <li>Fletcher's satchel (hide, Act 1): {@link FletchersSatchel}.</li>
 *   <li>Knife bandolier (leather, Act 2): {@link KnifeBandolier}.</li>
 * </ul>
 * Bosses keep their blows: Frontier bosses wind up with their own timers, which no pommel touches.
 */
public final class ClassAccessories {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    public static final DeferredItem<Item> WEIGHTED_POMMEL = accessory("weighted_pommel");
    public static final DeferredItem<Item> CHALLENGE_GORGET = accessory("challenge_gorget");
    public static final DeferredItem<Item> FLETCHERS_SATCHEL = accessory("fletchers_satchel");
    public static final DeferredItem<Item> KNIFE_BANDOLIER = accessory("knife_bandolier");

    /** Worn, these do the verb: the pommel strike, the challenge, arrows coming back, knives thrown from the belt. */
    public static final TagKey<Item> POMMEL = verb("pommel_strike"), GORGET = verb("challenge"),
            SATCHEL = verb("arrow_return"), BANDOLIER = verb("knife_draw");

    /** How long a pommel strike keeps a wind-up broken, and how long a challenge holds the attacker. */
    static final int BROKEN_TICKS = 40, TAUNT_TICKS = 100;

    /** A challenged mob: who challenged it (weakly: a player who leaves frees it), until when. */
    private record Taunt(WeakReference<Player> by, long until) {}

    private static final Map<LivingEntity, Long> BROKEN = new WeakHashMap<>();
    private static final Map<Mob, Taunt> TAUNTS = new WeakHashMap<>();

    private ClassAccessories() {}

    private static DeferredItem<Item> accessory(String id) {
        return ITEMS.register(id, () -> new Described(new Item.Properties().stacksTo(1)));
    }

    private static TagKey<Item> verb(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "class_accessory/" + path));
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ClassAccessoriesGameTest.class));
        NeoForge.EVENT_BUS.addListener(ClassAccessories::onHit);
        NeoForge.EVENT_BUS.addListener(ClassAccessories::keepBroken);
        NeoForge.EVENT_BUS.addListener(ClassAccessories::onBlock);
        NeoForge.EVENT_BUS.addListener(ClassAccessories::holdTaunt);
        FletchersSatchel.init();
        KnifeBandolier.init(modBus);
    }

    /** The pommel strike: a sneaking player's own melee hit, with a pommel worn. */
    static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p
                || !p.isCrouching() || !NicheActs.wears(p, POMMEL)) return;
        LivingEntity foe = e.getEntity();
        if (!interrupt(foe)) return;
        BROKEN.put(foe, foe.level().getGameTime() + BROKEN_TICKS);
        foe.level().playSound(null, foe.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 1.8f);
    }

    /**
     * Breaks what {@code foe} winds up: a drawn bow or crossbow, a trident held back, food half eaten (a raised shield
     * stays up: that is a block, not a charge-up), an illager's spell, a creeper's fuse. True when there was one.
     */
    public static boolean interrupt(LivingEntity foe) {
        boolean broke = false;
        if (foe.isUsingItem() && foe.getUseItem().getUseAnimation() != UseAnim.BLOCK
                && !com.cybersicilian.exile_core.skills.ResiliencePerks.gritHolds(foe)
                && !com.cybersicilian.exile_core.skills.Coaching.protectedCharge(foe)) {
            foe.stopUsingItem();
            broke = true;
        }
        if (foe instanceof Creeper creeper && creeper.getSwellDir() > 0) {
            creeper.setSwellDir(-1);
            broke = true;
        }
        if (foe instanceof SpellcasterIllager caster && caster.isCastingSpell()) {
            // Stopping the running goals drops the wind-up, as Counterspell does; the spell's own cooldown still runs.
            caster.goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning).toList().forEach(WrappedGoal::stop);
            broke = true;
        }
        return broke;
    }

    /** A broken wind-up stays broken a moment: whatever the foe starts again in that time is broken too. */
    static void keepBroken(EntityTickEvent.Pre e) {
        if (BROKEN.isEmpty() || !(e.getEntity() instanceof LivingEntity foe)) return;
        Long until = BROKEN.get(foe);
        if (until == null) return;
        if (until < foe.level().getGameTime()) BROKEN.remove(foe);
        else interrupt(foe);
    }

    static void onBlock(LivingShieldBlockEvent e) {
        if (e.getBlocked() && e.getEntity() instanceof ServerPlayer p && e.getDamageSource().getEntity() instanceof Mob attacker) {
            challenge(p, attacker);
        }
    }

    /** The challenge: with a gorget worn, {@code attacker} (whose blow {@code p} blocked) turns onto p and stays. */
    public static boolean challenge(ServerPlayer p, Mob attacker) {
        if (!NicheActs.wears(p, GORGET) || attacker.isAlliedTo(p) || p.isSpectator() || p.isCreative()) return false;
        TAUNTS.remove(attacker);
        attacker.setTarget(p);
        TAUNTS.put(attacker, new Taunt(new WeakReference<>(p), p.level().getGameTime() + TAUNT_TICKS));
        return true;
    }

    /** A challenged mob can't change its target from the challenger until the challenge runs out. */
    static void holdTaunt(LivingChangeTargetEvent e) {
        if (TAUNTS.isEmpty() || !(e.getEntity() instanceof Mob mob)) return;
        Taunt t = TAUNTS.get(mob);
        if (t == null) return;
        Player by = t.by().get();
        if (by == null || !by.isAlive() || by.isRemoved() || t.until() < mob.level().getGameTime()) {
            TAUNTS.remove(mob);
            return;
        }
        if (e.getNewAboutToBeSetTarget() != by) e.setCanceled(true);
    }

    /** An accessory whose tooltip says its verb ({@code item.exile_core.<id>.desc}). */
    static final class Described extends Item {
        Described(Properties props) { super(props); }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        }
    }
}
