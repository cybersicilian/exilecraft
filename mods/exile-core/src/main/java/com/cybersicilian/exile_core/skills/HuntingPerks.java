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
 *   <li><b>Mount</b>: killing a trophy-eligible game animal with a knife in hand dresses a mount trophy drop on every
 *       {@value #MOUNT_EVERY}th kill (or 1 in {@value #MOUNT_ODDS} chance) without waiting for 50 kills.</li>
 *   <li><b>Trophy Score</b>: trophies carry a computed score based on quarry stature and kill tally, shown on the
 *       tooltip and on inspecting a mounted trophy.</li>
 *   <li><b>Hunting Lodge</b>: a room of mounted trophies qualifies as a Hunting Lodge room type
 *       ({@link RoomUses#HUNTING_LODGE}) for the home score.</li>
 * </ul>
 */
public final class HuntingPerks {
    public static final String FIELD_DRESSING = "hunting.field_dressing";
    public static final String MOUNT = "hunting.mount", TROPHY_SCORE = "hunting.trophy_score",
            HUNTING_LODGE = "hunting.hunting_lodge";
    /** Guaranteed mount drop cadence and per-kill random odds (1 in N) under {@link #MOUNT}. */
    public static final int MOUNT_EVERY = 10, MOUNT_ODDS = 5;
    /** Blades that dress a kill: {@code c:tools/knife} (Farmer's Delight's knives, Tinkers' dagger). */
    public static final TagKey<Item> KNIVES = TagKey.create(net.minecraft.core.registries.Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "tools/knife"));

    private HuntingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HuntingPerks::onInspectTrophy);
    }

    /** Whether {@code hunter}'s kill is dressed on the spot: Field Dressing and a knife in the main hand. */
    public static boolean dresses(ServerPlayer hunter) {
        return NicheActs.real(hunter) && hunter.getMainHandItem().is(KNIVES) && ExileSkills.has(hunter, FIELD_DRESSING);
    }

    /**
     * Mount: whether dressing this kill with a knife yields a trophy mount ahead of the 50th kill. Guaranteed every
     * {@value #MOUNT_EVERY}th kill of the species, or 1 in {@value #MOUNT_ODDS} on any other knife kill.
     */
    public static boolean mounts(ServerPlayer hunter, int kills) {
        if (!NicheActs.real(hunter) || !hunter.getMainHandItem().is(KNIVES) || !ExileSkills.has(hunter, MOUNT)) {
            return false;
        }
        return (kills > 0 && kills % MOUNT_EVERY == 0) || hunter.getRandom().nextInt(MOUNT_ODDS) == 0;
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

    /** Trophy Score: right-clicking a mounted trophy bare-handed shows its species and score on a parchment page. */
    private static void onInspectTrophy(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.getMainHandItem().isEmpty() || !NicheActs.real(p) || !ExileSkills.has(p, TROPHY_SCORE)
                || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        Optional<ResourceLocation> species = HuntTrophies.mountedAt(level, pos);
        if (species.isEmpty()) return;
        BlockEntity be = level.getBlockEntity(pos);
        int score = HuntTrophies.score(be);
        Component name = BuiltInRegistries.ENTITY_TYPE.getOptional(species.get())
                .map(net.minecraft.world.entity.EntityType::getDescription)
                .orElseGet(() -> Component.literal(species.get().toString()));
        Cue.read(p, List.of(
                Component.translatable("exile_core.hunt.trophy_card", name),
                Component.translatable("exile_core.hunt.trophy_score", score > 0 ? score : 50)));
    }
}
