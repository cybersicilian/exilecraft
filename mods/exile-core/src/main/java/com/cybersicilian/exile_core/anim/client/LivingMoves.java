package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.compat.ExileCompat;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Lane 4 of docs/animation.md (#2886): what the local player's body is doing as it moves and lives, said to
 * {@link Moves} as held conditions ({@code exile:living/<state>}) and one-off moments at their edges. Riding, rowing,
 * a cart's bench, a seat, pushing a barrow or pulling a hand cart (harder when loaded, Eco's way), climbing and ropes,
 * swimming and treading water, sleeping, standing in a Wake Hall pod, and carrying a block (heavier when it is).
 *
 * <p>Only changes are sent: a state is a bit, and a tick that changes no bit calls nothing. The two looks that scan or
 * read another mod's data (a drawn vehicle, Carry On's load) run every {@link #PEEK} ticks behind a loaded-mod check,
 * so their classes never load without the mod.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class LivingMoves {
    /** Condition names, one per bit, in bit order: {@code exile:living/<name>}. */
    static final String[] STATES = {
        "living/riding_mount", "living/riding_cart", "living/rowing", "living/in_boat", "living/sitting",
        "living/pushing_barrow", "living/pulling_cart", "living/hauling_heavy", "living/climbing", "living/on_rope",
        "living/swimming", "living/treading", "living/sleeping", "living/in_pod", "living/carrying", "living/carrying_heavy",
    };
    static final int MOUNT = 1, CART_SEAT = 1 << 1, ROWING = 1 << 2, BOAT = 1 << 3, SITTING = 1 << 4,
            BARROW = 1 << 5, HAND_CART = 1 << 6, HAULING_HEAVY = 1 << 7, CLIMBING = 1 << 8, ROPE = 1 << 9,
            SWIMMING = 1 << 10, TREADING = 1 << 11, SLEEPING = 1 << 12, POD = 1 << 13, CARRYING = 1 << 14,
            CARRYING_HEAVY = 1 << 15;
    /** Ticks between the peeks at another mod's state. */
    static final int PEEK = 10;

    static final TagKey<Block> ROPES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile", "living/ropes"));
    static final ResourceLocation CRYOPOD = ResourceLocation.fromNamespaceAndPath("exile_frontier", "cryopod");

    private static final boolean CARRY_ON = ModList.get().isLoaded(ExileCompat.CARRY_ON);
    private static final boolean ASTIKOR = ModList.get().isLoaded("astikorcartsredux");
    /**
     * Dive in owns the long fall into water or lava (#2899): it dives a player falling faster than its trigger
     * sensitivity ({@code config/divein-common.toml}, 0.615 blocks a tick, about a three-block drop), so splash_in plays
     * only for slower entries: wading in, a hop off a bank, a short drop.
     */
    private static final boolean DIVE_IN = ModList.get().isLoaded("divein");
    static final double DIVE_SPEED = 0.615;

    private static int held, peeked, tick;
    /** How fast the player was falling on the last tick before water, in blocks a tick. */
    private static double fallSpeed;
    private static Entity lastVehicle;

    private LivingMoves() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Player p = Minecraft.getInstance().player;
        if (p == null || p.isSpectator()) {
            if (held != 0) send(held, 0);
            held = peeked = 0;
            lastVehicle = null;
            return;
        }
        if (++tick % PEEK == 0) peeked = peek(p);
        int now = look(p) | peeked;
        edges(p, held, now);
        if (now != held) send(held, now);
        held = now;
        fallSpeed = p.isInWater() ? 0 : Math.max(0, -p.getDeltaMovement().y);
    }

    /** The states read from the player alone, every tick: cheap field reads. */
    static int look(Player p) {
        int s = 0;
        Entity v = p.getVehicle();
        if (v instanceof Boat boat) {
            s |= BOAT;
            if (boat.getPaddleState(0) || boat.getPaddleState(1)) s |= ROWING;
        } else if (v != null && VehicleKind.of(v).isPresent()) {
            s |= CART_SEAT;
        } else if (v instanceof LivingEntity) {
            s |= MOUNT;
        } else if (v != null && !(v instanceof AbstractMinecart)) {
            s |= SITTING;
        }
        if (v == null && p.onClimbable() && !p.onGround()) {
            s |= CLIMBING;
            if (p.getInBlockState().is(ROPES)) s |= ROPE;
        }
        if (p.isSwimming()) s |= SWIMMING;
        else if (v == null && p.isInWater() && !p.onGround() && !p.onClimbable()) s |= TREADING;
        if (p.isSleeping()) s |= SLEEPING;
        BlockState feet = p.getInBlockState();
        if (!feet.isAir() && CRYOPOD.equals(BuiltInRegistries.BLOCK.getKey(feet.getBlock()))) s |= POD;
        return s;
    }

    /** The states that need another mod: what the player draws, what they carry. */
    static int peek(Player p) {
        int s = 0;
        if (ASTIKOR) s |= com.cybersicilian.exile_core.compat.astikor.client.DrawnPeek.of(p);
        if (CARRY_ON) s |= com.cybersicilian.exile_core.compat.client.CarryOnPeek.of(p);
        return s;
    }

    /** One-off beats where a state starts or ends. */
    static void edges(Player p, int was, int now) {
        Entity v = p.getVehicle();
        if (v != lastVehicle) {
            if (lastVehicle != null) Moves.moment("living/dismount");
            if (v != null) Moves.moment("living/mount");
            lastVehicle = v;
        }
        if (rose(was, now, ROPE)) beat("living/rope_grab");
        if (fell(was, now, SLEEPING)) beat("living/wake");
        if (fell(was, now, POD)) beat("living/pod_step_out");
        if (rose(was, now, CARRYING)) beat("living/lift");
        if (fell(was, now, CARRYING)) beat("living/set_down");
        if (rose(was, now, SWIMMING | TREADING) && !(DIVE_IN && fallSpeed >= DIVE_SPEED)) beat("living/splash_in");
    }

    /** A beat with a first-person clip (exile_living_<beat>, tools/anim/living_clips.py): the moment, then the clip. */
    static void beat(String path) {
        Moves.moment(path);
        Moves.play(path);
    }

    private static boolean rose(int was, int now, int bit) { return (was & bit) == 0 && (now & bit) != 0; }

    private static boolean fell(int was, int now, int bit) { return (was & bit) != 0 && (now & bit) == 0; }

    /** Clears the states that ended before setting the ones that began, so a clip hands over without a gap. */
    private static void send(int was, int now) {
        int changed = was ^ now;
        for (int i = 0; i < STATES.length; i++) {
            int bit = 1 << i;
            if ((changed & bit) != 0 && (now & bit) == 0) Moves.condition(STATES[i], false);
        }
        for (int i = 0; i < STATES.length; i++) {
            int bit = 1 << i;
            if ((changed & bit) != 0 && (now & bit) != 0) Moves.condition(STATES[i], true);
        }
    }
}
