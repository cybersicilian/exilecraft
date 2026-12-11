package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Vampire;
import com.cybersicilian.exile_core.forms.Werewolf;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Verbs for the Afflictions Tinkers prefabs (#3310, docs/progression/ledger/afflictions.csv):
 * <ul>
 *   <li><b>Hunter's Stake</b> ({@link #STAKE_FINISHER}): finishes a weakened vampire or werewolf (at or below
 *       {@value #EXECUTE_THRESHOLD} of max health).</li>
 *   <li><b>Heartseeker</b> ({@link #BLOOD_CHARGED}): fills with blood from vampire feeding (+{@value #FEED_CHARGE}) or
 *       striking living prey (+{@value #HIT_CHARGE}); once full ({@value #MAX_CHARGE}), the next melee hit spends all
 *       charge for a heavy crimson strike and heals the wielder.</li>
 *   <li><b>Hunter's Coat</b> ({@link #BITE_PROOF}): bite-proof — blocks carrier-bite infections ({@link Forms#biteProof})
 *       and Vampirism/Werewolves catching effects ({@code vampirism:sanguinare}, {@code werewolves:lupus_sanguinem}),
 *       and softens vampire/werewolf melee blows.</li>
 *   <li><b>Fur prefabs in beast form</b> ({@link #BEAST_FORM_ARMOR}): fur prefabs stay worn when Werewolves transforms
 *       a player into beast form, via data tags and a transformation-window restore fallback if Werewolves un-equips
 *       them into the inventory or onto the ground.</li>
 * </ul>
 */
public final class AfflictionGear {
    public static final ModifierId STAKE_FINISHER = new ModifierId(ExileTinkers.id("stake_finisher"));
    public static final ModifierId BLOOD_CHARGED = new ModifierId(ExileTinkers.id("blood_charged"));
    public static final ModifierId BITE_PROOF = new ModifierId(ExileTinkers.id("bite_proof"));
    public static final ResourceLocation BLOOD_CHARGE = ExileTinkers.id("blood_charge");

    public static final TagKey<Item> BEAST_FORM_ARMOR =
            TagKey.create(Registries.ITEM, ExileTinkers.id("beast_form_armor"));

    public static final float EXECUTE_THRESHOLD = 0.35f;
    public static final int MAX_CHARGE = 100;
    public static final int FEED_CHARGE = 50;
    public static final int HIT_CHARGE = 20;
    public static final float CHARGED_MULTIPLIER = 1.75f;
    public static final float CHARGED_HEAL = 4.0f;
    public static final float BITE_DAMAGE_FACTOR = 0.75f;

    private static final Set<ResourceLocation> BITE_EFFECTS = Set.of(
            ResourceLocation.fromNamespaceAndPath("vampirism", "sanguinare"),
            ResourceLocation.fromNamespaceAndPath("werewolves", "lupus_sanguinem"));

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
    };

    private static final class BeastWatch {
        boolean wasBeast;
        int restoreTicks;
        final Map<EquipmentSlot, ItemStack> wornFur = new EnumMap<>(EquipmentSlot.class);
    }

    private static final Map<UUID, BeastWatch> WATCH = new ConcurrentHashMap<>();

    private AfflictionGear() {}

    public static void register() {
        Forms.biteProof(AfflictionGear::isBiteProof);
        Vampire.onFed(AfflictionGear::onVampireFed);
        NeoForge.EVENT_BUS.addListener(AfflictionGear::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(AfflictionGear::onEffectApplicable);
        NeoForge.EVENT_BUS.addListener(AfflictionGear::onPlayerTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> WATCH.remove(e.getEntity().getUUID()));
    }

    /** Whether {@code entity} wears bite-proof armour (Hunter's Coat). */
    public static boolean isBiteProof(LivingEntity entity) {
        return Worn.pieces(entity, BITE_PROOF) > 0;
    }

    /** Current blood charge (0..{@value #MAX_CHARGE}) on a Heartseeker stack. */
    public static int bloodCharge(ItemStack stack) {
        if (!hasModifier(stack, BLOOD_CHARGED)) return 0;
        return Math.max(0, Math.min(MAX_CHARGE, ToolStack.from(stack).getPersistentData().getInt(BLOOD_CHARGE)));
    }

    /** Adds {@code delta} blood charge to {@code stack} (clamped to {@code 0..MAX_CHARGE}); returns the new charge. */
    public static int addBloodCharge(ItemStack stack, int delta) {
        if (!hasModifier(stack, BLOOD_CHARGED)) return 0;
        ToolStack tool = ToolStack.from(stack);
        int next = Math.max(0, Math.min(MAX_CHARGE, tool.getPersistentData().getInt(BLOOD_CHARGE) + delta));
        tool.getPersistentData().putInt(BLOOD_CHARGE, next);
        tool.updateStack(stack);
        return next;
    }

    /** Sets blood charge directly on {@code stack} (used by spending and tests). */
    public static void setBloodCharge(ItemStack stack, int charge) {
        if (!hasModifier(stack, BLOOD_CHARGED)) return;
        ToolStack tool = ToolStack.from(stack);
        tool.getPersistentData().putInt(BLOOD_CHARGE, Math.max(0, Math.min(MAX_CHARGE, charge)));
        tool.updateStack(stack);
    }

    /** Whether a tool stack carries {@code modifier}. */
    static boolean hasModifier(ItemStack stack, ModifierId modifier) {
        return !stack.isEmpty() && stack.getItem() instanceof IModifiable
                && ToolStack.isInitialized(stack) && ToolStack.from(stack).getModifierLevel(modifier) > 0;
    }

    /** Feeding as a vampire charges any Heartseeker held in mainhand, offhand, or hotbar. */
    static void onVampireFed(ServerPlayer player) {
        if (hasModifier(player.getMainHandItem(), BLOOD_CHARGED)) {
            addBloodCharge(player.getMainHandItem(), FEED_CHARGE);
            return;
        }
        if (hasModifier(player.getOffhandItem(), BLOOD_CHARGED)) {
            addBloodCharge(player.getOffhandItem(), FEED_CHARGE);
            return;
        }
        for (int i = 0; i < 9; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (hasModifier(st, BLOOD_CHARGED)) {
                addBloodCharge(st, FEED_CHARGE);
                return;
            }
        }
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) {
            // Hunter's Coat softens melee blows from vampires and werewolves.
            if (isBiteProof(victim) && Forms.silverBane(attacker)) {
                event.setAmount(event.getAmount() * BITE_DAMAGE_FACTOR);
            }
            ItemStack weapon = attacker.getMainHandItem();
            // Hunter's Stake: executes a weakened vampire or werewolf.
            if (hasModifier(weapon, STAKE_FINISHER) && Forms.silverBane(victim) && isWeakened(victim)) {
                float finish = Math.max(event.getAmount() * 3.0f, victim.getHealth() + victim.getAbsorptionAmount() + 20.0f);
                event.setAmount(finish);
                if (victim.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5,
                            victim.getZ(), 16, 0.3, 0.4, 0.3, 0.1);
                    level.playSound(null, victim.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0f, 0.8f);
                }
            }
            // Heartseeker: spends full blood charge on a hit, otherwise fills from living blood.
            if (hasModifier(weapon, BLOOD_CHARGED)) {
                int charge = bloodCharge(weapon);
                if (charge >= MAX_CHARGE) {
                    setBloodCharge(weapon, 0);
                    event.setAmount(event.getAmount() * CHARGED_MULTIPLIER);
                    attacker.heal(CHARGED_HEAL);
                    if (victim.level() instanceof ServerLevel level) {
                        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, victim.getX(),
                                victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 12, 0.3, 0.4, 0.3, 0.08);
                        level.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0f, 0.7f);
                    }
                } else if (Vampire.drinkable(victim)) {
                    addBloodCharge(weapon, HIT_CHARGE);
                }
            }
        }
    }

    /** True when {@code victim} is at or below the stake execution threshold. */
    public static boolean isWeakened(LivingEntity victim) {
        return victim.getMaxHealth() > 0f && victim.getHealth() <= victim.getMaxHealth() * EXECUTE_THRESHOLD;
    }

    /** Hunter's Coat blocks Vampirism's Sanguinare and Werewolves' Lupus Sanguinem catching effects. */
    static void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (!isBiteProof(event.getEntity())) return;
        ResourceLocation id = event.getEffectInstance().getEffect().unwrapKey().map(ResourceKey::location).orElse(null);
        if (id != null && BITE_EFFECTS.contains(id)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Keeps fur prefabs worn when Werewolves transforms a player into beast form. */
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        BeastWatch watch = WATCH.computeIfAbsent(player.getUUID(), id -> new BeastWatch());
        boolean beast = Werewolf.beast(player);
        if (!beast) {
            watch.wasBeast = false;
            watch.restoreTicks = 0;
            watch.wornFur.clear();
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack worn = player.getItemBySlot(slot);
                if (worn.is(BEAST_FORM_ARMOR)) watch.wornFur.put(slot, worn.copy());
            }
            return;
        }
        if (!watch.wasBeast) {
            watch.wasBeast = true;
            watch.restoreTicks = 4;
        }
        if (watch.restoreTicks > 0 && !watch.wornFur.isEmpty()) {
            watch.restoreTicks--;
            restoreStrippedFur(player, watch.wornFur);
        }
    }

    /** Re-equips any tracked fur prefab piece that Werewolves stripped into inventory or dropped on transformation. */
    public static void restoreStrippedFur(ServerPlayer player, Map<EquipmentSlot, ItemStack> expected) {
        for (Map.Entry<EquipmentSlot, ItemStack> entry : expected.entrySet()) {
            EquipmentSlot slot = entry.getKey();
            if (!player.getItemBySlot(slot).isEmpty()) continue;
            ItemStack want = entry.getValue();
            if (!want.is(BEAST_FORM_ARMOR)) continue;
            // 1. Check main inventory where Werewolves moves stripped armor.
            boolean restored = false;
            for (int i = 0; i < player.getInventory().items.size(); i++) {
                ItemStack inv = player.getInventory().items.get(i);
                if (ItemStack.isSameItemSameComponents(inv, want)) {
                    player.setItemSlot(slot, inv.copy());
                    player.getInventory().items.set(i, ItemStack.EMPTY);
                    restored = true;
                    break;
                }
            }
            if (restored) continue;
            // 2. Check nearby dropped item entities (if inventory was full on transform).
            List<ItemEntity> drops = player.serverLevel().getEntitiesOfClass(ItemEntity.class,
                    player.getBoundingBox().inflate(4.0), e -> ItemStack.isSameItemSameComponents(e.getItem(), want));
            if (!drops.isEmpty()) {
                ItemEntity drop = drops.get(0);
                player.setItemSlot(slot, drop.getItem().copy());
                drop.discard();
            }
        }
    }
}
