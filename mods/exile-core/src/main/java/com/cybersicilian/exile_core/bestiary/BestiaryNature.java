package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.Ecology;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.mixin.nature.AvoidGoalAccess;
import com.cybersicilian.exile_core.mixin.nature.TargetGoalAccess;
import com.cybersicilian.exile_core.mixin.nature.TargetingAccess;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The traits ({@link BodyTrait}) and the {@link Ecology} of every creature with a Bestiary page, read off one body of
 * each once the server has started: a few bodies a tick, never put in the world and dropped when all are read. What a
 * creature hunts and flees is what its goals choose among those bodies, plus its page's {@code prey} and {@code flees}
 * for creatures that choose some other way; how many keep together is how many spawn together. Read again when data reloads.
 */
public final class BestiaryNature {
    private static final int EACH_TICK = 6;
    /**
     * How long a tick's share of the reading may run. A creature's diet tests every item (about 56,000), so six a tick
     * cost the server whole ticks after every start (14% of its samples in the 4 Dec profile, "can't keep up").
     */
    private static final long TICK_BUDGET_NS = 4_000_000L;
    private static Map<String, List<String>> traits = Map.of();
    private static Map<String, Ecology> ecology = Map.of();
    private static Map<String, List<String>> foods = Map.of();
    private static Reading reading;

    private BestiaryNature() {}

    public static List<String> traits(String entity) { return traits.getOrDefault(entity, List.of()); }

    public static Ecology ecology(String entity) { return ecology.getOrDefault(entity, Ecology.NONE); }

    /** Every item it breeds on or comes to ({@link Diet}). */
    public static List<String> foods(String entity) { return foods.getOrDefault(entity, List.of()); }

    static void onStarted(ServerStartedEvent e) { reading = new Reading(e.getServer()); }

    static void onTags(TagsUpdatedEvent e) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && server != null && server.isReady()) reading = new Reading(server);
    }

    static void onStopped(ServerStoppedEvent e) {
        reading = null;
        traits = Map.of();
        ecology = Map.of();
        foods = Map.of();
    }

    static void onTick(ServerTickEvent.Post e) {
        if (reading != null && !reading.step()) reading = null;
    }

    /** Reads everything at once, for a test. */
    static void readNow(MinecraftServer server) {
        Reading r = new Reading(server);
        while (r.step()) { }
        reading = null;
    }

    private static final class Reading {
        private final ServerLevel level;
        private final Map<ResourceLocation, BestiaryEntry> pages = new LinkedHashMap<>(BestiaryBook.all());
        private final Iterator<ResourceLocation> toMake = List.copyOf(pages.keySet()).iterator();
        private Iterator<Map.Entry<String, LivingEntity>> toRead;
        private final Map<String, LivingEntity> bodies = new LinkedHashMap<>();
        private final Map<String, List<String>> traitsOf = new HashMap<>(), foodsOf = new HashMap<>();
        private final Map<String, Set<String>> hunts = new HashMap<>(), flees = new HashMap<>();
        private List<ItemStack> items;

        Reading(MinecraftServer server) { level = server.overworld(); }

        /** Takes the next few creatures; false once everything is read. */
        boolean step() {
            long until = System.nanoTime() + TICK_BUDGET_NS;
            for (int i = 0; i < EACH_TICK && toMake.hasNext() && (i == 0 || System.nanoTime() < until); i++) make(toMake.next());
            if (toMake.hasNext()) return true;
            if (toRead == null) toRead = bodies.entrySet().iterator();
            for (int i = 0; i < EACH_TICK && toRead.hasNext(); i++) {
                Map.Entry<String, LivingEntity> e = toRead.next();
                BodyTrait.goals(e.getValue()).forEach(goal -> read(e.getKey(), e.getValue(), goal));
            }
            if (toRead.hasNext()) return true;
            pages.forEach((id, page) -> {
                page.prey().forEach(p -> add(hunts, id.toString(), p));
                page.flees().forEach(p -> add(flees, id.toString(), p));
            });
            traits = traitsOf;
            foods = foodsOf;
            ecology = Ecology.web(hunts, flees, WorldRange.groups());
            ExileCore.LOGGER.info("Bestiary: read {} creatures; {} have traits, {} hunt or flee another", bodies.size(), traits.size(),
                    ecology.values().stream().filter(e -> !e.hunts().isEmpty() || !e.flees().isEmpty()).count());
            return false;
        }

        private void make(ResourceLocation id) {
            try {
                if (BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(t -> t.create(level)).orElse(null) instanceof LivingEntity body) {
                    bodies.put(id.toString(), body);
                    List<String> found = BodyTrait.of(body);
                    if (!found.isEmpty()) traitsOf.put(id.toString(), found);
                    if (items == null) items = Diet.everyItem();
                    List<String> eats = Diet.of(body, items);
                    if (!eats.isEmpty()) foodsOf.put(id.toString(), eats);
                }
            } catch (RuntimeException | LinkageError x) {
                ExileCore.LOGGER.warn("Bestiary: {} can't be read: {}", id, x.toString());
            }
        }

        private void read(String id, LivingEntity body, Goal goal) {
            if (goal instanceof NearestAttackableTargetGoal<?> hunt) {
                Class<? extends LivingEntity> kind = ((TargetGoalAccess) hunt).exile$prey();
                Predicate<LivingEntity> which = ((TargetingAccess) ((TargetGoalAccess) hunt).exile$conditions()).exile$selector();
                // Something that only fights back isn't hunting you.
                if (!(body instanceof NeutralMob) && people(kind, which)) hunts.computeIfAbsent(id, k -> new TreeSet<>()).add(Ecology.PEOPLE);
                chosen(id, kind, which, hunts);
            } else if (goal instanceof AvoidEntityGoal<?> avoid) {
                Class<? extends LivingEntity> kind = ((AvoidGoalAccess) avoid).exile$feared();
                Predicate<LivingEntity> which = ((AvoidGoalAccess) avoid).exile$selector();
                if (people(kind, null)) flees.computeIfAbsent(id, k -> new TreeSet<>()).add(Ecology.PEOPLE);
                chosen(id, kind, which, flees);
            }
        }

        /** Whether a goal takes people: it is for them, or for anything alive. */
        private static boolean people(Class<?> kind, Predicate<LivingEntity> which) {
            return Player.class.isAssignableFrom(kind) || kind == LivingEntity.class && which == null;
        }

        private void chosen(String id, Class<? extends LivingEntity> kind, Predicate<LivingEntity> which, Map<String, Set<String>> into) {
            if (kind == null) return;
            bodies.forEach((other, body) -> {
                if (!kind.isInstance(body)) return;
                try {
                    if (which == null || which.test(body)) into.computeIfAbsent(id, k -> new TreeSet<>()).add(other);
                } catch (RuntimeException x) {
                    // A choice that needs a living world to make: left out.
                }
            });
        }

        /** An entity id or {@code #tag} a page lists; only creatures with a page, and people, count. */
        private void add(Map<String, Set<String>> into, String id, String listed) {
            Set<String> set = into.computeIfAbsent(id, k -> new TreeSet<>());
            if (!listed.startsWith("#")) {
                if (listed.equals(Ecology.PEOPLE) || pages.containsKey(ResourceLocation.tryParse(listed))) set.add(listed);
                return;
            }
            TagKey<EntityType<?>> tag = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(listed.substring(1)));
            for (ResourceLocation page : pages.keySet()) if (BuiltInRegistries.ENTITY_TYPE.get(page).is(tag)) set.add(page.toString());
        }
    }
}
