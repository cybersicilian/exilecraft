package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * What the flaws do that the levers can't say (docs/characters.md § Flaws): each is a thing to play around, met every
 * day and by every character that can take it. Those that live elsewhere: {@link #NEARSIGHTED} and
 * {@link #POWDER_DEAF} ({@code client/CharacterSenses}), {@link #SHORT_BREATH} and {@link #tight} (stamina.Stamina),
 * {@link #NOTORIOUS} ({@link Characters#regard}) and {@link #HEAVY_FOOTED} ({@link StrikeVerbs}).
 */
public final class FlawVerbs {
    /** Once alight, burn until in water or crouched for two seconds (also a Mosskin's price). */
    static final String KINDLED = "kindled";
    /** Past 48 blocks, fog. */
    public static final String NEARSIGHTED = "nearsighted";
    /** Foes past eight blocks are silent. */
    public static final String POWDER_DEAF = "powder_deaf";
    /** Stamina takes twice as long to start refilling. */
    public static final String SHORT_BREATH = "short_breath";
    /** At half health or less, stamina returns more slowly. */
    static final String THIN_BLOODED = "thin_blooded";
    /** In narrow tunnels, stop and crouch to breathe normally. */
    static final String CLAUSTROPHOBIC = "claustrophobic";
    /** Townsfolk start warier. */
    static final String NOTORIOUS = "notorious";
    /** Foes notice from half again as far. */
    static final String HEAVY_FOOTED = "heavy_footed";
    /** A fall that hurts lames. */
    static final String GLASS_BONES = "glass_bones";
    /** A bed brings you back once. */
    static final String ROOTLESS = "rootless";
    /** The same food never twice running. */
    static final String PICKY_EATER = "picky_eater";
    /** Digging without rest blisters. */
    static final String SOFT_HANDS = "soft_hands";
    /** Rain and snow bring a limp. */
    static final String OLD_WOUND = "old_wound";
    /** A heavy blow knocks the held thing loose. */
    static final String BUTTERFINGERS = "butterfingers";
    /** Darkness slows and weakens. */
    static final String AFRAID_OF_THE_DARK = "afraid_of_the_dark";
    /** Killing an animal up close sickens. */
    static final String SQUEAMISH = "squeamish";
    /** Foes that aren't there are heard. */
    static final String JUMPY = "jumpy";
    /** Riding sickens. */
    static final String QUEASY = "queasy";
    /** At a long drop, a creep. */
    static final String VERTIGO = "vertigo";

    static final float FUMBLE_AT = 6f;
    static final int FUMBLE_EVERY = 20 * 10, FLINCH_EVERY = 20 * 20;
    static final int LAME_TICKS = 20 * 15, SICK_TICKS = 20 * 10, DARK_AT = 3, DROP = 10, STARTLE_SECONDS = 240,
            BLISTER_TICKS = 20 * 60, REST_TICKS = 20 * 20, KILL_RANGE = 6;
    /** How far a ridden body has to have moved in a second to turn the stomach: a chair or a pew never does. */
    static final double RIDE_MOVED = 2;
    private static final ResourceLocation BLISTERS = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "blisters");
    private static final String ATE_TAG = "exile_core:last_ate";
    private static final List<Holder<SoundEvent>> STARTLES = List.of(sound(SoundEvents.CREEPER_PRIMED), sound(SoundEvents.ZOMBIE_AMBIENT),
            sound(SoundEvents.SKELETON_AMBIENT), sound(SoundEvents.SPIDER_AMBIENT), sound(SoundEvents.SPIDER_STEP), sound(SoundEvents.WITCH_AMBIENT));

    /** When each digger began this spell of digging and last broke a block, in game time. */
    private record Digging(long since, long last) {}

    private static final Map<UUID, Digging> DIGGING = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> BURNING_LOW = new ConcurrentHashMap<>();
    private static final Map<UUID, Vec3> RODE = new ConcurrentHashMap<>();
    private static final Set<UUID> ILL = ConcurrentHashMap.newKeySet(), TIGHT = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Vec3> LAST_COVER = new ConcurrentHashMap<>();
    private static final Set<UUID> RESTLESS = ConcurrentHashMap.newKeySet();
    private final Set<UUID> died = new HashSet<>();

    private static Holder<SoundEvent> sound(SoundEvent e) { return BuiltInRegistries.SOUND_EVENT.wrapAsHolder(e); }

    private static boolean has(Player p, String verb) { return Characters.has(p, verb); }

    /** Conditions overlap without multiplying the penalty. Stopping lets a rootless traveller recover indoors. */
    public static float recovery(Player p) {
        boolean cramped = TIGHT.contains(p.getUUID()) && !CharacterVerbs.still(p);
        boolean weak = p.getHealth() <= p.getMaxHealth() / 2 && has(p, THIN_BLOODED);
        boolean restless = RESTLESS.contains(p.getUUID());
        boolean altitude = has(p, "thin_air") && p.getBlockY() > 128;
        boolean storm = has(p, "storm_nerves") && Sky.wetFromSky(p.level(), p.blockPosition());
        return cramped || weak || restless || altitude || storm || FlawEvents.strained(p) ? 0.5f : 1f;
    }

    // ---- once a second -----------------------------------------------------------------------------------------------

    static void tick(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return;
        if (has(p, KINDLED)) burnOn(p);
        if (has(p, "sun_shy") && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && CharacterVerbs.underOpenDay(p))
            CharacterVerbs.sap(p, false);
        if (has(p, "tender_soles") && p.getItemBySlot(EquipmentSlot.FEET).isEmpty() && p.onGround()
                && p.getBlockStateOn().is(BlockTags.MINEABLE_WITH_PICKAXE)) slow(p, 30, 0, true);
        if (has(p, OLD_WOUND) && Sky.wetFromSky(p.level(), p.blockPosition())) slow(p, 60, 0, true);
        if (has(p, AFRAID_OF_THE_DARK) && !com.cybersicilian.exile_core.skills.FeatCalls.steady(p) && p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition())) <= DARK_AT) {
            CharacterVerbs.sap(p, true);
        }
        if (has(p, VERTIGO) && p.onGround() && atDrop(p)) slow(p, 30, 2, true);
        if (has(p, JUMPY) && !has(p,"stone_face") && p.getRandom().nextInt(STARTLE_SECONDS) == 0) startle(p);
        if (has(p, CLAUSTROPHOBIC) && narrow(p)) TIGHT.add(p.getUUID());
        else TIGHT.remove(p.getUUID());
        if (has(p, ROOTLESS) && !p.level().canSeeSky(p.blockPosition().above())) {
            Vec3 was = LAST_COVER.put(p.getUUID(), p.position());
            if (was != null && was.distanceToSqr(p.position()) >= 0.01) RESTLESS.add(p.getUUID());
            else RESTLESS.remove(p.getUUID());
        } else {
            LAST_COVER.remove(p.getUUID());
            RESTLESS.remove(p.getUUID());
        }
        ride(p);
        blisters(p);
    }

    /** {@code held}: topped up while its condition lasts (ambient, so no countdown), not a spell that runs out. */
    private static void slow(ServerPlayer p, int ticks, int grade, boolean held) {
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, grade, held, false, true));
    }

    /** Fire on this body doesn't go out by itself; two seconds at a crouch beat it out. */
    private static void burnOn(ServerPlayer p) {
        if (!p.isOnFire() || p.isInWaterRainOrBubble()) {
            BURNING_LOW.remove(p.getUUID());
            return;
        }
        int low = p.isCrouching() ? BURNING_LOW.merge(p.getUUID(), 1, Integer::sum) : 0;
        if (low == 0) BURNING_LOW.remove(p.getUUID());
        if (low >= 2) p.clearFire();
        else p.setRemainingFireTicks(Math.max(p.getRemainingFireTicks(), 60));
    }

    /** Whether one step any way goes over a drop of ten blocks or more. */
    static boolean atDrop(ServerPlayer p) {
        BlockPos feet = p.blockPosition();
        for (BlockPos by : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 0, 1))) {
            if (by.equals(feet) || !p.level().hasChunkAt(by)) continue;
            int down = 0;
            while (down <= DROP && open(p.level(), by.below(down)) && p.level().getFluidState(by.below(down)).isEmpty()) down++;
            if (down > DROP) return true;
        }
        return false;
    }

    private static boolean open(Level level, BlockPos at) { return level.getBlockState(at).getCollisionShape(level, at).isEmpty(); }

    /** Under a roof within three blocks, with less than three blocks of room one way or the other. */
    private static boolean narrow(ServerPlayer p) {
        Level level = p.level();
        BlockPos head = BlockPos.containing(p.getEyePosition());
        boolean roofed = false;
        for (int up = 1; up <= 3 && !roofed; up++) roofed = !open(level, head.above(up));
        return roofed && (room(level, head, Direction.EAST) < 3 || room(level, head, Direction.SOUTH) < 3);
    }

    private static int room(Level level, BlockPos at, Direction way) {
        int room = 1;
        for (Direction d : List.of(way, way.getOpposite())) {
            for (int i = 1; i <= 2 && open(level, at.relative(d, i)); i++) room++;
        }
        return room;
    }

    /** A foe heard close behind that isn't there; only this player hears it. */
    private static void startle(ServerPlayer p) {
        Vec3 at = p.position().subtract(p.getLookAngle().multiply(1, 0, 1).normalize().scale(5 + p.getRandom().nextInt(4)));
        p.connection.send(new ClientboundSoundPacket(STARTLES.get(p.getRandom().nextInt(STARTLES.size())), SoundSource.HOSTILE,
                at.x, at.y, at.z, 1f, 1f, p.getRandom().nextLong()));
    }

    /** Riding anything that travels weakens, and stepping off leaves the body slow a while. */
    private static void ride(ServerPlayer p) {
        Vec3 was = p.isPassenger() && has(p, QUEASY) ? RODE.put(p.getUUID(), p.position()) : RODE.remove(p.getUUID());
        if (p.isPassenger()) {
            if (was == null || was.distanceTo(p.position()) < RIDE_MOVED || !has(p, QUEASY)) return;
            ILL.add(p.getUUID());
            CharacterVerbs.sap(p, false);
        } else if (ILL.remove(p.getUUID())) {
            slow(p, SICK_TICKS, 0, false);
        }
    }

    private static void blisters(ServerPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (speed == null) return;
        Digging d = has(p, SOFT_HANDS) && !has(p,"blister_proof") ? DIGGING.get(p.getUUID()) : null;
        boolean sore = d != null && p.level().getGameTime() - d.last() < REST_TICKS && d.last() - d.since() > BLISTER_TICKS;
        if (!sore) {
            speed.removeModifier(BLISTERS);
        } else if (!speed.hasModifier(BLISTERS)) {
            speed.addTransientModifier(new AttributeModifier(BLISTERS, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            p.playNotifySound(SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.PLAYERS, 0.5f, 1.2f);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        Player p = e.getEntity();
        if (p.isCreative() || p.isSpectator()) return;
        if (has(p, "one_track") && !p.getOffhandItem().isEmpty()) e.setNewSpeed(e.getNewSpeed() * 2 / 3);
        if (has(p, "waterlogged_grip") && p.isUnderWater()) e.setNewSpeed(e.getNewSpeed() / 2);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDig(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer p) || !has(p, SOFT_HANDS)) return;
        if (e.getState().getDestroySpeed(e.getLevel(), e.getPos()) < 0.4f) return;   // grass and leaves are no labour
        long now = p.level().getGameTime();
        DIGGING.merge(p.getUUID(), new Digging(now, now), (was, is) -> now - was.last() >= REST_TICKS ? is : new Digging(was.since(), now));
    }

    // ---- food, blows, deaths -----------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onBite(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getItem().has(DataComponents.FOOD) && !acceptBite(p, e.getItem())) {
            e.setCanceled(true);
        }
    }

    static boolean acceptBite(ServerPlayer p, ItemStack food) {
        if (!has(p, PICKY_EATER) || !BoonVerbs.kept(p).getString(ATE_TAG).equals(id(food))) return true;
        Cue.no(p, Why.TURNED);
        return false;
    }

    // Charge meal costs after FoodEvents credits the bite, even on an empty reserve.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEaten(LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getItem().has(DataComponents.FOOD)) rememberBite(p, e.getItem());
    }

    static void rememberBite(ServerPlayer p, ItemStack food) {
        FlawEvents.meal(p, food);
        if (has(p, PICKY_EATER)) BoonVerbs.kept(p).putString(ATE_TAG, id(food));
    }

    private static String id(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    @SubscribeEvent
    public void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || e.getNewDamage() <= 0) return;
        if (has(p, "blast_shy") && e.getSource().is(DamageTypeTags.IS_EXPLOSION))
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0, false, false, true));
        if (has(p, "pin_cushion") && e.getSource().is(DamageTypeTags.IS_PROJECTILE)) slow(p, 80, 0, false);
        if (e.getSource().is(DamageTypeTags.IS_FALL) && has(p, GLASS_BONES)) slow(p, LAME_TICKS, 1, false);
        if (has(p, JUMPY) && !p.isCrouching() && e.getSource().getEntity() instanceof LivingEntity attacker
                && attacker != p && StrikeVerbs.ready(p, JUMPY)) {
            StrikeVerbs.spend(p, JUMPY, FLINCH_EVERY);
            Stamina.spend(p, Stamina.ROLL_COST);
        }
        if (e.getNewDamage() >= FUMBLE_AT && has(p, BUTTERFINGERS) && !com.cybersicilian.exile_core.skills.FeatTools.secure(p) && StrikeVerbs.ready(p, BUTTERFINGERS)) {
            if (p.getMainHandItem().isEmpty()) {
                Stamina.spend(p, Stamina.ROLL_COST);
                StrikeVerbs.spend(p, BUTTERFINGERS, FUMBLE_EVERY);
                return;
            }
            ItemEntity dropped = p.drop(p.getMainHandItem(), true, true);
            if (dropped == null) return;
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            dropped.setPickUpDelay(20);
            StrikeVerbs.spend(p, BUTTERFINGERS, FUMBLE_EVERY);
        }
    }

    @SubscribeEvent
    public void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !has(p, SQUEAMISH)) return;
        if (!(e.getEntity() instanceof Animal) || e.getEntity() instanceof Enemy || e.getEntity().distanceTo(p) > KILL_RANGE) return;
        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, SICK_TICKS, 0, false, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, SICK_TICKS, 0, false, false, true));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDead(LivingDeathEvent e) {
        if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer p && has(p, ROOTLESS)) died.add(Characters.id(p));
    }

    /** Last, once the respawn has been read: the bed that brought a rootless body back won't again until slept in. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && died.remove(Characters.id(p)) && !e.isEndConquered()) {
            p.setRespawnPosition(Level.OVERWORLD, null, 0, false, false);
        }
    }

    static void forget(ServerPlayer p) {
        UUID id = p.getUUID();
        var speed = p.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (speed != null) speed.removeModifier(BLISTERS);
        LAST_COVER.remove(id);
        RESTLESS.remove(id);
        DIGGING.remove(id);
        BURNING_LOW.remove(id);
        RODE.remove(id);
        ILL.remove(id);
        TIGHT.remove(id);
    }
}
