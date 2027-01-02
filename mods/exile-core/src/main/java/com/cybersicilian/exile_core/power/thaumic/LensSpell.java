package com.cybersicilian.exile_core.power.thaumic;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.Circles;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.Origin;
import com.cybersicilian.exile_core.spellcraft.deck.Sentries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Each adapter captures a single spell. Only the server reads the template or resolves the effect. */
public record LensSpell(ItemStack template, String name, int cost, int circle, int cooldown, Delivery delivery,
                        Cast cast) {
    public enum Delivery { HIT, SELF, PROJECTILE, END }
    @FunctionalInterface public interface Cast {
        boolean fire(ServerPlayer caster, Origin origin);
    }

    public static CompoundTag copy(ServerPlayer player, ItemStack held) {
        if (!player.mayBuild() || player.isSpectator()) return null;
        var spell = selected(player, held);
        if (spell == null || !CircleGate.mayWrite(player, spell.circle) || !CircleGate.mayCast(player, spell.circle))
            return null;
        var data = new CompoundTag();
        data.put("template", spell.template.save(player.registryAccess()));
        data.putString("Title", spell.name);
        data.putUUID("Author", player.getUUID());
        return data;
    }

    public static LensSpell load(ServerLevel level, CompoundTag data) {
        if (!data.hasUUID("Author")) return null;
        if (!(level.getPlayerByUUID(data.getUUID("Author")) instanceof ServerPlayer author)) return null;
        return restore(author, data);
    }

    static LensSpell restore(ServerPlayer author, CompoundTag data) {
        if (!author.mayBuild() || author.isSpectator() || !data.hasUUID("Author")
                || !author.getUUID().equals(data.getUUID("Author"))) return null;
        var spell = read(ItemStack.parseOptional(author.registryAccess(), data.getCompound("template")), author);
        if (spell == null) return null;
        if (!author.isCreative() && (CircleGate.reach(author, spell.circle, Skill.ARCANA)
                == Circles.Reach.BEYOND
                || CircleGate.reach(author, spell.circle, Skill.CHANNELING)
                == Circles.Reach.BEYOND)) return null;
        return spell;
    }

    public static LensSpell selected(ServerPlayer player, ItemStack stack) {
        return read(stack, player);
    }

    private static LensSpell read(ItemStack stack, ServerPlayer writer) {
        if (stack.isEmpty()) return null;
        var mods = ModList.get();
        LensSpell spell = null;
        if (mods.isLoaded("ars_nouveau"))
            spell = com.cybersicilian.exile_core.compat.ars.ArsLens.read(stack, writer);
        if (spell == null && mods.isLoaded("irons_spellbooks"))
            spell = com.cybersicilian.exile_core.compat.irons.IronsLens.read(stack, writer);
        if (spell == null && mods.isLoaded("goety"))
            spell = com.cybersicilian.exile_core.compat.goety.GoetyLens.read(stack);
        if (spell == null) spell = com.cybersicilian.exile_core.skills.GemLens.read(stack, writer);
        return spell;
    }

    public boolean resolve(ServerLevel level, Origin origin) {
        if (delivery == Delivery.SELF && !(origin.target() instanceof net.minecraft.world.phys.EntityHitResult))
            return false;
        var caster = Sentries.caster(level);
        Vec3 aim = origin.dir(), at = origin.pos();
        if (delivery == Delivery.SELF) at = origin.target().getLocation();
        caster.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        caster.moveTo(at.x, at.y - caster.getEyeHeight(), at.z,
                (float) Math.toDegrees(Math.atan2(-aim.x, aim.z)),
                (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
        caster.setYHeadRot(caster.getYRot());
        return paid(caster, cost, circle, () -> cast.fire(caster, origin));
    }

    /** A prepaid spell, including a delayed effect of that same spell, may use only its own allowance. */
    public static boolean paid(ServerPlayer caster, int cost, int circle, java.util.function.BooleanSupplier effect) {
        var body = Spellcraft.body();
        float previous = body.mana(caster);
        var mods = ModList.get();
        Runnable restore = mods.isLoaded("irons_spellbooks")
                ? com.cybersicilian.exile_core.compat.irons.IronsLens.supply(caster, cost) : () -> {};
        try {
            body.addMana(caster, cost - previous);
            return body.mana(caster) >= cost && Sentries.castPage(caster, circle, effect);
        } finally {
            try {
                body.addMana(caster, previous - body.mana(caster));
            } finally {
                restore.run();
            }
            if (mods.isLoaded("ars_nouveau")) com.cybersicilian.exile_core.compat.ars.ArsSpellcraft.mirror(caster);
        }
    }
}
