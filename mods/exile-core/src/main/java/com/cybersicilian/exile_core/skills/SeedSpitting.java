package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Seed Spitting's verb and its perks (#2421). Eating fruit leaves seeds in your mouth (a melon slice four, anything
 * else one) for a minute. From Seed Spitting 20, sneak and use an empty hand at nothing ({@code StrikeVerbs} relays it
 * to {@link #spit}) and you spit one as a little shot: a vanilla snowball tagged {@link #TAG} that shows the seed and
 * whose impact is handled here. The skill's unlocks: Planted (45, a seed landing on farmland plants itself), Cherry
 * Sniper (70, a seed hits as hard as an arrow) and Machine Gun Melon (99, after a melon slice there is no wait between
 * spits). Range grows with {@code seed_spitting.spit_range}.
 * <ul>
 *   <li><b>Trick Shot</b>: a seed bounces off the first block it hits once.</li>
 *   <li><b>Peashooter</b>: sneak-use a reed (bamboo or sugar cane) and the spit goes twice as far.</li>
 *   <li><b>Seed Bomb</b>: a seed landing on bare dirt sprouts grass round it and a flower or two.</li>
 *   <li><b>Sticky Pit</b>: a seed that hits a foe slows it for three seconds.</li>
 *   <li><b>Seedstorm</b>: once a day, a spit with a foe in front of you is a storm of twelve seeds.</li>
 * </ul>
 */
public final class SeedSpitting {
    public static final String TRICK_SHOT = "seed_spitting.trick_shot", PEASHOOTER = "seed_spitting.peashooter",
            SEED_BOMB = "seed_spitting.seed_bomb", STICKY_PIT = "seed_spitting.sticky_pit", SEEDSTORM = "seed_spitting.seedstorm";
    static final String TAG = "exile_spat_seed", BOUNCED = "exile_spat_bounced", STERILE = "exile_spat_sterile", SKILL = "seed_spitting";
    static final int SPIT_AT = 20, PLANTED_AT = 45, SNIPER_AT = 70, MACHINE_GUN_AT = 99;
    static final int IN_MOUTH = 1200, MELON_SEEDS = 4, WAIT = 10, STICKY = 60, STORM_SEEDS = 12;
    static final float SPEED = 1.0F, HARM = 1.0F, SNIPER_HARM = 5.0F, STORM_SPREAD = 14.0F, INACCURACY = 1.0F;
    static final double STORM_REACH = 16, STORM_CONE = 0.7;   // cosine of the half-angle: about 45 degrees
    private static final String MOUTH = "exile_spit_mouth", MOUTH_ITEM = "exile_spit_item", MOUTH_UNTIL = "exile_spit_until",
            MELON = "exile_spit_melon", SPAT_AT = "exile_spit_last";
    private static final TagKey<Item> FRUIT = itemTag("c", "foods/fruit"), BERRIES = itemTag("c", "foods/berry");

    private SeedSpitting() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SeedSpitting::onEat);
        NeoForge.EVENT_BUS.addListener(SeedSpitting::onUseItem);
        NeoForge.EVENT_BUS.addListener(SeedSpitting::onImpact);
    }

    private static TagKey<Item> itemTag(String ns, String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    static int level(ServerPlayer p) {
        return Skill.byId(SKILL).map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    /** Fruit eaten: its seeds wait in your mouth for a minute. */
    private static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack ate = e.getItem();
        boolean melon = ate.is(Items.MELON_SLICE);
        if (!melon && !ate.is(FRUIT) && !ate.is(BERRIES)) return;
        CompoundTag d = p.getPersistentData();
        d.putInt(MOUTH, melon ? MELON_SEEDS : 1);
        d.putString(MOUTH_ITEM, BuiltInRegistries.ITEM.getKey(ate.getItem()).toString());
        d.putLong(MOUTH_UNTIL, p.level().getGameTime() + IN_MOUTH);
        d.putBoolean(MELON, melon);
    }

    /** Peashooter: a sneak-use with a reed in hand spits through it. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !reed(e.getItemStack()) || !ExileSkills.has(p, PEASHOOTER)) return;
        if (shoot(p, 2.0F)) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    static boolean reed(ItemStack s) {
        return s.is(Items.BAMBOO) || s.is(Items.SUGAR_CANE) || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("reed");
    }

    /** StrikeVerbs: sneak and an empty hand used at nothing. Checks its own seeds and level. */
    public static void spit(ServerPlayer p) {
        if (p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) shoot(p, 1.0F);
    }

    /** Spits one seed (or, once a day with Seedstorm, a storm); false when there is nothing to spit. */
    static boolean shoot(ServerPlayer p, float reach) {
        CompoundTag d = p.getPersistentData();
        long now = p.level().getGameTime();
        int seeds = d.getInt(MOUTH), lvl = level(p);
        if (seeds <= 0 || now > d.getLong(MOUTH_UNTIL) || lvl < SPIT_AT) return false;
        boolean machineGun = d.getBoolean(MELON) && lvl >= MACHINE_GUN_AT;
        if (!machineGun && now - d.getLong(SPAT_AT) < WAIT) return false;
        d.putLong(SPAT_AT, now);
        ItemStack shown = seedOf(d.getString(MOUTH_ITEM));
        float speed = SPEED * reach * (float) (1 + ExileSkills.bonus(p, "seed_spitting.spit_range"));
        if (ExileSkills.has(p, SEEDSTORM) && foeAhead(p) && NicheActs.oncePerDay(p, "seedstorm")) {
            for (int i = 0; i < STORM_SEEDS; i++) launch(p, shown, speed, STORM_SPREAD);
            d.putInt(MOUTH, 0);
        } else {
            launch(p, shown, speed, INACCURACY);
            if (!machineGun) d.putInt(MOUTH, seeds - 1);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 0.6F, 1.6F);
        return true;
    }

    private static void launch(ServerPlayer p, ItemStack shown, float speed, float spread) {
        Snowball seed = new Snowball(p.level(), p);
        seed.setItem(shown.isEmpty() ? new ItemStack(Items.BEETROOT_SEEDS) : shown);   // a fruit with no seed of its own shows a plain one
        seed.addTag(TAG);
        if (shown.isEmpty()) seed.addTag(STERILE);   // ...and plants nothing
        seed.shootFromRotation(p, p.getXRot(), p.getYRot(), 0.0F, speed, spread);
        p.level().addFreshEntity(seed);
    }

    private static boolean foeAhead(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        List<LivingEntity> near = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(STORM_REACH),
                m -> m instanceof Enemy && m.isAlive() && m.position().subtract(eye).normalize().dot(look) > STORM_CONE);
        return !near.isEmpty();
    }

    /** The seed a fruit shows in flight and plants: melon seeds, the berry itself, a "_seed(s)" item of its mod, or none. */
    static ItemStack seedOf(String fruitId) {
        ResourceLocation id = ResourceLocation.tryParse(fruitId);
        Item fruit = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        if (fruit == Items.MELON_SLICE) return new ItemStack(Items.MELON_SEEDS);
        if (fruit instanceof BlockItem) return new ItemStack(fruit);
        if (id != null) {
            for (String path : new String[] {id.getPath() + "_seeds", id.getPath() + "_seed", id.getPath().replace("item", "seeditem")}) {
                Item seed = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), path));
                if (seed != Items.AIR) return new ItemStack(seed);
            }
        }
        return ItemStack.EMPTY;
    }

    /** A spat seed lands: its harm and Sticky Pit on a body; Trick Shot, Planted and Seed Bomb on a block. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball s) || !s.getTags().contains(TAG) || s.level().isClientSide()) return;
        ServerPlayer p = s.getOwner() instanceof ServerPlayer o ? o : null;
        if (e.getRayTraceResult() instanceof EntityHitResult hit) {
            if (!(hit.getEntity() instanceof LivingEntity struck) || struck == p) return;
            e.setCanceled(true);
            s.discard();
            struck.hurt(s.damageSources().thrown(s, p), p != null && level(p) >= SNIPER_AT ? SNIPER_HARM : HARM);
            if (p != null && ExileSkills.has(p, STICKY_PIT)) {
                struck.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STICKY, 1), p);
            }
        } else if (e.getRayTraceResult() instanceof BlockHitResult hit && p != null) {
            if (!s.getTags().contains(BOUNCED) && ExileSkills.has(p, TRICK_SHOT)) {
                e.setCanceled(true);
                bounce(s, hit);
                return;
            }
            land(p, (ServerLevel) s.level(), hit, s.getTags().contains(STERILE) ? ItemStack.EMPTY : s.getItem());
        }
    }

    /** Trick Shot: the seed's velocity mirrors across the face it struck, at three quarters of its speed. */
    static void bounce(Snowball s, BlockHitResult hit) {
        s.addTag(BOUNCED);
        Direction face = hit.getDirection();
        Vec3 v = s.getDeltaMovement();
        Vec3 out = switch (face.getAxis()) {
            case X -> new Vec3(-v.x, v.y, v.z);
            case Y -> new Vec3(v.x, -v.y, v.z);
            case Z -> new Vec3(v.x, v.y, -v.z);
        };
        Vec3 at = hit.getLocation().add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.05));
        s.setPos(at);
        s.setDeltaMovement(out.scale(0.75));
        s.level().playSound(null, BlockPos.containing(at), SoundEvents.WOOD_HIT, SoundSource.PLAYERS, 0.4F, 2.0F);
    }

    /** Planted (farmland) and Seed Bomb (bare dirt), on the block the seed came down on. */
    static void land(ServerPlayer p, ServerLevel level, BlockHitResult hit, ItemStack seed) {
        if (hit.getDirection() != Direction.UP) return;
        BlockPos ground = hit.getBlockPos(), above = ground.above();
        BlockState under = level.getBlockState(ground);
        if (under.is(Blocks.FARMLAND) && level(p) >= PLANTED_AT && level.isEmptyBlock(above)
                && seed.getItem() instanceof BlockItem crop) {
            BlockState plant = crop.getBlock().defaultBlockState();
            if (plant.canSurvive(level, above) && level.setBlockAndUpdate(above, plant))
                ExileServices.cropTraits().planted(level, above, plant, seed);
        } else if (bare(level, ground) && ExileSkills.has(p, SEED_BOMB)) {
            sprout(level, ground);
        }
    }

    static boolean bare(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return (s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT)) && level.isEmptyBlock(pos.above());
    }

    /** Seed Bomb: bare dirt in a 3x3 round the seed greens, and one or two of the new grass blocks flower. */
    static void sprout(ServerLevel level, BlockPos centre) {
        var flowers = BuiltInRegistries.BLOCK.getTag(BlockTags.SMALL_FLOWERS);
        int flowered = 0, want = 1 + level.random.nextInt(2);
        for (BlockPos at : BlockPos.betweenClosed(centre.offset(-1, 0, -1), centre.offset(1, 0, 1))) {
            if (!bare(level, at)) continue;
            level.setBlockAndUpdate(at, Blocks.GRASS_BLOCK.defaultBlockState());
            if (flowered < want && flowers.isPresent() && level.random.nextInt(3) == 0) {
                var pick = flowers.get().getRandomElement(level.random);
                if (pick.isPresent()) {
                    Block flower = pick.get().value();
                    BlockState bloom = flower.defaultBlockState();
                    if (bloom.canSurvive(level, at.above())) {
                        level.setBlockAndUpdate(at.above(), bloom);
                        flowered++;
                    }
                }
            }
        }
        level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, centre.above(), 0);
    }
}
