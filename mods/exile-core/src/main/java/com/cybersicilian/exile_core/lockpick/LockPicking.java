package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.crafting.rules.FittingEffects;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.lockpick.LockRules;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile.rules.lockpick.PickSession;
import com.cybersicilian.exile.rules.lockpick.PickSession.Feel;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Picking a lock (#1431). Using a lockpick on a lock that keeps you out starts a {@link PickSession} on the server;
 * the client draws the cylinder ({@code lockpick/client/LockPickScreen}) and sends each {@link Lift}. When the plug
 * turns the block opens for the picker (a pass for {@link Locks#PASS_TICKS}), the pick pays Lockpicking XP, and an
 * owned lock reports {@link CrimeKind#LOCKPICK} with whoever saw it ({@code ExileServices.sight().witnesses}). Through
 * a picked door, stepping inside reports {@link CrimeKind#TRESPASS} ({@link LockEvents}).
 *
 * <p>A player's lock is never picked: only their team holds its key.
 */
public final class LockPicking {
    /** The act that pays Lockpicking XP ({@code exile/act_xp/lockpicking.json}); its level is the lock tier plus one. */
    public static final ResourceLocation PICK_ACT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "pick_lock");
    /** How far a picker may be from the lock and still work it. */
    static final double REACH = 6;
    /** Who may see a pick: Sight's own range decides who actually does. */
    static final double WITNESS_RADIUS = 24;

    /** Picking states on the client view. */
    public static final int PICKING = 0, OPENED = 1, BROKE = 2, ENDED = 3;

    /** The client's view of the lock; set by the client at init. */
    public static volatile Consumer<View> onView = v -> {};

    private static final Map<UUID, Active> ACTIVE = new ConcurrentHashMap<>();

    record Active(ServerLevel level, BlockPos pos, LockRecord lock, PickSession session, BlockHitResult hit, InteractionHand hand) {}

    /** Client to server: lift pin {@code pin} one notch, or (-1) put the pick away. */
    public record Lift(int pin) implements CustomPacketPayload {
        public static final Type<Lift> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "lockpick_lift"));
        public static final StreamCodec<FriendlyByteBuf, Lift> CODEC =
                StreamCodec.of((buf, l) -> buf.writeVarInt(l.pin + 1), buf -> new Lift(buf.readVarInt() - 1));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client: what the picker sees and feels. {@code feel} is {@link Feel#felt()}, so a false set reads as a
     * click (unless the picker has Spool Sense); {@code tension} is what's left of {@code maxTension}.
     */
    public record View(LockTier tier, int[] lifts, boolean[] looksSet, int tension, int maxTension, Feel feel, int state)
            implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "lockpick_view"));
        public static final StreamCodec<FriendlyByteBuf, View> CODEC = StreamCodec.of(View::write, View::read);

        private static void write(FriendlyByteBuf buf, View v) {
            buf.writeEnum(v.tier);
            buf.writeVarIntArray(v.lifts);
            for (boolean b : v.looksSet) buf.writeBoolean(b);
            buf.writeVarInt(v.tension);
            buf.writeVarInt(v.maxTension);
            buf.writeEnum(v.feel);
            buf.writeVarInt(v.state);
        }

        private static View read(FriendlyByteBuf buf) {
            LockTier tier = buf.readEnum(LockTier.class);
            int[] lifts = buf.readVarIntArray(16);
            boolean[] set = new boolean[lifts.length];
            for (int i = 0; i < set.length; i++) set[i] = buf.readBoolean();
            return new View(tier, lifts, set, buf.readVarInt(), buf.readVarInt(), buf.readEnum(Feel.class), buf.readVarInt());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private LockPicking() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Lift.TYPE, Lift.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) {
                        if (msg.pin() < 0) stop(p);
                        else lift(p, msg.pin());
                    }
                }))
                .playToClient(View.TYPE, View.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onView.accept(msg))));
    }

    /** Lockpicking's level unlocks ({@code exile/skills/lockpicking.json}). */
    static final int BENT_WIRE = 20, SPOOL_SENSE = 45, CAREFUL_HANDS = 70, LOCKSMITH = 99;

    /** How hard this lock is for this picker: the tier, less what their Lockpicking bonuses and perks give. */
    public static LockRules.Difficulty difficulty(ServerPlayer p, LockTier tier) {
        LockRules.Difficulty d = LockRules.difficulty(tier, ExileSkills.bonus(p, "lockpicking.steady_hand"),
                ExileSkills.bonus(p, "lockpicking.light_touch"), ExileSkills.has(p, "lockpicking.deft_wrench") ? 3 : 0);
        return ExileSkills.has(p, "lockpicking.feather_touch") ? d.withFreeSprings() : d;
    }

    /** The picker's Lockpicking level (0 before the skill table loads). */
    public static int level(ServerPlayer p) {
        return Skill.byId("lockpicking").map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    /**
     * Starts picking the lock at {@code pos} with the pick in {@code hand}. False (and nothing starts) for a player's
     * lock, an open lock, or one the picker holds the key to.
     */
    public static boolean start(ServerPlayer p, BlockPos pos, LockRecord lock, BlockHitResult hit, InteractionHand hand) {
        ServerLevel level = p.serverLevel();
        if (lock.player() || LockFrost.frozen(level, pos, lock) || !Locks.keepsOut(level, pos, lock, p) || !LockItems.isPick(p.getItemInHand(hand))) return false;
        PickSession s = PickSession.of(lock.seed(), difficulty(p, lock.tier()));
        ACTIVE.put(p.getUUID(), new Active(level, Locks.key(level, pos), lock, s, hit, hand));
        send(p, s, lock.tier(), Feel.STIFF, PICKING);
        return true;
    }

    /** The picker's session, if they are picking (for tests and tools). */
    public static Optional<PickSession> session(ServerPlayer p) {
        return Optional.ofNullable(ACTIVE.get(p.getUUID())).map(Active::session);
    }

    /** Lifts one pin of the picker's lock; returns what they felt, or empty when not picking. */
    public static Optional<Feel> lift(ServerPlayer p, int pin) {
        Active a = ACTIVE.get(p.getUUID());
        if (a == null) return Optional.empty();
        ItemStack pick = p.getItemInHand(a.hand);
        if (!LockItems.isPick(pick) || p.level() != a.level || p.distanceToSqr(a.pos.getCenter()) > REACH * REACH
                || pin < 0 || pin >= a.session.pins()) {
            stop(p);
            return Optional.empty();
        }
        boolean lucky=com.cybersicilian.exile_core.skills.FeatLuck.third(p,"pick");
        var spring = FittingEffects.metal(pick, "spring");
        Feel feel = a.session.lift(lucky ? a.session.binding() : pin,
                lucky ? () -> 1 : () -> spring.pinRoll(p.getRandom().nextDouble()));
        com.cybersicilian.exile_core.skills.FeatLuck.tried(p,"pick",feel!=Feel.SLIP && feel!=Feel.STIFF);
        Beats.beat(p, WorkBeat.TAP, "field");
        int wear = LockRules.wear(a.lock.tier(), feel, level(p) >= CAREFUL_HANDS, p.getRandom().nextDouble());
        if (feel.dropped() && a.session.drops() == 1 && ExileSkills.has(p, "lockpicking.second_wind")) wear = 0;
        if (wear > 0) {
            pick.hurtAndBreak(wear, p, a.hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            if (pick.isEmpty()) {
                if (level(p) >= BENT_WIRE) p.getInventory().placeItemBackInInventory(new ItemStack(Items.IRON_NUGGET));
                ACTIVE.remove(p.getUUID());
                send(p, a.session, a.lock.tier(), feel, BROKE);
                return Optional.of(feel);
            }
        }
        if (feel == Feel.OPEN) {
            ACTIVE.remove(p.getUUID());
            send(p, a.session, a.lock.tier(), feel, OPENED);
            opened(p, a);
        } else {
            send(p, a.session, a.lock.tier(), feel, PICKING);
        }
        return Optional.of(feel);
    }

    /** Puts the pick away: the pins drop and the lock stays shut. */
    public static void stop(ServerPlayer p) {
        Active a = ACTIVE.remove(p.getUUID());
        if (a != null) send(p, a.session, a.lock.tier(), Feel.SLIP, ENDED);
    }

    static void forget(UUID player) {
        ACTIVE.remove(player);
    }

    private static void opened(ServerPlayer p, Active a) {
        ServerLevel level = a.level;
        ActXpTable.award(p, PICK_ACT, null, a.lock.tier().ordinal() + 1);
        admit(p,level,a.pos,a.lock,a.hit,level(p) >= LOCKSMITH
                ? LockRules.nextDawn(level.getGameTime(), level.getDayTime()) : level.getGameTime() + Locks.PASS_TICKS);
    }

    /** An opened lock always uses the real pass, witness, trespass and door or container paths. */
    static void admit(ServerPlayer p, ServerLevel level, BlockPos pos, LockRecord lock, BlockHitResult hit, long until) {
        Locks.grantPass(level,p,pos,until);
        LockNet.tell(p,pos);
        report(level,pos,p,CrimeKind.LOCKPICK,lock.owner());
        var state = level.getBlockState(pos);
        var block = state.getBlock();
        boolean door = block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock;
        if (door && !ExileSkills.has(p, "lockpicking.slip_through"))
            LockEvents.watchTrespass(p,pos,lock.owner(),level.getGameTime()+Locks.PASS_TICKS);
        if (block == net.minecraft.world.level.block.Blocks.IRON_DOOR && block instanceof DoorBlock iron)
            iron.setOpen(p, level, state, pos, true);
        else if (block == net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR)
            level.setBlockAndUpdate(pos,state.setValue(TrapDoorBlock.OPEN,true));
        else level.getBlockState(hit.getBlockPos()).useWithoutItem(level,p,hit);
    }

    /** Reports a crime by {@code p} at {@code pos} against {@code owner}, with whoever sees {@code p} now. */
    static void report(ServerLevel level, BlockPos pos, ServerPlayer p, CrimeKind kind, UUID owner) {
        double radius = ExileSkills.has(p, "lockpicking.quiet_pick") ? WITNESS_RADIUS / 2 : WITNESS_RADIUS;
        List<UUID> witnesses = ExileServices.sight().witnesses(level, p, radius).stream()
                .map(LivingEntity::getUUID).toList();
        ExileServices.crimes().report(level, pos, Crime.of(kind, Characters.id(p), owner, 0), witnesses);
    }

    private static void send(ServerPlayer p, PickSession s, LockTier tier, Feel feel, int state) {
        Feel told = level(p) >= SPOOL_SENSE ? feel : feel.felt();   // Spool Sense: a false set grinds instead of clicking
        ToClient.send(p, new View(tier, s.lifts(), s.looksSet(), s.tension(), s.difficulty().tension(), told, state));
    }
}
