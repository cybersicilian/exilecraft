package com.cybersicilian.exile_core.body.compat;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.body.BodyBackend;
import ichttt.mods.firstaid.api.damagesystem.AbstractDamageablePart;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.api.medicine.MedicineUseContext;
import ichttt.mods.firstaid.common.util.CommonUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;

/**
 * Part health stored in First Aid New's damage model (Design tab: redundancy table, Health: First Aid New). First Aid
 * keeps eight parts; Core's six map onto them, a leg being First Aid's leg plus foot. Only loaded when the
 * {@code firstaid} mod is present: nothing outside this package names a First Aid class.
 * <p>
 * Uses the public API ({@code ichttt.mods.firstaid.api}, LGPL-2.1) plus two static helpers from
 * {@code common.util.CommonUtils}, the only way the mod exposes a player's model and its death check.
 */
public final class FirstAidBackend implements BodyBackend {
    public static final String MODID = "firstaid";

    private FirstAidBackend() {}

    /** Called only after {@code ModList.isLoaded("firstaid")}. */
    public static BodyBackend create() { return new FirstAidBackend(); }

    private static AbstractPlayerDamageModel model(ServerPlayer player) {
        return CommonUtils.getDamageModel(player);
    }

    /** First Aid's parts for one of ours; the first is the main one (it takes Vitality and damage first). */
    private static EnumPlayerPart[] parts(BodyPart p) {
        return switch (p) {
            case HEAD -> new EnumPlayerPart[] {EnumPlayerPart.HEAD};
            case TORSO -> new EnumPlayerPart[] {EnumPlayerPart.BODY};
            case LEFT_ARM -> new EnumPlayerPart[] {EnumPlayerPart.LEFT_ARM};
            case RIGHT_ARM -> new EnumPlayerPart[] {EnumPlayerPart.RIGHT_ARM};
            case LEFT_LEG -> new EnumPlayerPart[] {EnumPlayerPart.LEFT_LEG, EnumPlayerPart.LEFT_FOOT};
            case RIGHT_LEG -> new EnumPlayerPart[] {EnumPlayerPart.RIGHT_LEG, EnumPlayerPart.RIGHT_FOOT};
        };
    }

    @Override
    public boolean cool(ServerPlayer player) {
        return model(player) instanceof com.cybersicilian.exile_core.body.AcuteInjury injury && injury.exile$cool(player);
    }

    @Override public boolean present() { return true; }

    @Override
    public BodyHealth read(ServerPlayer player) {
        AbstractPlayerDamageModel model = model(player);
        if (model == null) return null;
        BodyHealth body = new BodyHealth();
        for (BodyPart p : BodyPart.values()) {
            float health = 0;
            int max = 0;
            for (EnumPlayerPart fa : parts(p)) {
                AbstractDamageablePart part = model.getFromEnum(fa);
                health += part.currentHealth;
                max += part.getMaxHealth();
            }
            body.set(p, health, max);
        }
        return body;
    }

    @Override
    public void finishDeath(ServerPlayer player, DamageSource source) {
        // First Aid intercepts setHealth. Use its own direct path to avoid a second damage distribution.
        CommonUtils.killPlayerDirectly(player, source);
    }

    @Override
    public void damage(ServerPlayer player, BodyPart part, float amount, DamageSource source) {
        AbstractPlayerDamageModel model = model(player);
        if (model == null) {
            player.hurt(source, amount);
            return;
        }
        float left = amount;
        for (EnumPlayerPart fa : parts(part)) {
            if (left <= 0) break;
            left = model.getFromEnum(fa).damage(left, player, false);
        }
        model.scheduleResync();
        // First Aid's isDead is also true for a player who has already died, so a hurt landing in the tick of a death
        // would kill them a second time (a second death message, body and grave).
        if (player.isAlive() && model.isDead(player)) CommonUtils.killPlayer(model, player, source);
    }

    @Override
    public float heal(ServerPlayer player, BodyPart part, float amount) {
        AbstractPlayerDamageModel model = model(player);
        if (model == null) return 0;
        float left = amount;
        for (EnumPlayerPart fa : parts(part)) {
            if (left <= 0) break;
            left = model.getFromEnum(fa).heal(left, player, false);
        }
        model.scheduleResync();
        return amount - Math.max(0, left);
    }

    @Override
    public void setMax(ServerPlayer player, BodyPart part, int max) {
        AbstractPlayerDamageModel model = model(player);
        if (model == null) return;
        EnumPlayerPart[] fa = parts(part);
        int others = 0;
        for (int i = 1; i < fa.length; i++) others += model.getFromEnum(fa[i]).getMaxHealth();
        AbstractDamageablePart main = model.getFromEnum(fa[0]);
        int target = Math.max(2, max - others);
        if (main.getMaxHealth() == target) return;
        float missing = main.getMaxHealth() - main.currentHealth;
        main.setMaxHealth(target);
        main.currentHealth = Math.max(0, Math.min(main.getMaxHealth(), main.getMaxHealth() - missing));
        model.scheduleResync();
    }

    @Override
    public boolean downed(ServerPlayer player) {
        return recovery(player) != null;
    }

    private static ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel recovery(ServerPlayer player) {
        return model(player) instanceof ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel m
                && m.canGiveUp() && m.getUnconsciousTicks() > 0 ? m : null;
    }

    @Override
    public boolean revive(ServerPlayer player) {
        var m = recovery(player);
        if (m == null) return false;
        m.revivePlayer(player);
        m.scheduleResync();
        return true;
    }

    /**
     * Core's brews in place of First Aid's medicines (#1796): the same pain state, through First Aid's own medicine
     * context, so its HUD drops, pain suppression, addiction and withdrawal follow as if its item had been used.
     */
    @Override
    public boolean medicate(ServerPlayer player, Medicine medicine) {
        AbstractPlayerDamageModel model = model(player);
        if (model == null) return false;
        MedicineUseContext use = new MedicineUseContext(player, player.level(), ItemStack.EMPTY, model);
        switch (medicine) {
            case PAINKILLER -> use.queuePainkillerActivation();
            case MORPHINE -> use.queueMorphineActivation();
            case ADRENALINE -> use.applyAdrenalineInjection();
        }
        model.scheduleResync();
        return true;
    }
}
