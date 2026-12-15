package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.combat.RoleBudget;
import com.cybersicilian.exile.rules.combat.RoleBudget.Act;
import com.cybersicilian.exile.rules.combat.RoleBudget.Fit;
import com.cybersicilian.exile.rules.combat.RoleBudget.Row;
import com.cybersicilian.exile.rules.combat.RoleBudget.Window;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Every hostile mob with a role normalised to its role's budget at its level (docs/progression/balance.md § 2-4,
 * #2250), from the generated {@code data/<ns>/exile/mob_budgets/*.json} ({@code tools/progression/mob_budgets.py
 * --write}: the yardstick's health and raw-damage windows per act, and the role of each creature). The arithmetic is
 * {@link RoleBudget}: the mob keeps its own health over damage, only its totals move.
 *
 * <p>Health is a saved {@code MAX_HEALTH} modifier ({@link #HEALTH}, times the native base, beside party scaling's),
 * keeping the mob's share of health. Damage is a factor kept with the mob ({@link #TAG}) and applied to whatever it
 * deals, melee, arrows and spells alike, since a ranged mob's hit is not its attack attribute. A blast is scaled by
 * the role's growth since Act 0 only, and never past half the struck one's max health, so a creeper stays its own row
 * (§ 2). It is written once, when the level is: at spawn, or, for creatures world generation placed and those saved
 * before #2250, on the tick after they join the world. Bosses have no role and keep their hand-tuned numbers.
 */
public final class MobBudgets extends SimpleJsonResourceReloadListener {
    public static final MobBudgets INSTANCE = new MobBudgets();
    public static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "level_health");
    /** {@code {d: damage factor, g: the role's damage growth since Act 0}} in the mob's persistent data. */
    public static final String TAG = "exile_core:budget";
    /** A blast from a budgeted mob takes at most this share of the struck one's max health. */
    static final float BLAST_CAP = 0.5f;

    private static final ArrayDeque<Mob> JOINED = new ArrayDeque<>();
    private volatile List<Act> acts = List.of();
    private volatile Map<String, String> roles = Map.of();

    private MobBudgets() { super(new Gson(), "exile/mob_budgets"); }

    static void init(IEventBus game) {
        game.addListener(MobBudgets::onIncomingDamage);
        game.addListener(MobBudgets::onJoin);
        game.addListener((ServerTickEvent.Post e) -> drain());
    }

    public List<Act> acts() { return acts; }

    /** The creature's role, or empty for one with none (bosses, critters, anything unlisted). */
    public Optional<String> roleOf(EntityType<?> type) {
        return Optional.ofNullable(roles.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString()));
    }

    /** What the budget makes of this mob at a level, from its native base health and attack; empty without a role. */
    public Optional<Fit> fitFor(LivingEntity mob, int level) {
        Optional<String> role = roleOf(mob.getType());
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (role.isEmpty() || hp == null) return Optional.empty();
        AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        return RoleBudget.fit(acts, role.get(), level, hp.getBaseValue(), attack == null ? 0 : attack.getBaseValue());
    }

    /** Sets the mob to its budget at this level (again, if it had one), keeping its share of health. */
    public static boolean normalise(LivingEntity mob, int level) {
        Optional<Fit> fit = INSTANCE.fitFor(mob, level);
        if (fit.isEmpty()) return false;
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        float share = mob.getMaxHealth() > 0 ? mob.getHealth() / mob.getMaxHealth() : 1;
        // One already killed stays dead: the floor of 1 below is for a living mob whose share rounds to nothing. A mob
        // killed in the tick it joined used to be normalised on the next and stood up again at 1 health, alive but
        // already counted dead (Tinkers' aGelcutSlimeDoesNotSplit, 2026-12-14: "health 1.0, removed false").
        boolean dying = mob.isDeadOrDying();
        hp.addOrReplacePermanentModifier(new AttributeModifier(HEALTH, fit.get().healthFactor() - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        if (!dying) mob.setHealth(Math.max(1, share * mob.getMaxHealth()));
        CompoundTag tag = new CompoundTag();
        tag.putFloat("d", (float) fit.get().damageFactor());
        tag.putFloat("g", (float) fit.get().growth());
        mob.getPersistentData().put(TAG, tag);
        return true;
    }

    public static boolean budgeted(LivingEntity mob) {
        return mob.getPersistentData().contains(TAG);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity from) || from.level().isClientSide()) return;
        CompoundTag tag = from.getPersistentData().getCompound(TAG);
        if (tag.isEmpty()) return;
        if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
            float blast = event.getAmount() * tag.getFloat("g");
            event.setAmount(Math.min(blast, Math.max(event.getAmount(), BLAST_CAP * event.getEntity().getMaxHealth())));
        } else {
            event.setAmount(event.getAmount() * tag.getFloat("d"));
        }
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob) || budgeted(mob)) return;
        if (INSTANCE.roleOf(mob.getType()).isPresent()) JOINED.add(mob);
    }

    /** The tick after joining: the chunk is whole, so the place's band can be read on the server thread. */
    private static void drain() {
        for (int n = JOINED.size(); n > 0; n--) {
            Mob mob = JOINED.poll();
            if (mob == null || mob.isRemoved() || mob.isDeadOrDying() || budgeted(mob)) continue;
            MobLevels.levelOf(mob).ifPresent(level -> normalise(mob, level));
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Act> loadedActs = new ArrayList<>();
        Map<String, String> loadedRoles = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                for (JsonElement e : GsonHelper.getAsJsonArray(o, "acts", new JsonArray())) loadedActs.add(act(e.getAsJsonObject()));
                GsonHelper.getAsJsonObject(o, "entities", new JsonObject()).entrySet()
                        .forEach(en -> loadedRoles.put(en.getKey(), en.getValue().getAsString()));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad mob budgets in {}: {}", file, ex.getMessage());
            }
        });
        acts = List.copyOf(loadedActs);
        roles = Map.copyOf(loadedRoles);
        ExileCore.LOGGER.info("Exile Core: mob budgets for {} acts and {} creatures", acts.size(), roles.size());
    }

    private static Act act(JsonObject o) {
        JsonArray levels = GsonHelper.getAsJsonArray(o, "levels");
        Map<String, Row> rows = new HashMap<>();
        GsonHelper.getAsJsonObject(o, "roles").entrySet().forEach(en -> {
            JsonObject r = en.getValue().getAsJsonObject();
            rows.put(en.getKey(), new Row(window(r, "health"), window(r, "damage")));
        });
        return new Act(GsonHelper.getAsInt(o, "act"), levels.get(0).getAsInt(), levels.get(1).getAsInt(), Map.copyOf(rows));
    }

    private static Window window(JsonObject o, String key) {
        JsonArray w = GsonHelper.getAsJsonArray(o, key);
        return new Window(w.get(0).getAsDouble(), w.get(1).getAsDouble());
    }
}
