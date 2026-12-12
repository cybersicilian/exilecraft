package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Odd-jobs wave 3 perk verbs (#1821), finishing nine niche trees to 100% live:
 * <ul>
 *   <li><b>Firemaking — Firebreak</b> ({@code firemaking.firebreak}): putting out a fire snuffs flames within 3 blocks
 *       and pops charcoal from charred wood beside it.</li>
 *   <li><b>Spelunking — Glow Smear</b> ({@code spelunking.glow_smear}): sneak-use glow lichen on cave rock to smear a
 *       lasting trail mark without spending the lichen.</li>
 *   <li><b>Hugging — Don't Let Go</b> ({@code hugging.don_t_let_go}): a friend standing safely within 4 blocks catches
 *       you when you fall, cancelling fall damage.</li>
 *   <li><b>Licking — Acquired Taste</b> ({@code licking.acquired_taste}): sneak-use a mob drop to study its creature
 *       in the Bestiary.</li>
 *   <li><b>Getting Ambushed — Check Corners</b> ({@code getting_ambushed.check_corners}): crouching beside a wall
 *       briefly highlights hostiles lurking out of sight within 10 blocks.</li>
 *   <li><b>Improvised Armour — Dented &amp; Spare Parts</b> ({@code improvised_armour.dented},
 *       {@code improvised_armour.spare_parts}): taking a hit in junk armour dents it to charge your next melee blow,
 *       and shakes loose salvage parts.</li>
 *   <li><b>Rustling — Horse Thief &amp; Long Rope</b> ({@code rustling.horse_thief}, {@code rustling.long_rope}):
 *       yank a hostile rider off their mount and ride away; sneak-leash up to 5 nearby animals at once.</li>
 *   <li><b>Pyrotechnics — Fuse Timing &amp; Crowd Pleaser</b> ({@code pyrotechnics.fuse_timing},
 *       {@code pyrotechnics.crowd_pleaser}): sneak-use a firework rocket to dial its flight duration (1–3); launching
 *       rockets delights nearby townsfolk.</li>
 *   <li><b>Vandalism — Tag &amp; Demolition Derby</b> ({@code vandalism.tag}, {@code vandalism.demolition_derby}):
 *       sneak-use any dye on a wall to paint a team waypoint mark; riding fast smashes fences and panes ahead.</li>
 * </ul>
 */
public final class OddJobsWaveThreePerks {
    public static final String FIREBREAK = "firemaking.firebreak",
            GLOW_SMEAR = "spelunking.glow_smear",
            DONT_LET_GO = "hugging.don_t_let_go",
            ACQUIRED_TASTE = "licking.acquired_taste",
            CHECK_CORNERS = "getting_ambushed.check_corners",
            DENTED = "improvised_armour.dented",
            SPARE_PARTS = "improvised_armour.spare_parts",
            HORSE_THIEF = "rustling.horse_thief",
            LONG_ROPE = "rustling.long_rope",
            FUSE_TIMING = "pyrotechnics.fuse_timing",
            CROWD_PLEASER = "pyrotechnics.crowd_pleaser",
            TAG = "vandalism.tag",
            DEMOLITION_DERBY = "vandalism.demolition_derby";

    static final Map<Item, ResourceLocation> DROP_BESTIARY = Map.ofEntries(
            Map.entry(Items.ROTTEN_FLESH, ResourceLocation.withDefaultNamespace("zombie")),
            Map.entry(Items.BONE, ResourceLocation.withDefaultNamespace("skeleton")),
            Map.entry(Items.SPIDER_EYE, ResourceLocation.withDefaultNamespace("spider")),
            Map.entry(Items.STRING, ResourceLocation.withDefaultNamespace("spider")),
            Map.entry(Items.GUNPOWDER, ResourceLocation.withDefaultNamespace("creeper")),
            Map.entry(Items.ENDER_PEARL, ResourceLocation.withDefaultNamespace("enderman")),
            Map.entry(Items.BLAZE_ROD, ResourceLocation.withDefaultNamespace("blaze")),
            Map.entry(Items.SLIME_BALL, ResourceLocation.withDefaultNamespace("slime")),
            Map.entry(Items.PHANTOM_MEMBRANE, ResourceLocation.withDefaultNamespace("phantom")),
            Map.entry(Items.GHAST_TEAR, ResourceLocation.withDefaultNamespace("ghast")),
            Map.entry(Items.MAGMA_CREAM, ResourceLocation.withDefaultNamespace("magma_cube")),
            Map.entry(Items.PRISMARINE_SHARD, ResourceLocation.withDefaultNamespace("guardian")),
            Map.entry(Items.SHULKER_SHELL, ResourceLocation.withDefaultNamespace("shulker")),
            Map.entry(Items.INK_SAC, ResourceLocation.withDefaultNamespace("squid")),
            Map.entry(Items.GLOW_INK_SAC, ResourceLocation.withDefaultNamespace("glow_squid")),
            Map.entry(Items.LEATHER, ResourceLocation.withDefaultNamespace("cow")),
            Map.entry(Items.FEATHER, ResourceLocation.withDefaultNamespace("chicken")),
            Map.entry(Items.RABBIT_FOOT, ResourceLocation.withDefaultNamespace("rabbit")));
    private static final String DENT_CHARGE = "exile_junk_dent";

    private OddJobsWaveThreePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveThreePerks::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveThreePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveThreePerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveThreePerks::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveThreePerks::onFall);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveThreePerks::onTick);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveThreePerks::onDamagePost);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveThreePerks::onIncoming);
    }

    /** Firebreak: extinguishing a fire snuffs flames within 3 blocks and pops charcoal from charred timber. */
    private static void onBlockBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (!(e.getState().getBlock() instanceof BaseFireBlock) || !ExileSkills.has(p, FIREBREAK)) return;
        ServerLevel level = p.serverLevel();
        BlockPos at = e.getPos();
        int snuffed = 0;
        boolean droppedCoal = false;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-3, -2, -3), at.offset(3, 2, 3))) {
            BlockState s = level.getBlockState(q);
            if (!q.equals(at) && s.getBlock() instanceof BaseFireBlock) {
                level.removeBlock(q, false);
                snuffed++;
            } else if (!droppedCoal && (s.is(BlockTags.LOGS_THAT_BURN) || s.is(BlockTags.PLANKS))) {
                Block.popResource(level, q.above(), new ItemStack(Items.CHARCOAL));
                droppedCoal = true;
            }
        }
        if (snuffed > 0 || droppedCoal) {
            level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.1F);
        }
    }

    /** Glow Smear (glow lichen on rock), Tag (dye mark on wall), and Crowd Pleaser (firework launch near townsfolk). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();

        // 1. Glow Smear: sneak-use glow lichen on rock -> lasting glow trail mark without consuming the lichen
        if (p.isSecondaryUseActive() && held.is(Items.GLOW_LICHEN) && ExileSkills.has(p, GLOW_SMEAR)) {
            BlockState hit = level.getBlockState(pos);
            if (hit.is(BlockTags.BASE_STONE_OVERWORLD) || hit.is(Tags.Blocks.STONES)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                Cue.mark(p, pos);
                level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        10, 0.35, 0.35, 0.35, 0.01);
                level.playSound(null, pos, SoundEvents.GLOW_INK_SAC_USE, SoundSource.BLOCKS, 0.6F, 1.3F);
                ExileXp.awardFirst(p, Skill.named("spelunking"), 3.0, "glow_smear:" + pos.getY() / 16);
                return;
            }
        }

        // 2. Tag: sneak-use dye on any wall -> paints a team waypoint mark visible to nearby party members
        if (p.isSecondaryUseActive() && held.getItem() instanceof DyeItem dye && ExileSkills.has(p, TAG)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            int rgb = dye.getDyeColor().getTextureDiffuseColor();
            DustParticleOptions paint = new DustParticleOptions(
                    new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f), 1.4f);
            level.sendParticles(paint, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 16, 0.4, 0.4, 0.4, 0.01);
            Cue.mark(p, pos);
            for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(24.0),
                    a -> a != p && a.isAlive())) {
                Cue.mark(ally, pos);
            }
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.7F, 1.1F);
            ExileXp.awardFirst(p, Skill.named("vandalism"), 3.0, "tag:" + dye.getDyeColor().getName());
            return;
        }

        // 3. Crowd Pleaser: launching a firework rocket near villagers delights them
        if (held.is(Items.FIREWORK_ROCKET) && !p.isSecondaryUseActive() && ExileSkills.has(p, CROWD_PLEASER)) {
            List<AbstractVillager> crowd = level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(20.0));
            if (!crowd.isEmpty()) {
                for (AbstractVillager v : crowd) {
                    v.heal(4.0F);
                    level.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 1.8, v.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
                }
                ExileXp.awardFirst(p, Skill.named("pyrotechnics"), 4.0, "crowd:" + crowd.size());
            }
        }
    }

    /** Acquired Taste (sneak-lick mob drop) and Fuse Timing (sneak-cycle firework flight duration 1..3). */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();

        // 1. Fuse Timing: dial firework rocket flight duration 1 -> 2 -> 3 -> 1
        if (held.is(Items.FIREWORK_ROCKET) && ExileSkills.has(p, FUSE_TIMING)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            int next = cycleFuse(held);
            Cue.glance(p, p.blockPosition(), Cue.Gauge.TIME, next / 3.0);
            p.level().playSound(null, p.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6F, 0.9F + next * 0.2F);
            return;
        }

        // 2. Acquired Taste: lick a mob drop to study its creature in the Bestiary
        ResourceLocation mob = DROP_BESTIARY.get(held.getItem());
        if (mob != null && ExileSkills.has(p, ACQUIRED_TASTE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Bestiary.study(p, mob, 3);
            p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.5F, 1.3F);
            Cue.done(p.serverLevel(), p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("licking"), 4.0, "taste:" + mob);
        }
    }

    /** Cycles {@code rocket}'s flight duration 1 -> 2 -> 3 -> 1 and returns the new duration. */
    public static int cycleFuse(ItemStack rocket) {
        Fireworks cur = rocket.get(DataComponents.FIREWORKS);
        int flight = cur == null ? 1 : cur.flightDuration();
        int next = (flight % 3) + 1;
        rocket.set(DataComponents.FIREWORKS, new Fireworks(next, cur == null ? List.of() : cur.explosions()));
        return next;
    }

    /** Horse Thief (pull hostile off mount) and Long Rope (sneak-lead up to 5 nearby animals). */
    private static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        Entity target = e.getTarget();

        // 1. Horse Thief: pull a hostile rider off their mount and climb aboard
        if (ExileSkills.has(p, HORSE_THIEF)) {
            Entity mount = target.getVehicle() != null && target instanceof Enemy ? target.getVehicle()
                    : target.getFirstPassenger() instanceof Enemy ? target : null;
            if (mount != null && mount.getFirstPassenger() instanceof LivingEntity rider && rider instanceof Enemy) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                rider.stopRiding();
                rider.knockback(0.8, p.getX() - rider.getX(), p.getZ() - rider.getZ());
                p.startRiding(mount, true);
                p.level().playSound(null, mount.blockPosition(), SoundEvents.HORSE_SADDLE, SoundSource.PLAYERS, 0.8F, 1.1F);
                ExileXp.awardFirst(p, Skill.named("rustling"), 5.0, "horse_thief:" + BuiltInRegistries.ENTITY_TYPE.getKey(mount.getType()));
                return;
            }
        }

        // 2. Long Rope: sneak-use a Lead on an animal to tether up to 5 nearby untethered animals at once
        if (p.isSecondaryUseActive() && p.getMainHandItem().is(Items.LEAD)
                && target instanceof Animal && ExileSkills.has(p, LONG_ROPE)) {
            int tethered = 0;
            for (Animal a : p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(8.0),
                    an -> an.isAlive() && !an.isLeashed())) {
                if (tethered >= 5) break;
                a.setLeashedTo(p, true);
                tethered++;
            }
            if (tethered > 0) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                p.level().playSound(null, p.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 0.8F, 1.2F);
                ExileXp.awardFirst(p, Skill.named("rustling"), 4.0, "long_rope:" + tethered);
            }
        }
    }

    /** Don't Let Go: a friend standing safely on the ground within 4 blocks catches a falling player. */
    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getDistance() < 4.0F || !NicheActs.real(p)) return;
        boolean selfHas = ExileSkills.has(p, DONT_LET_GO);
        ServerPlayer catcher = null;
        for (ServerPlayer friend : p.serverLevel().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(4.0),
                f -> f != p && f.isAlive() && f.onGround() && !f.isSpectator())) {
            if (selfHas || ExileSkills.has(friend, DONT_LET_GO)) {
                catcher = friend;
                break;
            }
        }
        if (catcher == null) return;
        e.setCanceled(true);
        Vec3 pull = catcher.position().subtract(p.position()).scale(0.35);
        p.setDeltaMovement(pull.x, 0.1, pull.z);
        p.hurtMarked = true;
        Cue.burst(p.serverLevel(), p.position().add(0, 1.2, 0), SoundEvents.AMETHYST_BLOCK_CHIME,
                0.7F, 1.3F, ParticleTypes.HEART, 5);
    }

    /** Check Corners (crouch beside wall to glimpse hidden hostiles) and Demolition Derby (fast mount smashes fences/panes). */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;

        // 1. Check Corners: while sneaking next to a solid wall, briefly glow hostiles lurking out of sight
        if (p.tickCount % 20 == 7 && p.isCrouching() && ExileSkills.has(p, CHECK_CORNERS)) {
            ServerLevel level = p.serverLevel();
            BlockPos eye = BlockPos.containing(p.getEyePosition());
            boolean nearWall = !level.getBlockState(eye.north()).isAir() || !level.getBlockState(eye.south()).isAir()
                    || !level.getBlockState(eye.east()).isAir() || !level.getBlockState(eye.west()).isAir();
            if (nearWall) {
                for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(10.0),
                        mob -> mob instanceof Enemy && mob.isAlive() && !p.hasLineOfSight(mob))) {
                    m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 45, 0, true, false, false));
                }
            }
        }

        // 2. Demolition Derby: riding a mount or vehicle at speed smashes fences and glass panes ahead
        if (p.tickCount % 4 == 0 && p.isPassenger() && ExileSkills.has(p, DEMOLITION_DERBY)) {
            Entity vehicle = p.getVehicle();
            if (vehicle != null && vehicle.getDeltaMovement().horizontalDistanceSqr() > 0.04) {
                Vec3 look = vehicle.getDeltaMovement().multiply(1, 0, 1).normalize();
                BlockPos ahead = BlockPos.containing(vehicle.position().add(look.scale(1.2)).add(0, 0.5, 0));
                ServerLevel level = p.serverLevel();
                BlockState state = level.getBlockState(ahead);
                if (isSmashable(state)) {
                    level.destroyBlock(ahead, true, p);
                }
            }
        }
    }

    static boolean isSmashable(BlockState state) {
        return state.is(BlockTags.FENCES) || state.is(BlockTags.FENCE_GATES) || state.is(Tags.Blocks.GLASS_PANES);
    }

    /**
     * Dented &amp; Spare Parts: taking a real attacker's hit while wearing junk armour stores the blow as a dent for
     * your next melee strike (Dented) and can shake loose useful salvage from the worn junk (Spare Parts).
     */
    private static void onDamagePost(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getNewDamage() <= 0
                || !NicheActs.wears(p, NicheActs.JUNK)) return;
        if (!(e.getSource().getEntity() instanceof LivingEntity attacker) || attacker == p) return;
        if (ExileSkills.has(p, DENTED)) {
            float dent = dentDamage(e.getNewDamage());
            if (dent > 0F) {
                float stored = Math.max(p.getPersistentData().getFloat(DENT_CHARGE), dent);
                p.getPersistentData().putFloat(DENT_CHARGE, stored);
                p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.45F, 1.7F);
            }
        }
        if (ExileSkills.has(p, SPARE_PARTS) && p.getRandom().nextInt(3) == 0) {
            ItemStack drop = firstWornSalvage(p);
            if (!drop.isEmpty()) {
                Block.popResource(p.serverLevel(), p.blockPosition(), drop);
                p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.PLAYERS, 0.4F, 1.5F);
            }
        }
    }

    /** Dented: your next melee strike while wearing junk armour discharges the stored dent into the target. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || !(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p
                || !NicheActs.real(p) || !NicheActs.wears(p, NicheActs.JUNK) || !ExileSkills.has(p, DENTED)) return;
        float dent = p.getPersistentData().getFloat(DENT_CHARGE);
        if (dent <= 0F) return;
        p.getPersistentData().remove(DENT_CHARGE);
        e.setAmount(e.getAmount() + dent);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.55F, 1.35F);
        p.serverLevel().sendParticles(ParticleTypes.CRIT, e.getEntity().getX(), e.getEntity().getEyeY(),
                e.getEntity().getZ(), 8, 0.3, 0.3, 0.3, 0.15);
    }

    static float dentDamage(float incoming) {
        return incoming <= 0F ? 0F : Math.min(6F, Math.max(2F, incoming * 0.5F));
    }

    static ItemStack salvageFor(ItemStack worn) {
        if (worn.isEmpty()) return ItemStack.EMPTY;
        if (worn.is(Items.BARREL)) return new ItemStack(Items.OAK_PLANKS);
        if (worn.is(Items.FLOWER_POT)) return new ItemStack(Items.BRICK);
        if (worn.is(Items.CARVED_PUMPKIN)) return new ItemStack(Items.PUMPKIN_SEEDS);
        return new ItemStack(Items.IRON_NUGGET);
    }

    private static ItemStack firstWornSalvage(ServerPlayer p) {
        for (EquipmentSlot slot : new EquipmentSlot[] {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack piece = p.getItemBySlot(slot);
            if (piece.is(NicheActs.JUNK)) return salvageFor(piece);
        }
        return ItemStack.EMPTY;
    }
}
