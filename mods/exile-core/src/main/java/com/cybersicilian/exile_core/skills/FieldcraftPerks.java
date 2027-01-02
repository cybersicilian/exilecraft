package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Settle and field perks done with the body, a stick and the ground (#3461):
 * <ul>
 *   <li><b>Breakfall</b> ({@code agility.breakfall}): land a fall in a crouch and you roll forward out of it, hurt half
 *       as much and still moving.</li>
 *   <li><b>Quiet Loose</b> ({@code archery.quiet_loose}): an arrow loosed before full draw flies and lands silent.</li>
 *   <li><b>Sound the Ford</b> ({@code exploration.sound_the_ford}) and Fishing's <b>Sounding Line</b>
 *       ({@code fishing.sounding_line}, from HandVerbPerks' crouched string): how deep the water runs, on a dial, and the
 *       bottom marked.</li>
 *   <li><b>Pace Count</b> ({@code exploration.pace_count}): crouch-walk a line and stand: its length in blocks shows at
 *       your feet.</li>
 *   <li><b>Dibble</b> ({@code farming.dibble}): plant crouched and the seed goes into every empty tilled block of the
 *       row ahead, while the seeds last.</li>
 *   <li><b>Ear to the Ground</b> ({@code siegecraft.ear_to_the_ground}): crouch two seconds looking straight down and
 *       whatever moves beneath you is marked.</li>
 *   <li><b>Underhand</b> ({@code throwing.underhand}): drop an item while crouched and it is tossed gently onto the block
 *       you look at.</li>
 *   <li><b>Walking Staff</b> ({@code throwing.walking_staff}): with a spear in hand you step up a block as if it were a
 *       stair.</li>
 *   <li><b>Signal Fire</b> ({@code survivor.signal_fire}): green leaves on a lit campfire send its smoke up high.</li>
 *   <li><b>Weather Sign</b> ({@code naturalist.weather_sign}): watch an animal a moment and, when rain or a storm comes
 *       within the hour, it shows in its manner.</li>
 * </ul>
 */
public final class FieldcraftPerks {
    public static final String BREAKFALL = "agility.breakfall", QUIET_LOOSE = "archery.quiet_loose",
            SOUND_THE_FORD = "exploration.sound_the_ford", SOUNDING_LINE = "fishing.sounding_line",
            PACE_COUNT = "exploration.pace_count", DIBBLE = "farming.dibble", EAR_TO_THE_GROUND = "siegecraft.ear_to_the_ground",
            UNDERHAND = "throwing.underhand", WALKING_STAFF = "throwing.walking_staff", SIGNAL_FIRE = "survivor.signal_fire",
            WEATHER_SIGN = "naturalist.weather_sign";

    /** Breakfall: the share of fall damage that lands, and the roll's push. Quiet Loose: below this speed an arrow was
     *  loosed short of full draw (a full draw leaves at about 3). */
    static final float BREAKFALL_SHARE = 0.5f;
    static final double ROLL = 0.6, HALF_DRAW = 2.0;
    /** How deep a sounding reads; how far a row is dibbled; how long and how steeply one listens at the ground. */
    static final int DEEPEST = 16, DIBBLE_ROW = 8, EAR_TICKS = 40, EAR_DEPTH = 32, EAR_REACH = 16, UNDERHAND_TICKS = 10;
    static final float EAR_PITCH = 75f;
    /** Weather Sign: how far ahead an animal feels the weather (an hour of the day), and how far you watch from. */
    static final long WITHIN_THE_HOUR = 1000;
    static final double WATCH_REACH = 16, WATCH_AIM = 0.97;
    static final ResourceLocation STAFF = Tether.id("walking_staff");

    /** Per player: the crouch last listened through, the last animal watched and when weather was last shown. */
    private static final class Watch {
        long signAt = -WITHIN_THE_HOUR;
        int watched = -1;
    }

    private static final Map<UUID, Watch> WATCH = new ConcurrentHashMap<>();

    private FieldcraftPerks() {}

    public static void init() {
        OffhandUse.register("exile_core.ledger.offhand.staff", FieldcraftPerks::spear);
        NeoForge.EVENT_BUS.addListener(FieldcraftPerks::onJoin);
        NeoForge.EVENT_BUS.addListener(FieldcraftPerks::listen);
        NeoForge.EVENT_BUS.addListener(FieldcraftPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(FieldcraftPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, FieldcraftPerks::onPlace);
        NeoForge.EVENT_BUS.addListener(FieldcraftPerks::onToss);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent e) -> {
            if (e.getEntity() instanceof ItemEntity item && PerkAction.active(item,"underhand")) e.setInvulnerable(true);
        });
        NeoForge.EVENT_BUS.addListener(FieldcraftPerks::onTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) ->
                WATCH.remove(e.getEntity().getUUID()));
    }

    static void breakfall(ServerPlayer p, LivingFallEvent e) {
        e.setDamageMultiplier(e.getDamageMultiplier() * BREAKFALL_SHARE);
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() > 1.0E-4) {
            p.setDeltaMovement(flat.normalize().scale(ROLL).add(0, 0.1, 0));
            p.hurtMarked = true;
        }
        if (NicheActs.rationed(p, Landing.BREAKFALL_KEY, Landing.GAP))
            ExileXp.awardFirst(p, Skill.AGILITY, 4.0, "breakfall");
    }

    /** Quiet Loose: a short-drawn arrow from the holder makes no sound in flight or landing. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow arrow) || !(arrow.getOwner() instanceof ServerPlayer p)
                || !NicheActs.real(p) || arrow.getDeltaMovement().length() >= HALF_DRAW || !ExileSkills.has(p, QUIET_LOOSE)) return;
        arrow.addTag("exile_quiet_loose");
        arrow.setSilent(true);
        ExileXp.awardFirst(p, Skill.named("archery"), 3.0, "quiet_loose");
    }

    /** Sound the Ford: a stick prodded into water. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !p.getMainHandItem().is(Items.STICK) || !ExileSkills.has(p, SOUND_THE_FORD)) return;
        if (sound(p, "exploration")) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** The water the player looks at, sounded: a dial for its depth and the bottom marked; false when no water. */
    public static boolean sound(ServerPlayer p, String skill) {
        ServerLevel level = p.serverLevel();
        HitResult hit = level.clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(6)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, p));
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK
                || !level.getFluidState(bh.getBlockPos()).is(FluidTags.WATER)) return false;
        BlockPos at = bh.getBlockPos();
        int depth = 0;
        while (at.getY() - depth >= level.getMinBuildHeight()
                && level.getFluidState(at.below(depth)).is(FluidTags.WATER)) depth++;
        if (skill.equals("fishing")) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("↧ " + depth + (depth == 1 ? " block" : " blocks")), true);
            int step=Math.max(1,(depth+15)/16);
            for (int i=0;i<depth;i+=step)
                level.sendParticles(p, ParticleTypes.BUBBLE, false, at.getX()+.5,at.getY()-i+.5,at.getZ()+.5,1,0,0,0,0);
        }
        Cue.glance(p, at, Cue.Gauge.WATER, Math.min(1,depth / (double) DEEPEST));
        Cue.mark(p, at.below(depth));
        level.playSound(null, at, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.3f, 1.5f);
        ExileXp.awardFirst(p, Skill.named(skill), 3.0, "sound:" + skill);
        return true;
    }

    /** Signal Fire: leaves on a lit campfire make it a signal fire. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        BlockState state = p.level().getBlockState(e.getPos());
        if (!held.is(ItemTags.LEAVES) || !CampfireBlock.isLitCampfire(state) || state.getValue(CampfireBlock.SIGNAL_FIRE)
                || !ExileSkills.has(p, SIGNAL_FIRE)) return;
        p.level().setBlock(e.getPos(), state.setValue(CampfireBlock.SIGNAL_FIRE, true), Block.UPDATE_ALL);
        if (!p.getAbilities().instabuild) held.shrink(1);
        p.serverLevel().playSound(null, e.getPos(), SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.0f, 0.8f);
        ExileXp.awardFirst(p, Skill.named("survivor"), 3.0, "signal_fire");
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private record Row(ServerLevel level, BlockPos first, Direction ahead, BlockState crop, ItemStack seed) {}
    private static final Map<ServerPlayer, Row> ROWS = new java.util.WeakHashMap<>();

    // NeoForge restores the pre-use hand during placement. Spend only what remains after the placement commits.
    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !p.isShiftKeyDown()
                || !(e.getPlacedBlock().getBlock() instanceof CropBlock crop) || e.getBlockSnapshot().getState() == e.getPlacedBlock()
                || !ExileSkills.has(p, DIBBLE)) return;
        var seeds = p.getMainHandItem();
        if (!(seeds.getItem() instanceof BlockItem bi) || bi.getBlock() != crop || crop.getAge(e.getPlacedBlock()) != 0) return;
        ROWS.put(p, new Row(p.serverLevel(), e.getPos().immutable(), p.getDirection(), e.getPlacedBlock(), seeds.copyWithCount(1)));
    }

    private static void sow(ServerPlayer p, Row row) {
        ServerLevel level = p.serverLevel();
        ItemStack seeds = p.getMainHandItem();
        if (level != row.level() || !level.hasChunkAt(row.first()) || level.getBlockState(row.first()) != row.crop()
                || !ItemStack.isSameItemSameComponents(seeds, row.seed()) || !ExileSkills.has(p, DIBBLE)) return;
        int sown = 0;
        for (int i = 1; i <= DIBBLE_ROW && (p.getAbilities().instabuild || !seeds.isEmpty()); i++) {
            BlockPos at = row.first().relative(row.ahead(), i);
            if (!PerkAction.allowed(p, at) || !level.isEmptyBlock(at) || !level.getBlockState(at.below()).is(Blocks.FARMLAND)
                    || !row.crop().canSurvive(level, at) || !level.setBlock(at, row.crop(), Block.UPDATE_ALL)) break;
            com.cybersicilian.exile_core.api.ExileServices.cropTraits().planted(level, at, row.crop(), row.seed());
            if (!p.getAbilities().instabuild) seeds.shrink(1);
            sown++;
        }
        if (sown > 0) ExileXp.awardFirst(p, Skill.FARMING, 3.0, "dibble");
    }

    /** Underhand: an item dropped crouched is lobbed to land on top of the block looked at. */
    private static void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !p.isShiftKeyDown() || !ExileSkills.has(p, UNDERHAND)) return;
        HitResult hit = p.pick(8, 1.0f, false);
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return;
        ItemEntity item = e.getEntity();
        BlockPos target = bh.getBlockPos();
        var shape = p.level().getBlockState(target).getCollisionShape(p.level(),target);
        if (shape.isEmpty()) return;
        double top = shape.max(Direction.Axis.Y);
        Vec3 to = Vec3.atBottomCenterOf(target).add(0,top,0).subtract(item.position());
        if (!p.level().noCollision(item, item.getBoundingBox().move(to))) return;
        PerkAction.start(item,"underhand",UNDERHAND_TICKS + 2);
        // An item falls 0.04 a tick and keeps 0.98 of its speed: solve for the throw that lands in UNDERHAND_TICKS.
        double carry = 0, fall = 0, keep = 1, drop = 0;
        for (int t = 0; t < UNDERHAND_TICKS; t++) {
            drop = drop + 0.04 * keep;
            fall += drop;
            carry += keep;
            keep *= 0.98;
        }
        item.setDeltaMovement(to.x / carry, (to.y + fall) / carry, to.z / carry);
        ExileXp.awardFirst(p, Skill.named("throwing"), 2.0, "underhand");
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Row row = ROWS.remove(p);
        if (row != null) sow(p, row);
        if (Stance.stoodNow(p) && Stance.lastCrouchTicks(p) >= 20 && ExileSkills.has(p, PACE_COUNT)) paceCount(p);
        if (p.tickCount % 10 != 0) return;
        Watch w = WATCH.computeIfAbsent(p.getUUID(), k -> new Watch());
        if (ExileSkills.has(p, EAR_TO_THE_GROUND) && p.onGround()
                && Stance.crouchingFor(p) >= EAR_TICKS && p.getXRot() >= EAR_PITCH)
            LISTENERS.putIfAbsent(p, Long.MIN_VALUE);
        else LISTENERS.remove(p);
        if (ExileSkills.has(p, WALKING_STAFF)) walkingStaff(p);
        if (p.tickCount % 20 == 0 && ExileSkills.has(p, WEATHER_SIGN)) weatherSign(p, w);
    }

    private static void paceCount(ServerPlayer p) {
        int paces = (int) Math.round(Stance.lastCrouchDistance(p));
        if (paces < 2) return;
        Cue.show(p, p.blockPosition(), new ItemStack(Items.STRING), paces);
        ExileXp.awardFirst(p, Skill.named("exploration"), 2.0, "pace_count");
    }

    private static final Map<ServerPlayer,Long> LISTENERS = new java.util.WeakHashMap<>();

    private static void listen(net.neoforged.neoforge.event.VanillaGameEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || LISTENERS.isEmpty()) return;
        var type = event.getVanillaEvent();
        boolean digging = type.is(net.minecraft.world.level.gameevent.GameEvent.BLOCK_DESTROY);
        if (!digging && !type.is(net.minecraft.world.level.gameevent.GameEvent.STEP)) return;
        var at = event.getEventPosition();
        long now = level.getGameTime();
        for (var entry : LISTENERS.entrySet()) {
            var p = entry.getKey();
            if (entry.getValue() > now || p.level() != level || !p.isAlive() || !p.onGround()
                    || !p.isShiftKeyDown() || p.getXRot() < EAR_PITCH || p == event.getContext().sourceEntity()
                    || at.y > p.getY() - 2 || at.y < p.getY() - EAR_DEPTH
                    || at.subtract(p.position()).horizontalDistanceSqr() > EAR_REACH * EAR_REACH) continue;
            entry.setValue(now + 5);
            Cue.mark(p, BlockPos.containing(at));
            var sound = digging ? SoundEvents.STONE_BREAK : SoundEvents.GRAVEL_STEP;
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                    SoundSource.BLOCKS, at.x, at.y, at.z, 3, .7f, p.getRandom().nextLong()));
            ExileXp.awardFirst(p, Skill.named("siegecraft"), 3.0, "ear_to_the_ground");
        }
    }

    static boolean spear(ItemStack s) {
        return s.is(Items.TRIDENT) || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("spear");
    }

    /** Walking Staff: a spear in hand lends a step of a full block; it goes when the spear is put away. */
    private static void walkingStaff(ServerPlayer p) {
        AttributeInstance step = p.getAttribute(Attributes.STEP_HEIGHT);
        if (step == null) return;
        boolean holding = spear(p.getMainHandItem()) || spear(p.getOffhandItem());
        if (holding && !step.hasModifier(STAFF)) {
            step.addTransientModifier(new AttributeModifier(STAFF, 0.5, AttributeModifier.Operation.ADD_VALUE));
            ExileXp.awardFirst(p, Skill.named("throwing"), 2.0, "walking_staff");
        } else if (!holding && step.hasModifier(STAFF)) {
            step.removeModifier(STAFF);
        }
    }

    /** Weather Sign: an animal held in the eye two seconds running shows the weather within the hour, once an hour. */
    private static void weatherSign(ServerPlayer p, Watch w) {
        Animal seen = looked(p);
        if (seen == null) {
            w.watched = -1;
            return;
        }
        ServerLevel level = p.serverLevel();
        boolean steady = w.watched == seen.getId();
        w.watched = seen.getId();
        if (!steady || level.getGameTime() - w.signAt < WITHIN_THE_HOUR) return;
        w.signAt = level.getGameTime();
        Item sign = WeatherAndSensePerks.forecast(level, seen.blockPosition(), WITHIN_THE_HOUR);
        Cue.show(p, seen.blockPosition().above(), new ItemStack(sign));
        if (sign == Items.SUNFLOWER) return;
        level.sendParticles(p, ParticleTypes.SPLASH, false, seen.getX(), seen.getY() + seen.getBbHeight(), seen.getZ(), 6, 0.3, 0.1, 0.3, 0);
        ExileXp.awardFirst(p, Skill.named("naturalist"), 3.0, "weather_sign");
    }

    /** The animal the player's look rests on, within reach and in sight, or null. */
    static Animal looked(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Animal best = null;
        double bestDot = WATCH_AIM;
        for (Animal a : p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(WATCH_REACH), Animal::isAlive)) {
            Vec3 to = a.getEyePosition().subtract(eye);
            double dot = to.normalize().dot(look);
            if (dot > bestDot && p.hasLineOfSight(a)) {
                bestDot = dot;
                best = a;
            }
        }
        return best;
    }
}
