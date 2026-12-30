package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Lessons;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Paid lessons (docs/station-work.md § Lessons; Ian, 2026-12-03: "sufficiently skilled NPCs should also be able to teach
 * you skills (for a price) too"). A townsperson at least five levels above you in their trade's skill offers a lesson
 * in their talk box, priced by their level ({@link Lessons}). The coin goes into their own purse; the XP into your
 * skill. One lesson a teacher a day for each player.
 */
public final class TownLessons implements TownTopics.Provider {
    public TownLessons() {
        com.cybersicilian.exile_core.skills.Overachiever.teaching(TownLessons::handUp);
    }

    static final String LESSON = "lesson";
    private static final long DAY = 24_000;
    /** Who has had a lesson from whom today: player, then teacher, to the day. In memory; a restart forgives it. */
    private static final Map<UUID, Map<UUID, Long>> TAUGHT = new ConcurrentHashMap<>();

    /** What a teacher would teach a player now: the skill and the lesson. */
    private record Offer(Skill skill, Lessons.Lesson lesson) {}

    @Override
    public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
        return offer(player, e).map(o -> List.of(new Talk.Option(LESSON,
                Component.translatable("exile_commons.talk.lesson", Component.translatable("exile_core.skill." + o.skill.id())),
                Purse.asCoins(o.lesson.price())))).orElse(List.of());
    }

    @Override
    public boolean handles(String option) {
        return LESSON.equals(option);
    }

    @Override
    public Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option) {
        ServerLevel level = player.serverLevel();
        Optional<Offer> offer = offer(player, e);
        if (offer.isEmpty()) return Optional.of(Component.translatable("exile_commons.talk.lesson_none"));
        long price = offer.get().lesson.price();
        if (!Purse.pay(player, price)) {
            Cue.no(player, e, Why.EMPTY);
            return Optional.of(Component.translatable("exile_commons.talk.lesson_short"));
        }
        e.talkPerson(level).ifPresent(p -> p.purse += price);   // their own coin (docs/economy.md § Purses)
        SettlementData.get(level.getServer()).setDirty();
        TAUGHT.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>()).put(e.getUUID(), level.getDayTime() / DAY);
        ExileXp.award(player, offer.get().skill, offer.get().lesson.xp());
        return Optional.of(Component.translatable("exile_commons.talk.lesson_done"));
    }

    /** Hand Up calls eligible teachers only. A raised hand gets their first approach, without taking payment. */
    public static boolean handUp(ServerPlayer pupil) {
        var teachers = pupil.serverLevel().getEntitiesOfClass(TownspersonEntity.class,pupil.getBoundingBox().inflate(16),
                e -> e.isAlive() && e.getTarget() == null && e.hasLineOfSight(pupil) && offer(pupil,e).isPresent());
        for (var teacher : teachers) {
            teacher.getLookControl().setLookAt(pupil,90,45);
            if (teacher.distanceToSqr(pupil) > 9) teacher.getNavigation().moveTo(pupil,1.2);
        }
        return !teachers.isEmpty();
    }

    private static Optional<Offer> offer(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Long last = TAUGHT.getOrDefault(player.getUUID(), Map.of()).get(e.getUUID());
        if (last != null && last == level.getDayTime() / DAY) return Optional.empty();
        return e.talkPerson(level).filter(p -> p.profession != null)
                .flatMap(p -> Optional.ofNullable(DailyTick.professions.get(p.profession))
                        .map(Profession::skill)
                        .flatMap(Skill::byId)
                        .map(s -> new Offer(s, Lessons.offer(p.level(s.id()), ExileSkills.level(player, s),
                                Market.priceLevel()))))
                .filter(o -> o.lesson.offered());
    }
}
