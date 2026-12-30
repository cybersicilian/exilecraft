package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.Tastes;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.world.PaceTable;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.cybersicilian.exile_core.skills.RestPerks;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Calories in place of hunger (Design tab: Calories and cuisine). Living burns calories; eating refills them and
 * fills the stomach at freshness x dish quality; low calories slow you; at zero, starving hurts. The vanilla food
 * level remains a coarse clock for Gut Feeling (never 0, so vanilla starvation never fires; ours
 * does), and the HUD draws calories in place of the hunger bar.
 */
public final class FoodEvents {
    /**
     * Calories burned per second at rest before the world's pace: 1,200 over a 20-minute day. The pace's calorie burn
     * (half, docs/pacing.md) makes it 600 a day, so a full reserve lasts about 5 days idle.
     */
    static final double REST_PER_SECOND = 1.0;
    /** Sprinting and swimming burn this many times the rest rate. */
    static final double EXERTION = 4.0;
    /** Inventory spoilage pass, in seconds. */
    static final int STACK_PASS_SECONDS = 5;

    static final ResourceLocation SLOW_ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "low_calories");
    static final ResourceLocation HEARTS_ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "variety_hearts");

    @SubscribeEvent
    public void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack eaten = event.getItem();
        com.cybersicilian.exile_core.body.MetalLoad.eat(player, GrownWhere.load(eaten));   // mercury and arsenic (#981)
        Food food = FoodStacks.food(eaten);
        if (food == null) return;
        // Farmer's Delight dishes apply these in their food components, independently of its soup config.
        // Food completion runs after those components have been applied.
        for (String effect : new String[] {"comfort", "nourishment"}) {
            BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath("farmersdelight", effect))
                    .ifPresent(player::removeEffect);
        }
        long now = player.level().getGameTime();
        FoodStamp stamp = eaten.get(ExileFood.STAMP.get());
        Spoilage.Stage stage = stamp == null ? Spoilage.Stage.FRESH : stamp.stage(FoodStacks.today(player.level()));
        int grade = stamp == null ? 0 : stamp.grade();

        PlayerData data = ExileXp.of(player);
        var host = com.cybersicilian.exile_core.event.NicheActs.homeOwnerAt(player.level(), player.blockPosition())
                .filter(id -> !Characters.account(player.server, id).equals(player.getUUID()))
                .map(id -> Characters.awake(player.server, id)).orElse(null);
        // tastes by species (#1791): a relished food counts for a little more in the stomach, a disliked one for less
        Tastes.Taste taste = CookingPerks.suits(eaten, player)
                ? Tastes.Taste.RELISH
                : Palates.taste(player.getData(Characters.DATA).species(), eaten, food.tier());
        var meal = com.cybersicilian.exile_core.skills.FeatMeals.share(player, food.calories(),
                Cuisine.mealQuality(stage, grade, taste, ExileFood.CFG));
        data.calories().eat(meal.calories() * (1 + ExileSkills.bonus(host, "hosting.calories_guests_eating")));
        com.cybersicilian.exile_core.skills.SocialUnlocks.sharedPlate(player, food.calories());
        data.stomach().eat(food, meal.quality());
        com.cybersicilian.exile_core.ledger.Ledger.syncHud(player, false);
        if (taste != Tastes.Taste.PLAIN && player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            // relished: a contented smack; can't stomach it: a sour gulp (the Meals page marks which, with the figure)
            boolean relish = taste == Tastes.Taste.RELISH;
            Cue.burst(sl, player.position().add(0, 1.5, 0), net.minecraft.sounds.SoundEvents.PLAYER_BURP, 0.5f,
                    relish ? 1.3f : 0.6f, relish ? net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER
                            : net.minecraft.core.particles.ParticleTypes.SMOKE, 3);
        }

        FoodState state = player.getData(ExileFood.STATE);
        double heartsBefore = state.varietyHearts();
        state.recordEaten(food.id(), food.tier());
        if (state.varietyHearts() > heartsBefore) {
            // a new heart from variety: hearts rise off you and a warm chime (the heart itself appears in the bar)
            if (player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                Cue.burst(sl, player.position().add(0, 1.6, 0), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6f, 1.4f,
                        net.minecraft.core.particles.ParticleTypes.HEART, 3);
            }
        }

        FoodTable.Entry row = FoodTable.INSTANCE.entry(Portions.original(eaten).getItem());
        SignatureDish signature = eaten.get(ExileFood.SIGNATURE.get());
        List<Cuisine.TableEffect> effects = new ArrayList<>(2);
        if (signature != null) {   // the cook's own choice replaces the row's (Signature Dish, Master Chef: #1822)
            effects.addAll(Cuisine.signatureEffects(signature.effects(), signature.minutes(), food.tier(), now));
        } else if (row != null && row.tableEffect() != null) {
            int cookLevel = stamp == null ? 0 : stamp.cookLevel();
            Cuisine.tableEffect(row.tableEffect(), food.tier(), cookLevel, now, ExileFood.CFG).ifPresent(effects::add);
        }
        double bonusFactor = (CookingPerks.canned(eaten) ? 1.25 : 1.0) * (CookingPerks.inTavern(player) ? 1.25 : 1.0);
        List<Cuisine.TableEffect> applied = new ArrayList<>(effects.size());
        for (Cuisine.TableEffect effect : effects) {
            Cuisine.TableEffect scaled = bonusFactor > 1.0 ? CookingPerks.extendEffect(effect, now, bonusFactor) : effect;
            applied.add(scaled);
            // eaten in a dining room the effect lasts half as long again (house/RoomUses, 2026-12-09)
            state.addTableEffect(com.cybersicilian.exile_core.house.RoomUses.dine(player, scaled, now));
        }
        com.cybersicilian.exile_core.skills.SharedTable.eat(player,food,applied,now);
        com.cybersicilian.exile_core.alchemy.AlchemyPerks.onEatInfused(player, eaten);
        if (!applied.isEmpty() && player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            // a good table: a contented glow off you; the effect and its time left live on the Ledger's Meals page
            Cue.burst(sl, player.position().add(0, 1.2, 0), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 0.9f,
                    net.minecraft.core.particles.ParticleTypes.WAX_ON, 5);
        }

        double poison = com.cybersicilian.exile.rules.body.Hygiene.poisonChance(Cuisine.poisonChance(food, stage, ExileFood.CFG),
                food.tier(), com.cybersicilian.exile_core.body.Grime.grimy(player));
        if (poison > 0 && !com.cybersicilian.exile_core.skills.FeatMeals.safe(player, eaten) && player.getRandom().nextDouble() < poison
                && !NeoForge.EVENT_BUS.post(new FoodPoisoningEvent(player, food, stage)).isCanceled()) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200));
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        }
    }

    /** Baseline only. Work spends its own costs on top of this. */
    public static double burnPerSecond(ServerPlayer player, boolean exerting) {
        return PaceTable.current().burn(REST_PER_SECOND * (exerting && !RestPerks.onWater(player) ? EXERTION : 1.0));
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) return;
        if (player.tickCount % 20 != 0) return;
        PlayerData data = ExileXp.of(player);
        FoodState state = player.getData(ExileFood.STATE);
        if (com.cybersicilian.exile_core.body.Needs.off(player)) {
            // no calories burned, no starving, no slowdown; the needs' owner (Goety's lich) keeps the vanilla gauge
            setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SLOW_ID, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            if (player.tickCount % (20 * STACK_PASS_SECONDS) == 0) FoodStacks.maintain(player.getInventory(), player.level());
            return;
        }
        boolean exerting = player.isSprinting() || player.isSwimming();
        data.calories().drain(burnPerSecond(player, exerting));

        // The vanilla food level is a gauge only: 1..20, never 0, so vanilla's own starvation never runs.
        FoodData vanilla = player.getFoodData();
        vanilla.setFoodLevel(1 + (int) Math.floor(data.calories().fraction() * 19));
        vanilla.setSaturation(0);

        long starving = state.tickStarving(data.calories().empty());
        if (Cuisine.starveHurtDue(data.calories().empty(), starving, ExileFood.CFG)) {
            StarvingEvent e = NeoForge.EVENT_BUS.post(new StarvingEvent(player, ExileFood.CFG.starveDamage(), starving));
            if (!e.isCanceled()) player.hurt(player.damageSources().starve(), e.getDamage());
        }

        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SLOW_ID,
                RestPerks.steady(player) ? 0 : -Cuisine.slowdown(data.calories().fraction(), ExileFood.CFG), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setModifier(player.getAttribute(Attributes.MAX_HEALTH), HEARTS_ID,
                state.varietyHearts() * 2.0, AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());

        if (player.tickCount % (20 * STACK_PASS_SECONDS) == 0) FoodStacks.maintain(player.getInventory(), player.level());
    }

    /** Keeps one transient modifier at {@code amount}, removing it at zero. */
    public static void setModifier(AttributeInstance attr, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        if (attr == null) return;
        AttributeModifier old = attr.getModifier(id);
        if (amount == 0) {
            if (old != null) attr.removeModifier(id);
            return;
        }
        if (old != null && old.amount() == amount) return;
        attr.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
    }

    /** The tastes table loads with the other food data (#1791). */
    @SubscribeEvent
    public void onReload(AddReloadListenerEvent event) { event.addListener(Palates.INSTANCE); }

    /**
     * Tastes by species (#1791, DCSS-style; rules in {@link Tastes}): each playable species' palate, from
     * {@code exile/tastes/*.json}, keyed by species id. The server's reload fills it. A client on someone else's
     * server has no data packs, so the Meals page reads the pack's own table once instead; on a single-player or
     * LAN host it shares the server's.
     */
    public static final class Palates extends SimpleJsonResourceReloadListener {
        public static final Palates INSTANCE = new Palates();
        static final String BUNDLED = "/data/" + ExileCore.MODID + "/exile/tastes/species.json";

        /** Species id to palate; null until loaded. */
        private volatile Map<String, Tastes.Palate> bySpecies;

        private Palates() { super(new Gson(), "exile/tastes"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<String, Tastes.Palate> out = new HashMap<>();
            files.forEach((file, json) -> read(json, out, file.toString()));
            bySpecies = Map.copyOf(out);
            ExileCore.LOGGER.info("Exile Core: tastes for {} species", out.size());
        }

        private static void read(JsonElement json, Map<String, Tastes.Palate> out, String source) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                if (e.getKey().startsWith("_")) continue;
                try {
                    JsonObject o = e.getValue().getAsJsonObject();
                    out.put(e.getKey(), new Tastes.Palate(list(o, "relish"), list(o, "dislike")));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad tastes for {} in {}: {}", e.getKey(), source, ex.getMessage());
                }
            }
        }

        private static Set<String> list(JsonObject o, String key) {
            Set<String> s = new HashSet<>();
            if (o.has(key)) for (JsonElement m : o.getAsJsonArray(key)) s.add(m.getAsString());
            return s;
        }

        /** A species' palate; {@link Tastes.Palate#NONE} for a species with no tastes (or none yet). */
        public static Tastes.Palate of(String species) {
            Map<String, Tastes.Palate> m = INSTANCE.bySpecies;
            if (m == null) m = INSTANCE.bundled();
            Tastes.Palate p = species == null ? null : m.get(species);
            return p == null ? Tastes.Palate.NONE : p;
        }

        /** The pack's own table, read once, for a client with no server data of its own. */
        private synchronized Map<String, Tastes.Palate> bundled() {
            if (bySpecies != null) return bySpecies;
            Map<String, Tastes.Palate> out = new HashMap<>();
            try (InputStream in = Palates.class.getResourceAsStream(BUNDLED)) {
                if (in != null) read(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)), out, BUNDLED);
                else ExileCore.LOGGER.warn("Exile Core: no bundled tastes at {}", BUNDLED);
            } catch (IOException | RuntimeException ex) {
                ExileCore.LOGGER.error("Exile Core: could not read {}: {}", BUNDLED, ex.getMessage());
            }
            bySpecies = Map.copyOf(out);
            return bySpecies;
        }

        /** A food's marks for {@link Tastes}: its item id, its item tags and its tier. */
        public static List<String> marks(ItemStack stack, FoodTier tier) {
            List<String> out = new ArrayList<>();
            out.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            stack.getTags().forEach(t -> out.add(Tastes.tag(t.location().toString())));
            if (tier != null) out.add(Tastes.tier(tier));
            return out;
        }

        /** What a diner of {@code species} makes of this food. */
        public static Tastes.Taste taste(String species, ItemStack stack, FoodTier tier) {
            Tastes.Palate p = of(species);
            return p.isEmpty() || stack.isEmpty() ? Tastes.Taste.PLAIN : p.taste(marks(stack, tier));
        }
    }

    /** Salting a raw cut ({@code SaltRecipe}): the progression's "Salt" (#907). */
    @SubscribeEvent
    public void onSalted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack out = event.getCrafting();
        if (event.getEntity() instanceof ServerPlayer player && out.has(com.cybersicilian.exile_core.hunt.pelt.Pelts.SALTED.get())
                && FoodStacks.food(out) != null) {
            com.cybersicilian.exile_core.hints.ExileHints.fire(player, "exile_core:salted", out);
        }
    }

    /**
     * A meal crafted from tainted ingredients carries their load (#2456); the grid still holds them when this fires.
     * Recipes that keep the ingredient itself (salting) already copy it.
     */
    @SubscribeEvent
    public void onCraftedCarry(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer)) return;
        ItemStack out = event.getCrafting();
        if (out.has(ExileFood.TOXINS.get()) || FoodStacks.food(out) == null) return;
        java.util.List<ItemStack> in = new java.util.ArrayList<>();
        for (int i = 0; i < event.getInventory().getContainerSize(); i++) {
            ItemStack s = event.getInventory().getItem(i);
            if (!s.isEmpty()) in.add(s.copyWithCount(1));
        }
        GrownWhere.carry(out, in);
    }

    /**
     * Taking cooked food out of a furnace or smoker is cooking it; the grade takes the flavor of what the output slot
     * was smelted from ({@link FurnaceFlavor}, #3032).
     */
    @SubscribeEvent
    public void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack out = event.getSmelting();
        // The smoking station preserves an existing batch. It already trains Preserving via NicheMakes.
        if (FoodStacks.smoked(out)) return;
        Food food = FoodStacks.food(out);
        if (food == null || !food.tier().isDish()) return;
        var furnace = FurnaceFlavor.open(player);
        int grade = Cooking.rollGrade(player);
        if (furnace != null) grade = FurnaceFlavor.grade(furnace, grade);
        Cooking.dishCooked(player, out, player.level(), null, grade, Cooking.baseLevel(player));
    }

    /**
     * A dish made at a crafting grid is cooked like one made at any station (#3032): stamped, graded with the flavor of
     * the grid's ingredients (one of each slot goes in), and trained as Cooking. The grid still holds the set when this
     * fires. A shift-click craft hands the event a copy, so that dish is stamped plain on pickup, but still trains.
     */
    @SubscribeEvent
    public void onCraftedDish(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof net.neoforged.neoforge.common.util.FakePlayer) return;
        if (!(event.getInventory() instanceof net.minecraft.world.inventory.CraftingContainer grid)) return;
        ItemStack out = event.getCrafting();
        Food food = FoodStacks.food(out);
        if (food == null || !food.tier().isDish()) return;
        List<ItemStack> in = new ArrayList<>();
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (!s.isEmpty()) in.add(s.copyWithCount(1));
        }
        com.cybersicilian.exile_core.food.DishIngredients.record(out,in);
        Cooking.dishCooked(player, out, player.level(), null, Cooking.withFlavor(Cooking.rollGrade(player), in),
                Cooking.baseLevel(player));
    }

    /** Putting raw food on a campfire is campfire cooking; the campfire drops it later with no cook to credit. */
    @SubscribeEvent
    public void onCampfire(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(player.level().getBlockEntity(event.getPos()) instanceof CampfireBlockEntity campfire)) return;
        ItemStack held = event.getItemStack();
        if (held.isEmpty() || campfire.getCookableRecipe(held).isEmpty()) return;
        if (campfire.getItems().stream().noneMatch(ItemStack::isEmpty)) return;
        ItemStack result = campfire.getCookableRecipe(held).get().value().getResultItem(player.level().registryAccess());
        Food food = FoodStacks.food(result);
        if (food == null || food.tier() == FoodTier.RAW) return;
        if (ExileXp.of(player).starvedOfXp()) return;
        boolean first = FoodTable.INSTANCE.firstCook(ExileXp.of(player).progress(), food.id());
        double xp = Cuisine.cookingXp(null, food.tier(), ExileFood.CFG);
        ExileXp.award(player, com.cybersicilian.exile.rules.Skill.COOKING, xp * (first ? SkillRules.FIRST_MULTIPLIER : 1.0));
    }
}
