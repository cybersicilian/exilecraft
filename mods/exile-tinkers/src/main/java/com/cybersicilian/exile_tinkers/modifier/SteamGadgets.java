package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.compat.BoilerSteam;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * The Steampunk prefab's four gadgets (Immersive Armors' steampunk set; DESIGN-CALLS gear call 10, #3020), one born on
 * each piece, all running on steam. Each piece holds up to {@link #CAPACITY} mB of steam in its own data
 * ({@link #KEY}); standing by a working Create boiler (one with heat and water, {@link BoilerSteam}) fills every worn
 * piece, faster the hotter the boiler. A piece with no steam does nothing. The traits are data with no modules
 * ({@code tinkering/modifiers/steam_*.json}); this class is their verbs:
 * <ul>
 *   <li>helmet, radar: every {@link #RADAR_PERIOD} ticks the hostile creatures within {@link #RADAR_RANGE} blocks
 *       glow for a moment ({@link #ping});</li>
 *   <li>chestplate, clock: it chimes each hour of the day to its wearer ({@link #tickClock});</li>
 *   <li>leggings, steam jump: the jump key pressed again in mid-air kicks the wearer up on a burst of steam, once a
 *       flight ({@link #secondJump}). Movement is the client's, so the client lifts itself and sends
 *       {@link SecondJump}; the server checks the same rule and spends the steam;</li>
 *   <li>boots, steam jet: a fall that would hurt is caught by a jet, no damage, for steam by the block fallen
 *       ({@link #onFall}).</li>
 * </ul>
 */
public final class SteamGadgets {
    public static final ModifierId RADAR = new ModifierId(ExileTinkers.id("steam_radar"));
    public static final ModifierId CLOCK = new ModifierId(ExileTinkers.id("steam_clock"));
    public static final ModifierId JUMP = new ModifierId(ExileTinkers.id("steam_jump"));
    public static final ModifierId JET = new ModifierId(ExileTinkers.id("steam_jet"));
    private static final ModifierId[] ALL = {RADAR, CLOCK, JUMP, JET};

    /** Where a piece keeps its steam, in mB, in the stack's custom data. */
    static final String KEY = "exile_tinkers.steam";
    static final int CAPACITY = 1000;
    /** Blocks from a boiler tank the wearer may stand to fill up. */
    static final int BOILER_REACH = 2;
    /** mB a second a working boiler gives each worn piece: a base and more per level of its heat. */
    static final int FILL_BASE = 50, FILL_PER_HEAT = 25;
    static final int RADAR_PERIOD = 60, RADAR_RANGE = 24, RADAR_MB = 3;
    static final int CLOCK_MB = 1;
    static final int JUMP_MB = 10;
    /** The second jump's upward speed, a little over a jump from the ground (0.42). */
    static final double SECOND_JUMP = 0.5;
    /** Set on the wearer once the second jump is spent, until they stand on the ground again. */
    private static final String JUMPED = "exile_tinkers.steam_second_jump";
    /** mB a caught fall costs per block fallen, and the least a catch costs. */
    static final int JET_MB_PER_BLOCK = 2, JET_MIN_MB = 10;
    private static final String LAST_HOUR = "exile_tinkers.steam_clock_hour";

    private SteamGadgets() {
    }

    /** Client to server: the jump key was pressed in mid-air with the steam leggings on. */
    public record SecondJump() implements CustomPacketPayload {
        public static final Type<SecondJump> TYPE = new Type<>(ExileTinkers.id("steam_second_jump"));
        public static final StreamCodec<FriendlyByteBuf, SecondJump> CODEC = StreamCodec.unit(new SecondJump());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(SteamGadgets::onTick);
        NeoForge.EVENT_BUS.addListener(SteamGadgets::onFall);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(SecondJump.TYPE, SecondJump.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && p.isAlive() && !p.isSpectator()) secondJump(p);
                })));
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_tinkers.modifier.client.SteamJumpClient.init();
    }

    /** The steam a piece holds, in mB. */
    public static int steam(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getInt(KEY);
    }

    static void setSteam(ItemStack stack, int mb) {
        int clamped = Math.max(0, Math.min(CAPACITY, mb));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(KEY, clamped));
    }

    /** Takes {@code mb} from the piece if it holds that much; false, and nothing taken, if not. */
    static boolean spend(ItemStack stack, int mb) {
        int have = steam(stack);
        if (have < mb) return false;
        setSteam(stack, have - mb);
        return true;
    }

    /** The piece in {@code slot} if it carries {@code gadget}, else {@link ItemStack#EMPTY}. */
    static ItemStack gadget(LivingEntity wearer, EquipmentSlot slot, ModifierId gadget) {
        ItemStack stack = wearer.getItemBySlot(slot);
        return Worn.has(stack, gadget) ? stack : ItemStack.EMPTY;
    }

    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) return;
        if (player.onGround()) landed(player);
        if (player.tickCount % 20 == 0) fill(player, BoilerSteam.heatNear(player.level(), player.blockPosition(), BOILER_REACH));
        if (player.tickCount % RADAR_PERIOD == 0) ping(player);
        tickClock(player, player.level().getDayTime());
    }

    /** One second by a boiler of {@code heat}: each worn steam piece gains its share; false if there was no boiler. */
    static boolean fill(LivingEntity wearer, int heat) {
        if (heat <= 0) return false;
        boolean filled = false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!slot.isArmor()) continue;
            ItemStack stack = wearer.getItemBySlot(slot);
            if (!isSteamPiece(stack) || steam(stack) >= CAPACITY) continue;
            setSteam(stack, steam(stack) + FILL_BASE + FILL_PER_HEAT * heat);
            filled = true;
        }
        if (filled && wearer.level() instanceof ServerLevel level) {
            level.playSound(null, wearer.blockPosition(), SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.3F, 1.6F);
            level.sendParticles(ParticleTypes.CLOUD, wearer.getX(), wearer.getY() + 1, wearer.getZ(), 3, 0.3, 0.4, 0.3, 0.01);
        }
        return filled;
    }

    static boolean isSteamPiece(ItemStack stack) {
        for (ModifierId id : ALL) {
            if (Worn.has(stack, id)) return true;
        }
        return false;
    }

    /** The radar's sweep: hostile creatures in range glow until the next sweep; returns how many it found. */
    static int ping(LivingEntity wearer) {
        ItemStack helmet = gadget(wearer, EquipmentSlot.HEAD, RADAR);
        if (helmet.isEmpty() || steam(helmet) < RADAR_MB) return 0;
        var found = wearer.level().getEntitiesOfClass(LivingEntity.class, wearer.getBoundingBox().inflate(RADAR_RANGE),
                e -> e instanceof Enemy && e.isAlive() && e != wearer);
        if (found.isEmpty()) return 0;
        spend(helmet, RADAR_MB);
        for (LivingEntity e : found) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, RADAR_PERIOD + 10, 0, false, false));
        }
        return found.size();
    }

    /** The clock's chime: once each new hour of {@code dayTime} (1,000 ticks); true when it struck. */
    static boolean tickClock(LivingEntity wearer, long dayTime) {
        ItemStack chest = gadget(wearer, EquipmentSlot.CHEST, CLOCK);
        if (chest.isEmpty()) return false;
        long hour = dayTime / 1000;
        var data = wearer.getPersistentData();
        if (data.contains(LAST_HOUR) && data.getLong(LAST_HOUR) == hour) return false;
        boolean first = !data.contains(LAST_HOUR);
        data.putLong(LAST_HOUR, hour);
        if (first || !spend(chest, CLOCK_MB)) return false;   // putting it on sets the hand; it strikes the next hour
        if (wearer instanceof ServerPlayer player) {
            // Minecraft's day starts at 06:00; the pitch climbs through the day so the hour can be told by ear
            int clockHour = (int) ((hour + 6) % 24);
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6F,
                    0.5F + clockHour / 24F * 1.5F);
        }
        return true;
    }

    /** Whether the wearer is in free air, where a second jump can be had: not standing, swimming, climbing, riding or flying. */
    static boolean airborne(LivingEntity jumper) {
        return !jumper.onGround() && !jumper.isInWater() && !jumper.isInLava() && !jumper.onClimbable()
                && !jumper.isPassenger() && !jumper.isFallFlying()
                && !(jumper instanceof Player player && player.getAbilities().flying);
    }

    /**
     * The second jump: in free air, with steam in the leggings and none taken since the wearer last stood, a burst
     * throws them up and their fall so far is forgotten. Both sides lift (movement is the client's); the server spends
     * the steam and shows the burst. False, and nothing spent, when the rule doesn't hold.
     */
    public static boolean secondJump(LivingEntity jumper) {
        if (!airborne(jumper) || jumper.getPersistentData().getBoolean(JUMPED)) return false;
        ItemStack legs = gadget(jumper, EquipmentSlot.LEGS, JUMP);
        if (legs.isEmpty() || steam(legs) < JUMP_MB) return false;
        jumper.getPersistentData().putBoolean(JUMPED, true);
        Vec3 v = jumper.getDeltaMovement();
        jumper.setDeltaMovement(v.x, SECOND_JUMP, v.z);
        jumper.fallDistance = 0;
        if (jumper.level() instanceof ServerLevel level) {
            spend(legs, JUMP_MB);
            level.playSound(null, jumper.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.7F);
            level.sendParticles(ParticleTypes.CLOUD, jumper.getX(), jumper.getY(), jumper.getZ(), 6, 0.2, 0, 0.2, 0.03);
        }
        return true;
    }

    /** The wearer stands again: the next flight has its second jump. Either side. */
    public static void landed(LivingEntity jumper) {
        if (jumper.getPersistentData().contains(JUMPED)) jumper.getPersistentData().remove(JUMPED);
    }

    /** The jet catches a fall that would hurt: no damage, for steam by the block. */
    static void onFall(LivingFallEvent event) {
        LivingEntity faller = event.getEntity();
        if (faller.level().isClientSide() || event.getDistance() <= 3) return;
        ItemStack boots = gadget(faller, EquipmentSlot.FEET, JET);
        int cost = Math.max(JET_MIN_MB, (int) Math.ceil(event.getDistance()) * JET_MB_PER_BLOCK);
        if (boots.isEmpty() || !spend(boots, cost)) return;
        event.setDamageMultiplier(0);
        if (faller.level() instanceof ServerLevel level) {
            level.playSound(null, faller.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.4F);
            level.sendParticles(ParticleTypes.CLOUD, faller.getX(), faller.getY(), faller.getZ(), 8, 0.3, 0.1, 0.3, 0.05);
        }
    }
}
