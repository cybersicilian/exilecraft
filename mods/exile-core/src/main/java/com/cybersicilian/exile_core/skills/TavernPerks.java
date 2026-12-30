package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.Buildings;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;

/** A round belongs to a real tavern, its guests and the character paying for it. */
final class TavernPerks {
    private TavernPerks() {}

    static void init() {
        add("carousing.on_the_house", "an empty hand and a tavern merchant", "Ask for a free mug. Each tavern serves you once per local day.",
                c -> c.h.isEmpty() && counter(c) && !served(c, false), c -> {
                    if (served(c, true)) return false;
                    give(c.p, OddJobsWaveFivePerks.makeTavernMug());
                    return true;
                });
        add("carousing.drinking_contest", "a strong drink or tavern mug and an adult resident at a tavern", "Offer a drink per round. Win two rounds for three garnets or news. Lose two and stagger.",
                c -> round(c.h) && counter(c) && !Purse.free(c.p) && !FieldSociety.host.story(c.p, c.mob, "stake").isBlank(),
                TavernPerks::contest);
    }

    static Buildings.Venue venue(PerkAction c) {
        return Buildings.venue(c.p, "tavern").orElse(null);
    }

    static boolean counter(PerkAction c) {
        if (!FieldSociety.speaker(c) || !(c.mob instanceof Merchant trader) || trader.getTradingPlayer() != null
                || c.mob.isBaby() || c.mob.isSleeping() || !c.p.hasLineOfSight(c.mob)) return false;
        var tavern = venue(c);
        return tavern != null && tavern.inside().test(c.mob.blockPosition());
    }

    static boolean round(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(NicheActs.ALCOHOL) || OddJobsWaveFivePerks.isTavernMug(stack));
    }

    static boolean tab(PerkAction c) {
        if (c.data.getLong("debt") > 0) return false;
        if (FieldSociety.borrow(c, true)) return true;
        // A counter with no strong drink in its ordinary offers can pour the house mug.
        c.data.putLong("debt", 2);
        c.data.putUUID("creditor", c.mob.getUUID());
        c.data.putBoolean("tab", true);
        start(c.p, "grace", 200);
        give(c.p, OddJobsWaveFivePerks.makeTavernMug());
        return c.say("Tab · " + Purse.format(2));
    }

    private static boolean served(PerkAction c, boolean take) {
        var tavern = venue(c);
        if (tavern == null) return true;
        String key = c.l.dimension().location() + "/" + tavern.key();
        var visits = c.data.getCompound("houseRounds");
        long day = LocalSky.localDayAt(c.l, c.b);
        if (visits.contains(key) && visits.getLong(key) == day) return true;
        if (take) {
            for (var old : java.util.List.copyOf(visits.getAllKeys()))
                if (visits.getLong(old) < day - 2) visits.remove(old);
            visits.putLong(key, day);
            c.data.put("houseRounds", visits);
        }
        return false;
    }

    static boolean chorus(PerkAction c) {
        var room = venue(c);
        if (room == null) return false;
        var audience = near(c.p, Mob.class, 10).stream().filter(m -> town(m) && !m.isSleeping()
                && m.getTarget() == null && room.inside().test(m.blockPosition())).toList();
        if (audience.isEmpty() || !ready(c.p, "barSong", 1200)) return false;
        for (var patron : audience) {
            patron.getLookControl().setLookAt(c.p);
            sound(patron, SoundEvents.VILLAGER_CELEBRATE, 1);
            fx(patron, MobEffects.REGENERATION, 100);
        }
        fx(c.p, MobEffects.REGENERATION, 100);
        for (var mate : near(c.p, ServerPlayer.class, 10))
            if (Fellows.sameParty(c.p, mate) && room.inside().test(mate.blockPosition())) {
                FieldSongs.join(c.p, mate);
                fx(mate, MobEffects.REGENERATION, 100);
            }
        return FieldSongs.play(c);
    }

    private static boolean contest(PerkAction c) {
        long day = LocalSky.localDayAt(c.l, c.p.blockPosition());
        var score = c.data.getCompound("drinkScore");
        if (!score.hasUUID("opponent") || score.getLong("day") != day) {
            score = new CompoundTag();
            score.putLong("day", day);
            score.putUUID("opponent", c.mob.getUUID());
            c.data.put("drinkScore", score);
        }
        if (score.getBoolean("settled")) return c.say("You have already played today.");
        if (!score.getUUID("opponent").equals(c.mob.getUUID())) return c.say("Finish your current match first.");
        String prize = FieldSociety.host.story(c.p, c.mob, "stake");
        if (prize.isBlank() || !round(c.h)) return false;
        var drink = c.h.split(1);
        var rest = drink.finishUsingItem(c.l, c.p);
        if (!rest.isEmpty()) give(c.p, rest);
        double chance = .4 + ExileSkills.level(c.p, Skill.named("carousing")) / 400.0;
        String point = c.p.getRandom().nextDouble() < chance ? "won" : "lost";
        score.putInt(point, score.getInt(point) + 1);
        int won = score.getInt("won"), lost = score.getInt("lost");
        String line = won + "–" + lost + " · ";
        if (won < 2 && lost < 2) return c.say(line + "Playing for " + prize);
        score.putBoolean("settled", true);
        watch(c.p);
        if (won == 2) {
            if (FieldSociety.host.deal(c.p, c.mob, "wager")) return c.say(line + Purse.format(3));
            return c.say(line + FieldSociety.host.story(c.p, c.mob, "news"));
        }
        fx(c.p, MobEffects.CONFUSION, 200);
        fx(c.p, MobEffects.MOVEMENT_SLOWDOWN, 200);
        return c.say(line + "Unsteady for ten seconds");
    }

    static boolean drinking(ServerPlayer p) {
        return !p.isSpectator() && p.isAlive() && (p.isUsingItem() && round(p.getUseItem()) || active(p, "toastGlass"));
    }

    static void shared(ServerPlayer p) {
        start(p, "toastGlass", 2);
        for (var mate : near(p, ServerPlayer.class, 8)) if (drinking(mate)) {
            watch(p);
            watch(mate);
        }
    }

    private static void watch(ServerPlayer p) {
        if (!has(p, "carousing.last_one_standing") || !LocalSky.nightAt(p.serverLevel(), p.blockPosition())) return;
        var tag = state(p);
        tag.putString("watchWorld", p.level().dimension().location().toString());
        tag.putLong("watchMorning", p.level().getDayTime() + LocalSky.ticksToMorningAt(p.serverLevel(), p.blockPosition()));
        p.displayClientMessage(Component.literal("Last One Standing · Rest at dawn"), true);
    }

    static void morning(ServerPlayer p, CompoundTag d) {
        if (!d.contains("watchMorning")) return;
        boolean here = p.level().dimension().location().toString().equals(d.getString("watchWorld"));
        long since = p.level().getDayTime() - d.getLong("watchMorning");
        if (here && since < 0 && !p.isSleeping()) return;
        d.remove("watchMorning");
        d.remove("watchWorld");
        if (!here || since < 0 || since > 1200 || p.isSleeping() || !has(p, "carousing.last_one_standing")) return;
        p.removeEffect(MobEffects.CONFUSION);
        p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        Stamina.refill(p);
        p.displayClientMessage(Component.literal("Last One Standing · Rested"), true);
    }
}
