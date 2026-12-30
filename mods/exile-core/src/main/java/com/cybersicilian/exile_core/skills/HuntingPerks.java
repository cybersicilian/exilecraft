package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Hunting's Trophy Hunter perks (#2421, #1818):
 * <ul>
 *   <li><b>Field Dressing</b>: a pelted animal killed with a knife in hand ({@link #KNIVES}) is dressed on the spot, so
 *       its pelt always comes away instead of on the usual odds ({@code hunt.pelt.PeltModifier} asks {@link #dresses}).</li>
 *   <li><b>Mount</b>: dress eligible adult game with a knife to take one trophy.</li>
 *   <li><b>Trophy Score</b>: trophies carry a computed score based on quarry stature and kill tally, shown on the
 *       tooltip and on inspecting a mounted trophy.</li>
 *   <li><b>Hunting Lodge</b>: use a mounted trophy inside a lodge to scout that species.</li>
 * </ul>
 */
public final class HuntingPerks {
    public static final String FIELD_DRESSING = "hunting.field_dressing";
    public static final String MOUNT = "hunting.mount", TROPHY_SCORE = "hunting.trophy_score",
            HUNTING_LODGE = "hunting.hunting_lodge", BEDDING_GROUNDS = "hunting.bedding_grounds",
            QUARRY_SIGN = "hunting.quarry_sign", LEGENDARY_GAME = "hunting.legendary_game";
    static final String LEGENDARY_KEY = "exile_legendary_game", LEGENDARY_DAY_KEY = "exile_legendary_day",
            TRACKS_KEY = "exile_quarry_tracks";
    /** Blades that dress a kill: {@code c:tools/knife} (Farmer's Delight's knives, Tinkers' dagger). */
    public static final TagKey<Item> KNIVES = TagKey.create(net.minecraft.core.registries.Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "tools/knife"));

    private HuntingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HuntingPerks::onInspectTrophy);
        NeoForge.EVENT_BUS.addListener(HuntingPerks::onTrackTick);
    }

    /** The champion singled out by a hunt in its own biome. */
    public static boolean isLegendaryQuarry(LivingEntity entity) {
        return entity.getPersistentData().getBoolean(LEGENDARY_KEY);
    }

    /** Tracked quarry species recorded on {@code p}'s map via {@link #QUARRY_SIGN}. */
    public static List<String> trackedQuarries(ServerPlayer p) {
        String raw = p.getPersistentData().getString(TRACKS_KEY);
        return raw.isEmpty() ? List.of() : List.of(raw.split(","));
    }

    /** Whether {@code hunter}'s kill is dressed on the spot: Field Dressing and a knife in the main hand. */
    public static boolean dresses(ServerPlayer hunter) {
        return NicheActs.real(hunter) && hunter.getMainHandItem().is(KNIVES) && ExileSkills.has(hunter, FIELD_DRESSING);
    }

    /** One trophy for a dressed animal. Monsters retain the standard tally. */
    public static boolean mounts(ServerPlayer hunter, LivingEntity victim) {
        return victim instanceof net.minecraft.world.entity.animal.Animal game && QuarrySigns.game(game)
                && !game.isBaby() && NicheActs.real(hunter) && hunter.getMainHandItem().is(KNIVES)
                && ExileSkills.has(hunter, MOUNT);
    }

    /**
     * Deterministic Trophy Score for a trophy taken from {@code victim} on the {@code kills}th kill: scales with
     * quarry max health, physical stature, and hunting pedigree.
     */
    public static int trophyScore(LivingEntity victim, int kills) {
        double hp = Math.max(4.0, victim.getMaxHealth());
        AABB box = victim.getBoundingBox();
        double size = Math.max(0.5, box.getXsize() * box.getYsize() * box.getZsize());
        int tallyBonus = Math.min(200, Math.max(0, kills) * 2);
        return Math.clamp((int) Math.round(hp * 2.5 + Math.sqrt(size) * 25.0 + tallyBonus), 15, 999);
    }

    /** Whether {@code hunter} holds Hunting Lodge and stands in a Hunting Lodge room. */
    public static boolean inHuntingLodge(ServerPlayer hunter) {
        return NicheActs.real(hunter) && ExileSkills.has(hunter, HUNTING_LODGE)
                && RoomUses.HUNTING_LODGE.equals(RoomUses.typeAt(hunter));
    }

    private static void onTrackTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 40 == 17 && NicheActs.real(p)
                && ExileSkills.has(p, QUARRY_SIGN)) QuarrySigns.refresh(p);
    }

    private static void onInspectTrophy(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        if (!p.getMainHandItem().isEmpty() || !ExileSkills.has(p, TROPHY_SCORE)) return;
        Optional<ResourceLocation> species = HuntTrophies.mountedAt(level, pos);
        if (species.isEmpty()) return;
        BlockEntity be = level.getBlockEntity(pos);
        int score = HuntTrophies.score(be);
        Component name = BuiltInRegistries.ENTITY_TYPE.getOptional(species.get())
                .map(net.minecraft.world.entity.EntityType::getDescription)
                .orElseGet(() -> Component.literal(species.get().toString()));
        Cue.read(p, List.of(
                Component.translatable("exile_core.hunt.trophy_card", name),
                score > 0 ? Component.translatable("exile_core.hunt.trophy_score", score) : Component.literal("Unscored")));
    }
}
