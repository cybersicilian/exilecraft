package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd-jobs Wave 4 perk verbs (#1821), finishing nine niche trees to 100% live (together with {@code Arson.NOT_ME} for
 * Arson, 10 entire trees finished):
 * <ul>
 *   <li><b>Bomb Squad — Shaped Charge</b> ({@code bomb_squad.shaped_charge}): sneak-ignite TNT with flint &amp; steel
 *       to blast a directional cone forward while leaving blocks behind intact.</li>
 *   <li><b>Fasting — Vision Quest</b> ({@code fasting.vision_quest}): fasting three days in a row grants a night-vision
 *       epiphany and golden bearing toward distant ground.</li>
 *   <li><b>Grave Robbing — Fill It In</b> ({@code grave_robbing.fill_it_in}): sneak-placing dirt back over a dug spot
 *       smooths it untouched, calming nearby undead and clearing grave heat.</li>
 *   <li><b>Insomnia — Up All Night</b> ({@code insomnia.up_all_night}): while awake at night, nearby townsfolk stay
 *       alert and keep working with a speed/haste pulse.</li>
 *   <li><b>Gossip — Tall Tales &amp; Snitch</b> ({@code gossip.tall_tales}, {@code gossip.snitch}): boast of a boss
 *       trophy to a villager for standing; report nearby raiders to an iron golem so it marches on them.</li>
 *   <li><b>Petting — Trick &amp; Beast Talk</b> ({@code petting.trick}, {@code petting.beast_talk}): teach a tamed pet
 *       sit/heel/fetch on sneak-pat; pat any animal bare-handed to read its food wish via {@link Cue}.</li>
 *   <li><b>Plundering — Trophy &amp; Dread Name</b> ({@code plundering.trophy}, {@code plundering.dread_name}): hang a
 *       raider banner to ward your hall; after three plunders, nearby raiders lose heart and flee.</li>
 *   <li><b>Waste Management — Garbage Day &amp; Landlord</b> ({@code waste_management.garbage_day},
 *       {@code waste_management.landlord}): weekly town landfill deliveries pay a coin; sneak-haul town junk into a
 *       composter near villagers for pay.</li>
 *   <li><b>Hats — Thinking Cap, Hats Off &amp; Mad Hatter</b> ({@code hats.thinking_cap}, {@code hats.hats_off},
 *       {@code hats.mad_hatter}): first craft of the day in a new hat spares an ingredient; gift a hat to a villager for
 *       standing; once a day pull a worn hat and small surprise out of thin air.</li>
 * </ul>
 */
public final class OddJobsWaveFourPerks {
    public static final String SHAPED_CHARGE = "bomb_squad.shaped_charge",
            VISION_QUEST = "fasting.vision_quest",
            FILL_IT_IN = "grave_robbing.fill_it_in",
            UP_ALL_NIGHT = "insomnia.up_all_night",
            TALL_TALES = "gossip.tall_tales",
            SNITCH = "gossip.snitch",
            TRICK = "petting.trick",
            BEAST_TALK = "petting.beast_talk",
            TROPHY = "plundering.trophy",
            DREAD_NAME = "plundering.dread_name",
            GARBAGE_DAY = "waste_management.garbage_day",
            LANDLORD = "waste_management.landlord",
            THINKING_CAP = "hats.thinking_cap",
            HATS_OFF = "hats.hats_off",
            MAD_HATTER = "hats.mad_hatter";

    static final String FAST_DAYS_KEY = "exile_fast_days", FAST_LAST_DAY_KEY = "exile_fast_last_day",
            GRAVE_CLEAR_KEY = "exile_grave_clear_until", PLUNDER_COUNT_KEY = "exile_plunder_count",
            GARBAGE_WEEK_KEY = "exile_garbage_week", THINK_DAY_KEY = "exile_think_hat_day",
            CRAFTED_HATS_KEY = "exile_crafted_hats", WORN_HATS_KEY = "exile_worn_hats",
            MAD_HAT_DAY_KEY = "exile_mad_hat_day", TALL_TALES_DAY_KEY = "exile_tall_tales_day",
            PET_TRICK_KEY = "exile_pet_trick";

    private static final Map<Long, Long> TROPHY_BANNERS = new HashMap<>();

    private OddJobsWaveFourPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFourPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFourPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFourPerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFourPerks::onBlockPlace);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFourPerks::onEat);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFourPerks::onCraft);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFourPerks::onTick);
    }

    /** Shaped Charge (sneak-flint&steel on TNT) and Landlord (sneak-haul junk into composter near villagers). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // 1. Bomb Squad: Shaped Charge
        if (state.is(Blocks.TNT) && held.is(Items.FLINT_AND_STEEL) && ExileSkills.has(p, SHAPED_CHARGE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            level.removeBlock(pos, false);
            if (!p.getAbilities().instabuild) held.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            Direction dir = p.getDirection();
            blastCone(level, pos, dir, p);
            ExileXp.awardFirst(p, Skill.require("bomb_squad"), 4.0, "shaped_charge");
            return;
        }

        // 2. Waste Management: Landlord (haul town junk into a composter/cauldron near a villager)
        if ((state.is(Blocks.COMPOSTER) || state.is(Blocks.CAULDRON)) && isTownJunk(held)
                && ExileSkills.has(p, LANDLORD)) {
            List<AbstractVillager> folk = level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(24));
            if (folk.isEmpty()) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            int take = Math.min(16, held.getCount());
            if (!p.getAbilities().instabuild) held.shrink(take);
            ItemStack pay = new ItemStack(take >= 8 ? Items.IRON_NUGGET : Items.GOLD_NUGGET, Math.max(1, take / 4));
            if (!p.getInventory().add(pay)) p.drop(pay, false);
            level.playSound(null, pos, SoundEvents.COMPOSTER_FILL_SUCCESS, SoundSource.BLOCKS, 0.9F, 1.1F);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.require("waste_management"), 3.0, "landlord:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
        }
    }

    /** Blasts a forward-directed 3x3x4 cone along {@code dir}, leaving blocks behind {@code origin} intact. */
    static int blastCone(ServerLevel level, BlockPos origin, Direction dir, ServerPlayer p) {
        Direction right = dir.getClockWise();
        int broken = 0;
        for (int depth = 1; depth <= 4; depth++) {
            for (int side = -1; side <= 1; side++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos target = origin.relative(dir, depth).relative(right, side).offset(0, dy, 0);
                    BlockState s = level.getBlockState(target);
                    if (s.isAir() || s.getDestroySpeed(level, target) < 0 || s.getBlock().getExplosionResistance() > 100F) continue;
                    level.destroyBlock(target, true, p);
                    broken++;
                }
            }
        }
        Vec3 center = Vec3.atCenterOf(origin.relative(dir, 2));
        level.playSound(null, origin, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.4F, 1.1F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        return broken;
    }

    /** Mad Hatter: once a day, sneak-use an empty hand in air while bareheaded to pull a worn hat + surprise out of thin air. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !p.getMainHandItem().isEmpty() || !NicheActs.real(p)) return;
        if (!p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() || !ExileSkills.has(p, MAD_HATTER)) return;
        ServerLevel level = p.serverLevel();
        long today = level.getDayTime() / 24000L;
        CompoundTag data = p.getPersistentData();
        if (data.getLong(MAD_HAT_DAY_KEY) == today && data.contains(MAD_HAT_DAY_KEY)) {
            Cue.no(p, p.blockPosition(), Why.TIME);
            return;
        }
        data.putLong(MAD_HAT_DAY_KEY, today);
        ItemStack hat = pickRememberedHat(p);
        p.setItemSlot(EquipmentSlot.HEAD, hat);
        ItemStack surprise = switch (level.random.nextInt(3)) {
            case 0 -> new ItemStack(Items.COOKIE, 2);
            case 1 -> new ItemStack(Items.RABBIT_FOOT);
            default -> new ItemStack(Items.GLOW_BERRIES, 3);
        };
        if (!p.getInventory().add(surprise)) p.drop(surprise, false);
        level.playSound(null, p.blockPosition(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 0.8F, 1.25F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.8, p.getZ(), 8, 0.3, 0.2, 0.3, 0);
        ExileXp.awardFirst(p, Skill.require("hats"), 4.0, "mad_hatter");
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    static ItemStack pickRememberedHat(ServerPlayer p) {
        String raw = p.getPersistentData().getString(WORN_HATS_KEY);
        if (!raw.isEmpty()) {
            String[] ids = raw.split(",");
            String pick = ids[p.getRandom().nextInt(ids.length)];
            Item found = BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(pick)).orElse(null);
            if (found != null && found != Items.AIR) return new ItemStack(found);
        }
        return new ItemStack(Items.LEATHER_HELMET);
    }

    /** Tall Tales, Snitch, Trick, Beast Talk, and Hats Off on entity interaction. */
    private static void onEntityUse(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // 1. Hats Off: sneak-give a hat/helmet to a villager for standing
        if (p.isSecondaryUseActive() && isHat(held) && e.getTarget() instanceof AbstractVillager villager
                && ExileSkills.has(p, HATS_OFF)) {
            if (!villager.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
                Cue.no(p, villager.blockPosition(), Why.FULL);
                return;
            }
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            villager.setItemSlot(EquipmentSlot.HEAD, held.copyWithCount(1));
            if (!p.getAbilities().instabuild) held.shrink(1);
            p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 400, 0, true, false));
            level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.9F, 1.1F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.8, villager.getZ(),
                    6, 0.3, 0.2, 0.3, 0);
            ExileXp.awardFirst(p, Skill.require("hats"), 4.0, "hats_off");
            return;
        }

        // 2. Gossip: Tall Tales (sneak bare-hand on villager while carrying a trophy/star/nether star)
        if (p.isSecondaryUseActive() && held.isEmpty() && e.getTarget() instanceof AbstractVillager villager
                && ExileSkills.has(p, TALL_TALES) && carriesBossTrophy(p)) {
            long today = level.getDayTime() / 24000L;
            if (p.getPersistentData().getLong(TALL_TALES_DAY_KEY) == today && p.getPersistentData().contains(TALL_TALES_DAY_KEY)) {
                Cue.no(p, villager.blockPosition(), Why.TIME);
                return;
            }
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            p.getPersistentData().putLong(TALL_TALES_DAY_KEY, today);
            p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 600, 0, true, false));
            level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.9F, 1.05F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.5, villager.getZ(),
                    8, 0.35, 0.25, 0.35, 0);
            ExileXp.awardFirst(p, Skill.require("gossip"), 4.0, "tall_tales");
            return;
        }

        // 3. Gossip: Snitch (sneak bare-hand on iron golem to march it onto nearest raider/hostile within 48 blocks)
        if (p.isSecondaryUseActive() && held.isEmpty() && e.getTarget() instanceof IronGolem golem
                && ExileSkills.has(p, SNITCH)) {
            Mob threat = findNearestThreat(level, golem, 48.0);
            if (threat == null) {
                Cue.no(p, golem.blockPosition(), Why.EMPTY);
                return;
            }
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            golem.setTarget(threat);
            golem.getNavigation().moveTo(threat, 1.25);
            golem.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0, true, false));
            level.playSound(null, golem.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.9F, 1.15F);
            Cue.done(level, golem.blockPosition());
            ExileXp.awardFirst(p, Skill.require("gossip"), 4.0, "snitch");
            return;
        }

        // 4. Petting: Trick (sneak bare-hand on owned TamableAnimal cycles sit / heel / fetch)
        if (p.isSecondaryUseActive() && held.isEmpty() && e.getTarget() instanceof TamableAnimal pet
                && pet.isOwnedBy(p) && ExileSkills.has(p, TRICK)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            int next = (pet.getPersistentData().getInt(PET_TRICK_KEY) + 1) % 3;
            pet.getPersistentData().putInt(PET_TRICK_KEY, next);
            if (next == 0) {
                pet.setOrderedToSit(true);
            } else if (next == 1) {
                pet.setOrderedToSit(false);
                pet.getNavigation().moveTo(p, 1.3);
            } else {
                pet.setOrderedToSit(false);
                for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, pet.getBoundingBox().inflate(12))) {
                    drop.teleportTo(p.getX(), p.getY(), p.getZ());
                    break;
                }
            }
            level.playSound(null, pet.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.3F);
            level.sendParticles(ParticleTypes.HEART, pet.getX(), pet.getY() + 0.8, pet.getZ(), 4, 0.25, 0.2, 0.25, 0);
            ExileXp.awardFirst(p, Skill.require("petting"), 3.0, "trick:" + next);
            return;
        }

        // 5. Petting: Beast Talk (bare-hand pat on any Animal reveals its thought/food wish diegetically)
        if (!p.isSecondaryUseActive() && held.isEmpty() && e.getTarget() instanceof Animal animal
                && ExileSkills.has(p, BEAST_TALK)) {
            ItemStack wish = animal.isInLove() ? ItemStack.EMPTY : new ItemStack(Items.WHEAT);
            if (wish.isEmpty()) {
                Cue.done(level, animal.blockPosition().above());
            } else {
                Cue.want(p, animal.blockPosition().above(), wish);
            }
            level.playSound(null, animal.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.NEUTRAL, 0.5F, 1.2F);
            ExileXp.awardFirst(p, Skill.require("petting"), 2.0, "beast_talk:" + BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()));
        }
    }

    /** Grave Robbing: Fill It In (sneak-place dirt over dug grave) and Plundering: Trophy (hang a banner). */
    private static void onBlockPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState placed = e.getPlacedBlock();

        if (p.isSecondaryUseActive() && placed.is(BlockTags.DIRT) && ExileSkills.has(p, FILL_IT_IN)) {
            p.getPersistentData().putLong(GRAVE_CLEAR_KEY, level.getGameTime() + 1200L);
            level.sendParticles(ParticleTypes.COMPOSTER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    4, 0.25, 0.1, 0.25, 0);
            ExileXp.awardFirst(p, Skill.require("grave_robbing"), 3.0, "fill_it_in");
            return;
        }

        if (placed.is(BlockTags.BANNERS) && ExileSkills.has(p, TROPHY)) {
            TROPHY_BANNERS.put(pos.asLong(), level.getGameTime());
            if (TROPHY_BANNERS.size() > 256) TROPHY_BANNERS.clear();
            level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    6, 0.25, 0.3, 0.25, 0.05);
            ExileXp.awardFirst(p, Skill.require("plundering"), 3.0, "trophy_banner");
        }
    }

    /** True when a plundered trophy banner was hung near {@code pos} ({@link #TROPHY}). */
    public static boolean hasPlunderTrophyNear(BlockPos pos) {
        for (long key : TROPHY_BANNERS.keySet()) {
            BlockPos b = BlockPos.of(key);
            if (b.distSqr(pos) <= 32.0 * 32.0) return true;
        }
        return false;
    }

    /** Fasting: eating resets the Vision Quest consecutive-day fast streak. */
    private static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getItem().has(DataComponents.FOOD)) return;
        p.getPersistentData().putInt(FAST_DAYS_KEY, 0);
    }

    /** Thinking Cap: first craft of the day in a hat you've never crafted in spares one ingredient. */
    private static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, THINKING_CAP)) return;
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        if (head.isEmpty()) return;
        ServerLevel level = p.serverLevel();
        long today = level.getDayTime() / 24000L;
        CompoundTag data = p.getPersistentData();
        if (data.getLong(THINK_DAY_KEY) == today && data.contains(THINK_DAY_KEY)) return;
        String hatId = BuiltInRegistries.ITEM.getKey(head.getItem()).toString();
        String seen = data.getString(CRAFTED_HATS_KEY);
        if (seen.contains(hatId)) return;
        Container inv = e.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack ing = inv.getItem(i);
            if (!ing.isEmpty()) {
                ItemStack refund = ing.copyWithCount(1);
                if (!p.getInventory().add(refund)) p.drop(refund, false);
                data.putLong(THINK_DAY_KEY, today);
                data.putString(CRAFTED_HATS_KEY, seen.isEmpty() ? hatId : seen + "," + hatId);
                level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, 1.3F);
                ExileXp.awardFirst(p, Skill.require("hats"), 4.0, "thinking_cap:" + hatId);
                return;
            }
        }
    }

    /** Slow player tick: Vision Quest, Up All Night, Dread Name, Garbage Day, and remembering worn hats for Mad Hatter. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 100 != 41 || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        CompoundTag data = p.getPersistentData();

        // Remember worn hats for Mad Hatter
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!head.isEmpty() && ExileSkills.has(p, MAD_HATTER)) {
            String id = BuiltInRegistries.ITEM.getKey(head.getItem()).toString();
            String worn = data.getString(WORN_HATS_KEY);
            if (!worn.contains(id) && worn.length() < 512) {
                data.putString(WORN_HATS_KEY, worn.isEmpty() ? id : worn + "," + id);
            }
        }

        // 1. Fasting: Vision Quest (3 consecutive days without eating)
        if (ExileSkills.has(p, VISION_QUEST) && p.getFoodData().getFoodLevel() <= 10) {
            long today = level.getDayTime() / 24000L;
            if (!data.contains(FAST_LAST_DAY_KEY) || data.getLong(FAST_LAST_DAY_KEY) < today) {
                data.putLong(FAST_LAST_DAY_KEY, today);
                int days = data.getInt(FAST_DAYS_KEY) + 1;
                data.putInt(FAST_DAYS_KEY, days);
                if (days >= 3) {
                    triggerVisionQuest(p);
                    data.putInt(FAST_DAYS_KEY, 0);
                }
            }
        }

        // 2. Insomnia: Up All Night (awake at night keeps nearby townsfolk working with speed/haste)
        if (level.isNight() && ExileSkills.has(p, UP_ALL_NIGHT)) {
            for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(24))) {
                if (v.isSleeping()) v.stopSleeping();
                v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 140, 0, true, false));
                level.sendParticles(ParticleTypes.END_ROD, v.getX(), v.getY() + 1.8, v.getZ(), 1, 0.15, 0.1, 0.15, 0);
            }
        }

        // 3. Plundering: Dread Name (after 3 plunders, nearby raiders lose heart and flee)
        if (ExileSkills.has(p, DREAD_NAME) && data.getInt(PLUNDER_COUNT_KEY) >= 3) {
            for (Raider raider : level.getEntitiesOfClass(Raider.class, p.getBoundingBox().inflate(12), LivingEntity::isAlive)) {
                raider.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 0, true, false));
                Vec3 away = DefaultRandomPos.getPosAway(raider, 16, 4, p.position());
                if (away != null) raider.getNavigation().moveTo(away.x, away.y, away.z, 1.25);
                if (!raider.getPersistentData().getBoolean("exile_dread_fled")) {
                    raider.getPersistentData().putBoolean("exile_dread_fled", true);
                    Block.popResource(level, raider.blockPosition(), new ItemStack(Items.IRON_NUGGET, 3));
                }
            }
        }

        // 4. Waste Management: Garbage Day (once per week near a composter + villagers, receive compost & coin)
        if (ExileSkills.has(p, GARBAGE_DAY)) {
            long week = (level.getDayTime() / 24000L) / 7L;
            if (!data.contains(GARBAGE_WEEK_KEY) || data.getLong(GARBAGE_WEEK_KEY) < week) {
                List<AbstractVillager> nearFolk = level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(16));
                if (!nearFolk.isEmpty() && hasComposterNear(level, p.blockPosition())) {
                    data.putLong(GARBAGE_WEEK_KEY, week);
                    ItemStack tip = new ItemStack(Items.GOLD_NUGGET, 4);
                    if (!p.getInventory().add(tip)) p.drop(tip, false);
                    level.playSound(null, p.blockPosition(), SoundEvents.VILLAGER_TRADE, SoundSource.NEUTRAL, 0.8F, 1.0F);
                    ExileXp.awardFirst(p, Skill.require("waste_management"), 5.0, "garbage_day");
                }
            }
        }
    }

    /** Triggers the Vision Quest epiphany: Night Vision + golden bearing sparks pointing outward. */
    static void triggerVisionQuest(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200, 0, true, false));
        p.addEffect(new MobEffectInstance(MobEffects.LUCK, 1200, 0, true, false));
        Vec3 look = p.getLookAngle().normalize();
        for (int i = 1; i <= 6; i++) {
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + look.x * i, p.getEyeY() + 0.2,
                    p.getZ() + look.z * i, 2, 0.1, 0.1, 0.1, 0);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.9F, 1.2F);
        ExileXp.awardFirst(p, Skill.require("fasting"), 6.0, "vision_quest");
    }

    static boolean isTownJunk(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.ROTTEN_FLESH) || stack.is(Items.POISONOUS_POTATO)
                || stack.is(Items.DIRT) || stack.is(Items.COBBLESTONE) || stack.is(Items.GRAVEL) || stack.is(Items.STICK));
    }

    static boolean isHat(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.CARVED_PUMPKIN)) return true;
        return stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == EquipmentSlot.HEAD;
    }

    private static boolean carriesBossTrophy(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            if (s.is(Items.NETHER_STAR) || s.is(Items.DRAGON_EGG) || s.is(Items.DRAGON_HEAD)) return true;
            String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
            if (path.contains("trophy") || path.contains("horn") || path.contains("lodestar") || path.contains("core")) return true;
        }
        return false;
    }

    private static Mob findNearestThreat(ServerLevel level, IronGolem golem, double radius) {
        Mob best = null;
        double bestDist = Double.MAX_VALUE;
        for (Mob m : level.getEntitiesOfClass(Mob.class, golem.getBoundingBox().inflate(radius),
                m -> m.isAlive() && (m instanceof Raider || m instanceof Enemy))) {
            double d = m.distanceToSqr(golem);
            if (d < bestDist) {
                bestDist = d;
                best = m;
            }
        }
        return best;
    }

    private static boolean hasComposterNear(ServerLevel level, BlockPos center) {
        for (BlockPos probe : BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 2, 6))) {
            if (level.isLoaded(probe) && (level.getBlockState(probe).is(Blocks.COMPOSTER) || level.getBlockState(probe).is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN))) {
                return true;
            }
        }
        return false;
    }
}
