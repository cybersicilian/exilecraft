package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Ecology;
import com.cybersicilian.exile.rules.bestiary.SpawnRange;
import com.cybersicilian.exile.rules.bestiary.StudyTrack;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.MobLevels;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.ExplorationPerks;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/**
 * The rules of studying (design bible: "Combat skills, the bestiary and the map"). A kill or a sketch is one study of
 * that creature; its page fills in stages ({@link BestiaryEntry#stageReached}); reaching a stage is a first that pays
 * Exploration XP five times over. Exploration speeds the fill ({@code exploration.bestiary}) and at 99 one study
 * fills a page.
 */
public final class Bestiary {
    /** Exploration level at which one study fills a page (the skill's 99 unlock). */
    public static final int ONE_STUDY_LEVEL = 99;
    static final String FILL_STAT = "exploration.bestiary";

    private Bestiary() {}

    public static BestiaryStudies studies(ServerPlayer p) { return p.getData(BestiaryInit.STUDIES); }

    public static double fillSpeed(ServerPlayer p) { return ExileSkills.bonus(p, FILL_STAT); }

    public static boolean oneStudy(ServerPlayer p) { return ExileSkills.level(p, Skill.EXPLORATION) >= ONE_STUDY_LEVEL; }

    /** The stage a player's page for this entity has reached (0 when it has no page or no study). */
    public static int stage(ServerPlayer p, ResourceLocation entity) {
        return BestiaryBook.of(entity).map(e -> e.stageReached(studies(p).count(ResourceLocation.parse(e.entity())), fillSpeed(p), oneStudy(p))).orElse(0);
    }

    /**
     * The fields the player has learned about this entity, plus its weaknesses and resistances while a trophy of it
     * is mounted near the player (#364, the ward's lesson, studied or not).
     */
    public static Set<Field> revealed(ServerPlayer p, ResourceLocation entity) {
        return BestiaryBook.of(entity).map(e -> {
            ResourceLocation page = ResourceLocation.parse(e.entity());
            return shown(p, page, e, studies(p).count(page), fillSpeed(p), oneStudy(p));
        })
                .orElse(EnumSet.noneOf(Field.class));
    }

    private static Set<Field> shown(ServerPlayer p, ResourceLocation id, BestiaryEntry entry, int count, double fill, boolean one) {
        Set<Field> shown = EnumSet.noneOf(Field.class);
        if (count > 0) shown.addAll(entry.revealed(count, fill, one));
        if (count > 0 && ExplorationPerks.notesWeakness(p, entry.stageReached(count, fill, one))) shown.add(Field.WEAKNESSES);   // Field Notes
        if (ExileServices.trophyWards().revealsNear(p, id)) {
            shown.add(Field.WEAKNESSES);
            shown.add(Field.RESISTANCES);
        }
        return shown;
    }

    /**
     * Records {@code n} studies of an entity type (fewer with a head injury, {@link #dazed}), on its own page or its
     * species' ({@link BestiaryBook#of}). Each stage newly reached pays its first (once per player and page
     * stage, however the stage was reached) with a page-turn sound. Returns false when it has neither page.
     */
    public static boolean study(ServerPlayer player, ResourceLocation entity, int n) {
        BestiaryEntry entry = BestiaryBook.of(entity).orElse(null);
        if (entry == null || n <= 0) return false;
        n = dazed(player, n);   // a hurt head learns less from what it sees (#242)
        if (n > 0) record(player, entry, n);
        return true;
    }

    /**
     * Studies of one creature seen in the flesh (a kill, a sketch): as {@link #study(ServerPlayer, ResourceLocation, int)},
     * and its page then shows this one's own level ({@link MobLevels}) over the species' usual one (#242).
     */
    public static boolean study(ServerPlayer player, LivingEntity seen, int n) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(seen.getType());
        if (!study(player, id, n)) return false;
        MobLevels.levelOf(seen).ifPresent(lv -> BestiaryBook.of(id)
                .ifPresent(e -> studies(player).noteLevel(ResourceLocation.parse(e.entity()), lv)));
        return true;
    }

    /**
     * Fills an entity's whole page at once, every stage and its first, whatever the player's head or skill: what a boss
     * felled gives everyone who fought it (Ian, 2026-12-03: "beastiaries fully discovered on one defeat"). Returns false
     * when it has no page.
     */
    public static boolean fill(ServerPlayer player, ResourceLocation entity) {
        BestiaryEntry entry = BestiaryBook.of(entity).orElse(null);
        if (entry == null) return false;
        int full = entry.stages().isEmpty() ? 1 : entry.stages().get(entry.stages().size() - 1).at();
        int need = full - studies(player).count(ResourceLocation.parse(entry.entity()));
        if (need > 0) record(player, entry, need);
        return true;
    }

    private static void record(ServerPlayer player, BestiaryEntry entry, int n) {
        ResourceLocation entity = BestiaryBook.studyKey(ResourceLocation.parse(entry.entity()));
        double fill = fillSpeed(player);
        boolean one = oneStudy(player);
        int before = entry.stageReached(studies(player).count(entity), fill, one);
        int after = entry.stageReached(studies(player).add(entity, n), fill, one);
        for (int stage = 1; stage <= after; stage++) {
            boolean paid = false;
            for (var page : BestiaryBook.studyPages(entity)) {
                if (ExileXp.of(player).progress().seen(BestiaryEntry.firstKey(page.toString(), stage))) {
                    paid = true;
                    break;
                }
            }
            if (!paid) ExileXp.awardFirst(player, Skill.EXPLORATION, BestiaryConfig.studyXp(), BestiaryEntry.firstKey(entity.toString(), stage));
        }
        // A new stage is a page written: the quill's sound, no text (the Ledger shows what was learned).
        if (after > before) player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.5f, 1.1f);
    }

    /** Studies that count with a head injury: each one takes with the body's study speed (1 when the head is whole). */
    static int dazed(ServerPlayer player, int n) {
        double speed = com.cybersicilian.exile_core.body.ExileBody.penalties(player).studySpeed();
        if (speed >= 1) return n;
        int kept = 0;
        for (int i = 0; i < n; i++) if (player.getRandom().nextDouble() < speed) kept++;
        return kept;
    }

    /**
     * Records the creature that ended {@code victim}'s Iteration (#3243): saved as their latest death (for the cryopod
     * panel on wake) and on that creature's Bestiary page (opening the page with one study if not yet met).
     */
    public static void killedBy(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source) {
        LastIteration rec = LastIteration.capture(victim, source);
        BestiaryStudies st = studies(victim);
        st.noteLastDeath(rec);
        if (rec.empty()) return;
        ResourceLocation id = ResourceLocation.tryParse(rec.entity());
        if (id == null) return;
        BestiaryEntry entry = BestiaryBook.of(id).orElse(null);
        ResourceLocation pageId = entry != null ? ResourceLocation.parse(entry.entity()) : id;
        st.noteDeath(pageId, rec);
        if (entry != null && st.count(pageId) == 0) study(victim, id, 1);
    }

    /** The creature that ended {@code player}'s last Iteration, or {@link LastIteration#EMPTY} (#3243). */
    public static LastIteration lastDeath(ServerPlayer player) { return studies(player).lastDeath(); }

    public static Component name(ResourceLocation entity) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(entity).map(EntityType::getDescription).orElse(Component.literal(entity.toString()));
    }

    /**
     * The Ledger's Bestiary page for a player: every studied creature, with only what its stage reveals, any creature
     * whose trophy is mounted near, with its weaknesses and resistances, and the ids of the unstudied ones this world can
     * hold ({@link WorldRange}). A creature that can never spawn here is left out unless the player has studied it
     * anyway (a spawn egg, a summon).
     */
    public static BestiaryView view(ServerPlayer p) {
        double fill = fillSpeed(p);
        boolean one = oneStudy(p);
        SpawnRange range = WorldRange.current();
        List<BestiaryView.Page> pages = new ArrayList<>();
        List<String> locked = new ArrayList<>();
        int yours = com.cybersicilian.exile_core.data.ExileXp.of(p).level(com.cybersicilian.exile_core.event.CombatEvents.heldSkill(p));
        Predicate<String> known = id -> studies(p).count(ResourceLocation.parse(id)) > 0;
        Predicate<String> here = id -> BestiaryBook.get(ResourceLocation.parse(id)).filter(e -> range.canSpawn(e.entity(), e.habitat())).isPresent();
        for (Map.Entry<ResourceLocation, BestiaryEntry> e : BestiaryBook.all().entrySet()) {
            if (!BestiaryBook.studyKey(e.getKey()).equals(e.getKey())) continue;
            int count = studies(p).count(e.getKey());
            BestiaryEntry entry = e.getValue();
            Set<Field> shown = shown(p, e.getKey(), entry, count, fill, one);
            String seenIn = studies(p).seenIn(e.getKey());   // Observation's Field Notes: where it was first seen
            boolean noted = seenIn != null && !shown.contains(Field.HABITAT);
            if (noted) {
                Set<Field> more = java.util.EnumSet.noneOf(Field.class);
                more.addAll(shown);
                more.add(Field.HABITAT);
                shown = more;
            }
            if (shown.isEmpty()) {   // unstudied and no trophy of it near
                if (count <= 0 && BestiaryBook.studyPages(e.getKey()).stream().anyMatch(id -> here.test(id.toString()))) locked.add(entry.entity());
                continue;
            }
            boolean wk = shown.contains(Field.WEAKNESSES), rs = shown.contains(Field.RESISTANCES);
            boolean body = shown.contains(Field.HEALTH);
            int seenLevel = studies(p).level(e.getKey());   // the last one studied in the flesh, else the usual level
            int level = seenLevel > 0 ? seenLevel : entry.level();
            List<String> eats = Diet.known(entry, studies(p), entry.stageReached(count, fill, one) >= entry.stages().size());
            EntityType<?> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(e.getKey()).orElse(null);
            String abundance = entityType != null && com.cybersicilian.exile_core.world.AnimalPopulations.isTracked(entityType)
                    ? com.cybersicilian.exile_core.world.AnimalPopulations.abundance(p.serverLevel(), p.blockPosition(), e.getKey()).id() : "";
            pages.add(new BestiaryView.Page(e.getKey().toString(), entry.kind().id(), StudyTrack.of(entry, count, fill, one),
                    BestiaryView.mask(shown), shown.contains(Field.LEVEL) ? level : 0,
                    com.cybersicilian.exile.rules.LevelGap.readForSkill(level, yours).ordinal(),
                    body ? base(e.getKey(), Attributes.MAX_HEALTH) : 0, body ? base(e.getKey(), Attributes.ATTACK_DAMAGE) : 0,
                    body ? base(e.getKey(), Attributes.ARMOR) : 0, shown.contains(Field.HABITAT) ? (noted ? List.of(seenIn) : habitats(e.getKey(), entry)) : List.of(),
                    shown.contains(Field.DROPS) ? BestiaryDrops.of(p.server, entry.drops()) : List.of(),
                    wk ? entry.weaknesses() : List.of(), rs ? entry.resistances() : List.of(),
                    shown.contains(Field.TRAITS) ? BestiaryNature.traits(entry.entity()) : List.of(),
                    shown.contains(Field.ECOLOGY) ? BestiaryNature.ecology(entry.entity()).seen(known, here) : Ecology.NONE,
                    shown.contains(Field.LORE) ? entry.lore() : "", shown.contains(Field.BEHAVIOUR) ? entry.behaviour() : "",
                    eats, BestiaryNature.foods(entry.entity()).size() - eats.size(), studies(p).death(e.getKey()), abundance));
        }
        return new BestiaryView(pages, locked.size(), locked);
    }

    private static List<String> habitats(ResourceLocation id, BestiaryEntry entry) {
        var pages = BestiaryBook.studyPages(id);
        if (pages.size() == 1) return entry.habitat();
        return pages.stream().flatMap(key -> BestiaryBook.get(key).stream())
                .flatMap(form -> form.habitat().stream()).distinct().toList();
    }

    /** A creature's base value of an attribute, rounded up, from its type's defaults (0 when it has none). */
    @SuppressWarnings("unchecked")
    static int base(ResourceLocation entity, Holder<Attribute> attribute) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(entity);
        if (!DefaultAttributes.hasSupplier((EntityType<? extends LivingEntity>) type)) return 0;
        var supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
        return supplier.hasAttribute(attribute) ? (int) Math.ceil(supplier.getBaseValue(attribute)) : 0;
    }
}
