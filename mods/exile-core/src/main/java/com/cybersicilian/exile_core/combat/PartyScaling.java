package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.PartyHealthTable;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.variant.ApothicVerbs;
import com.cybersicilian.exile_core.variant.MobTraits;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Multiplayer health scaling for bosses and elites (#642, #3379; docs/inspiration/2026-12-06-mobs-for-scaling.md § P14),
 * backed by the data table under {@code data/<ns>/exile/party_scaling/*.json} ({@link PartyHealthTable}).
 * Any entity in {@code #exile_core:party_scaled} (excluding {@code #exile_core:scales_itself}) scales by the boss
 * row, and any Apothic/variant elite scales by the elite row according to characters within range. The factor never
 * lowers mid-fight, and is saved as an attribute modifier.
 */
public final class PartyScaling extends SimpleJsonResourceReloadListener {
    public static final PartyScaling INSTANCE = new PartyScaling();
    public static final TagKey<EntityType<?>> SCALED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "party_scaled"));
    public static final TagKey<EntityType<?>> SCALES_ITSELF = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "scales_itself"));
    public static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "party_health");
    /** Who counts as in the fight by default: players this close to the boss or elite. */
    public static final double RADIUS = 48.0;

    private volatile PartyHealthTable.Config table = PartyHealthTable.DEFAULTS;

    private PartyScaling() {
        super(new Gson(), "exile/party_scaling");
    }

    public static PartyHealthTable.Config table() { return INSTANCE.table; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        PartyHealthTable.Config next = PartyHealthTable.DEFAULTS;
        for (Map.Entry<ResourceLocation, JsonElement> entry : files.entrySet()) {
            try {
                JsonObject o = entry.getValue().getAsJsonObject();
                double range = GsonHelper.getAsDouble(o, "range_blocks", next.rangeBlocks());
                int maxPlayers = GsonHelper.getAsInt(o, "max_players", next.maxPlayers());
                List<Double> elites = o.has("elite_factors") ? doubles(o, "elite_factors") : next.eliteFactors();
                List<Double> bosses = o.has("boss_factors") ? doubles(o, "boss_factors") : next.bossFactors();
                next = new PartyHealthTable.Config(range, maxPlayers, elites, bosses);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad party scaling table {}: {}", entry.getKey(), ex.getMessage());
            }
        }
        table = next;
    }

    private static List<Double> doubles(JsonObject o, String key) {
        List<Double> out = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(o, key)) out.add(e.getAsDouble());
        return List.copyOf(out);
    }

    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)) return;
        if (mob.getType().is(SCALED) || !isElite(mob)) return;
        scaleElite(mob, level);
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || !(event.getSource().getEntity() instanceof Player)) return;
        if (entity.getType().is(SCALED) && !entity.getType().is(SCALES_ITSELF)) {
            int players = playersNear(entity);
            scale(entity, table().bossFactor(players));
        } else if (entity instanceof Mob mob && isElite(mob)) {
            scaleElite(mob, (ServerLevel) entity.level());
        }
    }

    public static boolean isElite(Mob mob) {
        return ApothicVerbs.isApothic(mob) || MobTraits.variant(mob).isPresent();
    }

    public static void scaleElite(Mob mob, ServerLevel level) {
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.removeModifier(PartyMobs.MODIFIER);
        int players = playersNear(mob);
        scale(mob, table().eliteFactor(players));
    }

    private static int playersNear(LivingEntity entity) {
        double r = table().rangeBlocks();
        return entity.level().getEntitiesOfClass(Player.class, entity.getBoundingBox().inflate(r),
                p -> p.isAlive() && !p.isSpectator()).size();
    }

    /** Raises the mob or boss's party factor to {@code factor}, keeping its share of health; never lowers it. */
    public static void scale(LivingEntity boss, double factor) {
        AttributeInstance hp = boss.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        AttributeModifier old = hp.getModifier(MODIFIER);
        if (factor - 1 <= (old == null ? 0 : old.amount()) + 1.0E-6) return;
        float share = boss.getHealth() / boss.getMaxHealth();
        hp.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, factor - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        boss.setHealth(share * boss.getMaxHealth());
    }
}
