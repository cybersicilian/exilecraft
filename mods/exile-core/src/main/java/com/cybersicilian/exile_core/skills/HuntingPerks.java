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
            HUNTING_LODGE = "hunting.hunting_lodge", BEDDING_GROUNDS = "hunting.bedding_grounds",
            QUARRY_SIGN = "hunting.quarry_sign", LEGENDARY_GAME = "hunting.legendary_game";
    static final String LEGENDARY_KEY = "exile_legendary_game", LEGENDARY_DAY_KEY = "exile_legendary_day",
            TRACKS_KEY = "exile_quarry_tracks";
    /** Guaranteed mount drop cadence and per-kill random odds (1 in N) under {@link #MOUNT}. */
    public static final int MOUNT_EVERY = 10, MOUNT_ODDS = 5;
    /** Blades that dress a kill: {@code c:tools/knife} (Farmer's Delight's knives, Tinkers' dagger). */
    public static final TagKey<Item> KNIVES = TagKey.create(net.minecraft.core.registries.Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "tools/knife"));

    private HuntingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HuntingPerks::onInspectTrophy);
        NeoForge.EVENT_BUS.addListener(HuntingPerks::onTrackTick);
        NeoForge.EVENT_BUS.addListener(HuntingPerks::onLegendaryDeath);
    }

    /** Whether {@code entity} is crowned as a biome's Legendary Quarry ({@link #LEGENDARY_GAME}). */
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

    /** Legendary Game: slaying a crowned Legendary Quarry always drops a prime-score trophy. */
    private static void onLegendaryDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        LivingEntity victim = e.getEntity();
        if (!isLegendaryQuarry(victim)) return;
        net.minecraft.world.item.ItemStack trophy = HuntTrophies.trophyFor(victim, 50);
        if (!trophy.isEmpty()) {
            net.minecraft.world.level.block.Block.popResource(p.serverLevel(), victim.blockPosition(), trophy);
        }
        com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.HUNTING, 12.0,
                "legendary:" + BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()));
    }

    /** Slow tick: Bedding Grounds (night highlights resting game) and Legendary Game (daily biome quarry sign). */
    private static void onTrackTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 160 != 53 || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        if (level.isNight() && p.isSecondaryUseActive() && ExileSkills.has(p, BEDDING_GROUNDS)) {
            for (net.minecraft.world.entity.animal.Animal a : level.getEntitiesOfClass(
                    net.minecraft.world.entity.animal.Animal.class, p.getBoundingBox().inflate(32), LivingEntity::isAlive)) {
                a.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.GLOWING, 160, 0, true, false));
            }
        }
        if (ExileSkills.has(p, LEGENDARY_GAME)) {
            long today = level.getDayTime() / 24000L;
            if (!p.getPersistentData().contains(LEGENDARY_DAY_KEY) || p.getPersistentData().getLong(LEGENDARY_DAY_KEY) < today) {
                for (net.minecraft.world.entity.animal.Animal a : level.getEntitiesOfClass(
                        net.minecraft.world.entity.animal.Animal.class, p.getBoundingBox().inflate(32),
                        x -> x.isAlive() && !x.isBaby() && !isLegendaryQuarry(x))) {
                    a.getPersistentData().putBoolean(LEGENDARY_KEY, true);
                    a.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.GLOWING, 2400, 0, true, false));
                    a.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 2400, 0, true, false));
                    p.getPersistentData().putLong(LEGENDARY_DAY_KEY, today);
                    Cue.mark(p, a.blockPosition());
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                            a.getX(), a.getY() + 1.2, a.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
                    break;
                }
            }
        }
    }

    /** Trophy Score (inspect mounted trophy) and Quarry Sign (sneak-use knife or hand on ground to read nearby tracks). */
    private static void onInspectTrophy(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();

        // Quarry Sign: sneak-use bare hand or knife on ground to read nearest wild creature's tracks
        if (p.isSecondaryUseActive() && (p.getMainHandItem().isEmpty() || p.getMainHandItem().is(KNIVES))
                && ExileSkills.has(p, QUARRY_SIGN)) {
            net.minecraft.world.entity.animal.Animal quarry = level.getEntitiesOfClass(
                    net.minecraft.world.entity.animal.Animal.class, p.getBoundingBox().inflate(32), LivingEntity::isAlive)
                    .stream().min(java.util.Comparator.comparingDouble(a -> a.distanceToSqr(p))).orElse(null);
            if (quarry != null) {
                String id = BuiltInRegistries.ENTITY_TYPE.getKey(quarry.getType()).toString();
                String prev = p.getPersistentData().getString(TRACKS_KEY);
                if (!prev.contains(id)) {
                    p.getPersistentData().putString(TRACKS_KEY, prev.isEmpty() ? id : prev + "," + id);
                }
                Cue.mark(p, quarry.blockPosition());
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 5, 0.2, 0.1, 0.2, 0.02);
                com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.HUNTING, 3.0, "quarry:" + id);
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                return;
            }
        }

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
                Component.translatable("exile_core.hunt.trophy_score", score > 0 ? score : 50)));
    }
}
