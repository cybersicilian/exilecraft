package com.cybersicilian.exile_core.combat.client;

import com.cybersicilian.exile.rules.AimSpread;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.anim.HeldCondition;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.anim.client.SoundMoves;
import com.cybersicilian.exile_core.combat.AimSync;
import com.cybersicilian.exile_core.event.CombatEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Combat and magic on the body (docs/animation.md, lane 3, #2885): the local player's ranged and guarded actions as
 * {@link Moves} moments and conditions, each blow with its wind-up. Bows nock, hold and loose; crossbows crank, latch
 * and loose; thrown weapons cock and release, light throwables flick; shields brace, hold and jolt. The aim's room by
 * skill ({@link AimSpread}, the crosshair ring of {@link AimSway}) also shows on the body: a novice's readied aim
 * sways ({@code combat/aim_shaky}), a middling one wavers ({@code combat/aim_unsteady}), a steady one holds still.
 * Guns, Iron's casts and the Vampirism and Werewolves afflictions have their own adapters, started here when their
 * mod is loaded.
 */
public final class CombatMoves {
    /** Aim spread, in degrees, from which the body sways, and from which it wavers. */
    static final double SHAKY = 3.5, UNSTEADY = 1.0;
    /** The least bow power that looses an arrow (vanilla's), and the trident's least wind-up in ticks. */
    static final float LOOSE = 0.1F;
    static final int TRIDENT_THROW = TridentItem.THROW_THRESHOLD_TIME;

    private static final HeldCondition BOW = new HeldCondition("combat/bow_draw"),
            CRANK = new HeldCondition("combat/crossbow_crank"), THROW = new HeldCondition("combat/throw_windup"),
            SHIELD = new HeldCondition("combat/shield_raised"), SWAY = new HeldCondition("combat/aim_shaky"),
            WAVER = new HeldCondition("combat/aim_unsteady");
    /** Ticks the current use has run, read the tick before it ends. */
    private static int lastUseTicks;
    /** Whether a gun is aimed down its sights; set by the gun adapter. */
    private static boolean gunAimed;

    private CombatMoves() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CombatMoves::onTick);
        NeoForge.EVENT_BUS.addListener(CombatMoves::onUse);
        SoundMoves.on(SoundEvents.SHIELD_BLOCK.getLocation(), "combat/shield_jolt", LocalPlayer::isBlocking);
        // A worn gun's misfire and a wet flintlock's both click with the dispenser's fail (GunWear, NtglGunsmithing).
        SoundMoves.on(SoundEvents.DISPENSER_FAIL.getLocation(), "combat/gun_jam", CombatMoves::holdsGun);
        ModList mods = ModList.get();
        if (mods.isLoaded("ntgl")) com.cybersicilian.exile_core.compat.guns.client.NtglMoves.init();
        if (mods.isLoaded("irons_spellbooks")) com.cybersicilian.exile_core.compat.client.IronsCastMoves.init();
        if (mods.isLoaded("vampirism") || mods.isLoaded("werewolves")) {
            com.cybersicilian.exile_core.compat.client.AfflictionMoves.init(mods.isLoaded("vampirism"), mods.isLoaded("werewolves"));
        }
    }

    /** The gun adapter says whether the sights are up, which is when a gun's aim sways on the body. */
    public static void gunAimed(boolean aimed) {
        gunAimed = aimed;
    }

    static boolean holdsGun(LocalPlayer p) {
        return CombatEvents.isGun(p.getMainHandItem()) || CombatEvents.isGun(p.getOffhandItem());
    }

    private static void onTick(ClientTickEvent.Post e) {
        LocalPlayer p = Minecraft.getInstance().player;
        ItemStack using = p != null && p.isUsingItem() ? p.getUseItem() : ItemStack.EMPTY;
        Item item = using.getItem();
        boolean drawing = item instanceof BowItem, cranking = item instanceof CrossbowItem, cocked = item instanceof TridentItem;
        if (BOW.set(drawing)) {
            if (drawing) Moves.moment("combat/bow_nock");
            else if (BowItem.getPowerForTime(lastUseTicks) >= LOOSE && p != null && p.getMainHandItem().getItem() instanceof BowItem) {
                Moves.moment("combat/bow_loose");
            }
        }
        if (CRANK.set(cranking) && !cranking && p != null && CrossbowItem.isCharged(p.getMainHandItem())) Moves.moment("combat/crossbow_latch");
        if (THROW.set(cocked) && !cocked && lastUseTicks >= TRIDENT_THROW) Moves.moment("combat/throw_release");
        boolean guarding = !using.isEmpty() && using.canPerformAction(ItemAbilities.SHIELD_BLOCK);
        if (SHIELD.set(guarding) && guarding) Moves.moment("combat/shield_brace");
        lastUseTicks = p != null && p.isUsingItem() ? p.getTicksUsingItem() : 0;
        double spread = p == null ? 0 : spread(p);
        SWAY.set(spread >= SHAKY);
        WAVER.set(spread >= UNSTEADY && spread < SHAKY);
    }

    /** The readied weapon's aim spread in degrees, as the crosshair ring draws it; 0 when nothing is readied or held true. */
    static double spread(LocalPlayer p) {
        Skill skill = AimSway.readied(p);
        if (skill == null || skill == Skill.GUNNERY && !gunAimed) return 0;
        if (skill == Skill.ARCHERY && AimSync.clientHoldsBreath() && p.isUsingItem() && p.getUseItem().getItem() instanceof BowItem
                && BowItem.getPowerForTime(p.getTicksUsingItem()) >= 1.0F) return 0;   // a full draw, held
        return AimSpread.degrees(AimSync.clientLevel(skill));
    }

    /** A charged crossbow's shot and a light throwable's flick are instant uses: they fire on the click. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!e.getLevel().isClientSide() || e.getEntity() != Minecraft.getInstance().player) return;
        ItemStack stack = e.getItemStack();
        Item item = stack.getItem();
        if (item instanceof CrossbowItem) {
            if (CrossbowItem.isCharged(stack)) Moves.moment("combat/crossbow_loose");
        } else if (item instanceof ProjectileItem && !(item instanceof TridentItem) && !(item instanceof ArrowItem)
                && !(item instanceof FireChargeItem)) {
            Moves.moment("combat/throw_flick");
        }
    }
}
