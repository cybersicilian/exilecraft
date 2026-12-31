package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.SchoolTree;
import com.cybersicilian.exile.rules.spellcraft.SchoolTree.Gift;
import com.cybersicilian.exile.rules.spellcraft.SpellTags;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import java.util.*;
import static net.minecraft.world.effect.MobEffects.*;

public final class SchoolSkills {
    private SchoolSkills() {}

    record Last(SpellTags.Recipe recipe, SpellTags tags, boolean judged) {}
    private static final Map<ServerPlayer, Last> LAST = new WeakHashMap<>();
    static Last last(ServerPlayer p) { return LAST.get(p); }

    public static void cast(ServerPlayer p, SpellTags.Recipe recipe) {
        var server = p.serverLevel().getServer();
        var archive = SchoolArchive.get(server);
        var answer = archive.lookup(recipe);
        SpellTags tags = answer.orElseGet(recipe::local);
        LAST.put(p, new Last(recipe, tags, answer.isPresent()));
        Spellcraft.mark(p, tags);
        if (answer.isEmpty() && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer))
            archive.request(server, recipe);
    }

    static Set<School> choices(ServerPlayer p) {
        var selected = EnumSet.noneOf(School.class);
        var data = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        for (School s : School.values()) if (data.getBoolean("exile_path_" + s.id())) selected.add(s);
        return selected;
    }

    static void choose(ServerPlayer p, School school, boolean alternate) {
        var data = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        data.putBoolean("exile_path_" + school.id(), alternate);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
    }

    static void activate(ServerPlayer p, SpellTags tags) {
        var gifts = SchoolTree.active(p.getData(Spellcraft.MASTERY), tags, choices(p));
        long now = p.serverLevel().getGameTime();
        for (Gift gift : gifts) {
            String key = "exile_perk_" + gift.name();
            if (now < p.getPersistentData().getLong(key)) continue;
            p.getPersistentData().putLong(key, now + 240);
            apply(p, gift, SchoolTree.duration(gift, tags));
        }
    }

    private static void buff(LivingEntity target, Holder<MobEffect> effect, int ticks, int level) {
        target.addEffect(new MobEffectInstance(effect, ticks, level - 1, true, false, true));
    }

    private static void apply(ServerPlayer p, Gift gift, int ticks) {
        switch (gift) {
            case SPEED, SURGE -> buff(p, MOVEMENT_SPEED, ticks, gift == Gift.SURGE ? 2 : 1);
            case GUARD, FORTIFY -> buff(p, DAMAGE_RESISTANCE, ticks, gift == Gift.FORTIFY ? 2 : 1);
            case MIGHT, FURY -> buff(p, DAMAGE_BOOST, ticks, gift == Gift.FURY ? 2 : 1);
            case HASTE, INDUSTRY -> buff(p, DIG_SPEED, ticks, gift == Gift.INDUSTRY ? 2 : 1);
            case SHELL, BULWARK -> buff(p, ABSORPTION, ticks, gift == Gift.BULWARK ? 2 : 1);
            case MEND, RENEW -> buff(p, REGENERATION, ticks, gift == Gift.RENEW ? 2 : 1);
            case LEAP -> buff(p, JUMP, ticks, 1);
            case GLIDE -> buff(p, SLOW_FALLING, ticks, 1);
            case GILLS -> buff(p, WATER_BREATHING, ticks, 1);
            case VEIL -> buff(p, INVISIBILITY, ticks, 1);
            case SIGHT -> buff(p, NIGHT_VISION, ticks, 1);
            case EMBER -> buff(p, FIRE_RESISTANCE, ticks, 1);
            case THAW -> { p.setTicksFrozen(0); p.clearFire(); }
            case PURIFY -> { p.removeEffect(POISON); p.removeEffect(WITHER); }
            case CLEANSE -> { p.removeEffect(BLINDNESS); p.removeEffect(DARKNESS); }
            case RALLY -> {
                for (Player ally : p.serverLevel().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(6),
                        other -> other != p && p.isAlliedTo(other) && p.distanceToSqr(other) <= 36))
                    buff(ally, REGENERATION, ticks, 1);
            }
            case BIND, STASIS, DRAIN, REVEAL -> {
                var effect = gift == Gift.DRAIN ? WEAKNESS : gift == Gift.REVEAL ? GLOWING : MOVEMENT_SLOWDOWN;
                for (var enemy : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6),
                        other -> other instanceof Enemy && !p.isAlliedTo(other) && p.distanceToSqr(other) <= 36))
                    buff(enemy, effect, ticks, gift == Gift.STASIS ? 4 : 1);
            }
        }
    }
}
