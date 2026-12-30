package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreTurrets;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.order.Orders;
import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_command.post.CommandPostBlock;
import com.cybersicilian.exile_command.post.Posts;
import com.cybersicilian.exile_command.post.Planning;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.squad.SquadEdits;
import com.cybersicilian.exile_command.squad.SquadOp;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The view's messages. Server to client: open and close the view, the units in sight (every 10 ticks), the town line,
 * the planned spots and the defence readout (every 40), the town's squads, and an under-attack alert. Client to server:
 * leave the view, an order, a role change, a squad change, a planned wall, the alarm peg and the rally point.
 */
public final class CommandNetwork {
    private static final StreamCodec<ByteBuf, Stance> STANCE = ByteBufCodecs.idMapper(i -> Stance.values()[i], Stance::ordinal);

    private CommandNetwork() {
    }

    /** Server to client: open the tactical view at this post, seeing this far. */
    public static final StreamCodec<ByteBuf, Territory> TERRITORY = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Territory::cx, ByteBufCodecs.VAR_INT, Territory::cz, ByteBufCodecs.VAR_INT, Territory::radius, Territory::new);

    public record OpenView(BlockPos post, int range, Territory land, boolean planning) implements CustomPacketPayload {
        public OpenView(BlockPos post, int range, Territory land) { this(post, range, land, false); }

        public static final Type<OpenView> TYPE = new Type<>(ExileCommand.id("open_view"));
        public static final StreamCodec<ByteBuf, OpenView> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OpenView::post, ByteBufCodecs.VAR_INT, OpenView::range, TERRITORY, OpenView::land,
                ByteBufCodecs.BOOL, OpenView::planning, OpenView::new);

        @Override
        public Type<OpenView> type() {
            return TYPE;
        }
    }

    /** Server to client: the session ended (damage, walked off, post broken). */
    public record CloseView() implements CustomPacketPayload {
        public static final CloseView INSTANCE = new CloseView();
        public static final Type<CloseView> TYPE = new Type<>(ExileCommand.id("close_view"));
        public static final StreamCodec<ByteBuf, CloseView> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<CloseView> type() {
            return TYPE;
        }
    }

    /** Client to server: the player closed the view. */
    public record LeaveView() implements CustomPacketPayload {
        public static final LeaveView INSTANCE = new LeaveView();
        public static final Type<LeaveView> TYPE = new Type<>(ExileCommand.id("leave_view"));
        public static final StreamCodec<ByteBuf, LeaveView> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<LeaveView> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: an order for these units (entity ids), at a block or on an entity. {@code queue} adds a
     * move after the units' current waypoints; {@code stance} is the new stance for a STANCE command; {@code facing}
     * is the way the view's camera looks (a shield wall lines up square to it). {@code slots} is a drawn formation's
     * ground spots (#2366), one per unit, for a move-like order; empty, the move spreads into its square as before.
     * {@code faces} is, per slot, a point the unit turns toward on arrival (#2619: a ring faces outward), or empty.
     */
    public record Command(List<Integer> units, OrderKind kind, BlockPos target, int targetEntity, boolean queue,
                          Stance stance, Direction facing, List<BlockPos> slots, List<BlockPos> faces) implements CustomPacketPayload {
        public static final Type<Command> TYPE = new Type<>(ExileCommand.id("command"));
        private static final StreamCodec<ByteBuf, List<Integer>> UNITS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256));
        private static final StreamCodec<ByteBuf, List<BlockPos>> SLOTS = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(256));
        public static final StreamCodec<ByteBuf, Command> CODEC = StreamCodec.of((buf, c) -> {
            UNITS.encode(buf, c.units());
            OrderKind.STREAM_CODEC.encode(buf, c.kind());
            BlockPos.STREAM_CODEC.encode(buf, c.target());
            ByteBufCodecs.VAR_INT.encode(buf, c.targetEntity());
            ByteBufCodecs.BOOL.encode(buf, c.queue());
            STANCE.encode(buf, c.stance());
            Direction.STREAM_CODEC.encode(buf, c.facing());
            SLOTS.encode(buf, c.slots());
            SLOTS.encode(buf, c.faces());
        }, buf -> new Command(UNITS.decode(buf), OrderKind.STREAM_CODEC.decode(buf), BlockPos.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf), STANCE.decode(buf), Direction.STREAM_CODEC.decode(buf),
                SLOTS.decode(buf), SLOTS.decode(buf)));

        public Command {
            slots = List.copyOf(slots);
            faces = faces.size() == slots.size() ? List.copyOf(faces) : List.of();
        }

        /** An order with no drawn slots: a move spreads into its square. */
        public Command(List<Integer> units, OrderKind kind, BlockPos target, int targetEntity, boolean queue, Stance stance, Direction facing) {
            this(units, kind, target, targetEntity, queue, stance, facing, List.of(), List.of());
        }

        @Override
        public Type<Command> type() {
            return TYPE;
        }
    }

    /** Client to server: give these units this role. */
    public record SetRole(List<Integer> units, RoleKind role) implements CustomPacketPayload {
        public static final Type<SetRole> TYPE = new Type<>(ExileCommand.id("set_role"));
        public static final StreamCodec<ByteBuf, SetRole> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256)), SetRole::units, RoleKind.STREAM_CODEC, SetRole::role, SetRole::new);

        @Override
        public Type<SetRole> type() {
            return TYPE;
        }
    }

    /** Server to client: every unit the commander can see, as {@link UnitState}s. */
    public record Units(List<UnitState> units) implements CustomPacketPayload {
        public static final Type<Units> TYPE = new Type<>(ExileCommand.id("units"));
        public static final StreamCodec<FriendlyByteBuf, Units> CODEC =
                UnitState.CODEC.apply(ByteBufCodecs.list(512)).map(Units::new, Units::units);

        @Override
        public Type<Units> type() {
            return TYPE;
        }
    }

    /**
     * Server to client: blocks waiting to be put back around the post, planned blocks waiting to be raised, what the
     * stores lack for either, and the plannable blocks the stores hold (the plan table's palette).
     */
    public record Town(int repairs, int planned, Map<ResourceLocation, Integer> lacking, Map<ResourceLocation, Integer> palette)
            implements CustomPacketPayload {
        public static final Type<Town> TYPE = new Type<>(ExileCommand.id("town"));
        private static final StreamCodec<ByteBuf, Map<ResourceLocation, Integer>> COUNTS =
                ByteBufCodecs.map(java.util.LinkedHashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.VAR_INT, 64);
        public static final StreamCodec<ByteBuf, Town> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Town::repairs, ByteBufCodecs.VAR_INT, Town::planned,
                COUNTS, Town::lacking, COUNTS, Town::palette, Town::new);

        @Override
        public Type<Town> type() {
            return TYPE;
        }
    }

    /** Server to client: the planned spots round the post (packed positions), for the view's outlines. */
    public record PlanSpots(List<Long> spots) implements CustomPacketPayload {
        public static final Type<PlanSpots> TYPE = new Type<>(ExileCommand.id("plan_spots"));
        public static final StreamCodec<ByteBuf, PlanSpots> CODEC =
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(Planning.MAX_SPOTS)).map(PlanSpots::new, PlanSpots::spots);

        @Override
        public Type<PlanSpots> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: plan a wall of {@code item}'s block, {@code height} high, along the ground from {@code from} to
     * {@code to}, each piece turned {@code turns} quarter turns on from across the line (the turn peg); or, with
     * {@code erase}, strike off the plans along it.
     */
    public record PlanWall(BlockPos from, BlockPos to, int height, int turns, ResourceLocation item, boolean erase)
            implements CustomPacketPayload {
        public static final Type<PlanWall> TYPE = new Type<>(ExileCommand.id("plan_wall"));
        public static final StreamCodec<ByteBuf, PlanWall> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, PlanWall::from, BlockPos.STREAM_CODEC, PlanWall::to, ByteBufCodecs.VAR_INT, PlanWall::height,
                ByteBufCodecs.VAR_INT, PlanWall::turns, ResourceLocation.STREAM_CODEC, PlanWall::item, ByteBufCodecs.BOOL, PlanWall::erase,
                PlanWall::new);

        @Override
        public Type<PlanWall> type() {
            return TYPE;
        }
    }

    /** Server to client: this unit is being hurt. */
    public record Alert(int unit) implements CustomPacketPayload {
        public static final Type<Alert> TYPE = new Type<>(ExileCommand.id("alert"));
        public static final StreamCodec<ByteBuf, Alert> CODEC = ByteBufCodecs.VAR_INT.map(Alert::new, Alert::unit);

        @Override
        public Type<Alert> type() {
            return TYPE;
        }
    }

    /** Server to client: the town's squads (#1049), on opening the view, after any change, and with the town line. */
    public record SquadList(List<SquadView> squads) implements CustomPacketPayload {
        public static final Type<SquadList> TYPE = new Type<>(ExileCommand.id("squads"));
        public static final StreamCodec<FriendlyByteBuf, SquadList> CODEC =
                SquadView.CODEC.apply(ByteBufCodecs.list(16)).map(SquadList::new, SquadList::squads);

        @Override
        public Type<SquadList> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: a change to the town's squads. {@code number} is the squad; {@code other} the one merged into;
     * {@code name} a new name; {@code units} the selection (entity ids) a squad is made from; {@code at} a supply crate.
     */
    public record SquadEdit(SquadOp op, int number, int other, String name, List<Integer> units, BlockPos at)
            implements CustomPacketPayload {
        public static final Type<SquadEdit> TYPE = new Type<>(ExileCommand.id("squad_edit"));
        public static final StreamCodec<ByteBuf, SquadEdit> CODEC = StreamCodec.composite(
                SquadOp.STREAM_CODEC, SquadEdit::op, ByteBufCodecs.VAR_INT, SquadEdit::number, ByteBufCodecs.VAR_INT, SquadEdit::other,
                ByteBufCodecs.stringUtf8(64), SquadEdit::name, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256)), SquadEdit::units,
                BlockPos.STREAM_CODEC, SquadEdit::at, SquadEdit::new);

        public static SquadEdit of(SquadOp op, int number) {
            return new SquadEdit(op, number, 0, "", List.of(), BlockPos.ZERO);
        }

        @Override
        public Type<SquadEdit> type() {
            return TYPE;
        }
    }

    /** Client to server: the alarm peg moved (#1922). */
    public record SetAlarm(Alarm.State state) implements CustomPacketPayload {
        public static final Type<SetAlarm> TYPE = new Type<>(ExileCommand.id("set_alarm"));
        public static final StreamCodec<ByteBuf, SetAlarm> CODEC =
                ByteBufCodecs.idMapper(i -> Alarm.State.values()[i], Alarm.State::ordinal).map(SetAlarm::new, SetAlarm::state);

        @Override
        public Type<SetAlarm> type() {
            return TYPE;
        }
    }

    /** Client to server: plant the rally point at the block the view looked at ({@code at}), or take it up. */
    public record SetRally(BlockPos at, boolean clear) implements CustomPacketPayload {
        public static final Type<SetRally> TYPE = new Type<>(ExileCommand.id("set_rally"));
        public static final StreamCodec<ByteBuf, SetRally> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, SetRally::at, ByteBufCodecs.BOOL, SetRally::clear, SetRally::new);

        @Override
        public Type<SetRally> type() {
            return TYPE;
        }
    }

    /** A turret's card set from the view (#1924): whom it shoots first, whether it stands down, whether haulers feed it. */
    public record SetTurret(BlockPos at, Turrets.Priority priority, boolean stoodDown, boolean fed) implements CustomPacketPayload {
        public static final Type<SetTurret> TYPE = new Type<>(ExileCommand.id("set_turret"));
        public static final StreamCodec<ByteBuf, SetTurret> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, SetTurret::at,
                ByteBufCodecs.idMapper(i -> Turrets.Priority.values()[i], Turrets.Priority::ordinal), SetTurret::priority,
                ByteBufCodecs.BOOL, SetTurret::stoodDown, ByteBufCodecs.BOOL, SetTurret::fed, SetTurret::new);

        @Override
        public Type<SetTurret> type() {
            return TYPE;
        }
    }

    /** Client to server: a post with a spotter's glass calls fire control's cannons on the block the view looked at (#2983). */
    public record CallFire(BlockPos at) implements CustomPacketPayload {
        public static final Type<CallFire> TYPE = new Type<>(ExileCommand.id("call_fire"));
        public static final StreamCodec<ByteBuf, CallFire> CODEC = BlockPos.STREAM_CODEC.map(CallFire::new, CallFire::at);

        @Override
        public Type<CallFire> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: a town's guard posts (#1923). {@link #ADD} sets a post on the block the view looked at,
     * {@link #REMOVE} takes post {@code index} up, {@link #BEAT} adds {@code at} to its beat, {@link #STILL} clears the beat.
     */
    public record EditPost(int op, int index, BlockPos at) implements CustomPacketPayload {
        public static final int ADD = 0, REMOVE = 1, BEAT = 2, STILL = 3;
        public static final Type<EditPost> TYPE = new Type<>(ExileCommand.id("edit_post"));
        public static final StreamCodec<ByteBuf, EditPost> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, EditPost::op, ByteBufCodecs.VAR_INT, EditPost::index, BlockPos.STREAM_CODEC, EditPost::at,
                EditPost::new);

        @Override
        public Type<EditPost> type() {
            return TYPE;
        }
    }

    private static final String PROTOCOL = "12";

    public static void register(RegisterPayloadHandlersEvent event) {
        CampNetwork.register(event.registrar(PROTOCOL));
        DistrictNetwork.register(event.registrar(PROTOCOL));   // the district tray (#2442)
        TradeNetwork.register(event.registrar(PROTOCOL));      // trade orders from the post (#1926)
        SkillNetwork.register(event.registrar(PROTOCOL));
        JobNetwork.register(event.registrar(PROTOCOL));        // the town page's Jobs tab (docs/townsfolk-jobs.md)
        StampNetwork.register(event.registrar(PROTOCOL));      // buildings stamped from the post (#1925)
        BuildNetwork.register(event.registrar(PROTOCOL));      // buildings by outline, and the Works tab (docs/commissions.md)
        event.registrar(PROTOCOL)
                .playToClient(OpenView.TYPE, OpenView.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.open(msg)))
                .playToClient(CloseView.TYPE, CloseView.CODEC, (msg, ctx) -> ctx.enqueueWork(ClientBridge::close))
                .playToClient(Units.TYPE, Units.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.units(msg)))
                .playToClient(Town.TYPE, Town.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.town(msg)))
                .playToClient(Alert.TYPE, Alert.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.alert(msg)))
                .playToClient(SquadList.TYPE, SquadList.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.squads(msg)))
                .playToClient(PlanSpots.TYPE, PlanSpots.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.spots(msg)))
                .playToClient(DefenceView.TYPE, DefenceView.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.defence(msg)))
                .playToClient(TownView.TYPE, TownView.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientBridge.townView(msg)))
                .playToServer(SetAlarm.TYPE, SetAlarm.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) alarm(p, msg);
                }))
                .playToServer(SetRally.TYPE, SetRally.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) rally(p, msg);
                }))
                .playToServer(SetTurret.TYPE, SetTurret.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) turret(p, msg);
                }))
                .playToServer(EditPost.TYPE, EditPost.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) post(p, msg);
                }))
                .playToServer(CallFire.TYPE, CallFire.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) callFire(p, msg);
                }))
                .playToServer(PlanWall.TYPE, PlanWall.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) plan(p, msg);
                }))
                .playToServer(SquadEdit.TYPE, SquadEdit.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && !SquadEdits.apply(p, msg)) Cue.no(p, Why.CHOOSE);
                }))
                .playToServer(LeaveView.TYPE, LeaveView.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) Sessions.left(p);
                }))
                .playToServer(Command.TYPE, Command.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) command(p, msg);
                }))
                .playToServer(SetRole.TYPE, SetRole.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && Orders.setRole(p.serverLevel(), p, msg.units(), msg.role()) == 0) {
                        Cue.no(p, Why.CHOOSE);
                    }
                }));
    }

    /** The peg: battle rings the bell nearest the post, if one hangs within a guard's run of it; else it sets the alarm. */
    private static void alarm(ServerPlayer player, SetAlarm msg) {
        Sessions.Session s = Sessions.get(player);
        if (s == null) return;
        ServerLevel level = player.serverLevel();
        java.util.Optional<BlockPos> bell = msg.state() == Alarm.State.BATTLE
                ? Alarms.nearestBell(level, s.post(), Alarms.BELL_REACH) : java.util.Optional.empty();
        if (bell.isPresent()) Alarms.ring(level, bell.get());
        else Alarms.set(level, Alarms.town(level, s.post()), msg.state());
    }

    /** The rally point, planted where the post sees (under a roof the view saw, on the room's floor), or taken up. */
    private static void rally(ServerPlayer player, SetRally msg) {
        Sessions.Session s = Sessions.get(player);
        if (s == null) return;
        ServerLevel level = player.serverLevel();
        java.util.UUID town = Alarms.town(level, s.post());
        if (msg.clear()) {
            Alarms.rally(level, town, null);
        } else if (level.isLoaded(msg.at()) && PostRules.lookout(level, player, s.post(), s.range()).reachesBlock(level, msg.at())) {
            Alarms.rally(level, town, Alarms.rallySpot(level, msg.at()));
        } else {
            Cue.no(player, msg.at(), Why.PLACE);
        }
    }

    /** A turret's card: only one the post sees on the town's land, and only Exile Core's; the readout follows at once. */
    private static void turret(ServerPlayer player, SetTurret msg) {
        Sessions.Session s = Sessions.get(player);
        if (s == null) return;
        ServerLevel level = player.serverLevel();
        boolean seen = level.isLoaded(msg.at()) && PostRules.lookout(level, player, s.post(), s.range()).reachesBlock(level, msg.at());
        if (!seen || !CoreTurrets.configure(level, msg.at(), msg.priority(), msg.stoodDown(), msg.fed())) {
            Cue.no(player, msg.at(), Why.PLACE);
            return;
        }
        Sync.defence(level, Alarms.town(level, s.post()));
    }

    /**
     * A spotter's call (#2983): only from a post with the glass fitted, only on a spot the post sees; every fire control
     * in range shells it. Refused with a knock-out where no cannon took the call.
     */
    private static void callFire(ServerPlayer player, CallFire msg) {
        Sessions.Session s = Sessions.get(player);
        if (s == null) return;
        ServerLevel level = player.serverLevel();
        boolean seen = level.isLoaded(msg.at()) && PostRules.lookout(level, player, s.post(), s.range()).reachesBlock(level, msg.at());
        if (!CommandPostBlock.spotter(level, s.post()) || !seen
                || CoreTurrets.shell(level, net.minecraft.world.phys.Vec3.atBottomCenterOf(msg.at().above())) == 0) {
            Cue.no(player, msg.at(), Why.PLACE);
        }
    }

    /**
     * A guard post edited from the view: a post or a beat's spot only where the post sees on the town's land (a guard
     * stands on top of the block clicked); taking a post up or stilling its beat needs only the view open.
     */
    private static void post(ServerPlayer player, EditPost msg) {
        Sessions.Session s = Sessions.get(player);
        if (s == null) return;
        ServerLevel level = player.serverLevel();
        java.util.UUID town = Alarms.town(level, s.post());
        boolean placing = msg.op() == EditPost.ADD || msg.op() == EditPost.BEAT;
        if (placing && !(level.isLoaded(msg.at()) && PostRules.lookout(level, player, s.post(), s.range()).reachesBlock(level, msg.at()))) {
            Cue.no(player, msg.at(), Why.PLACE);
            return;
        }
        BlockPos stand = !placing || level.getBlockState(msg.at()).getCollisionShape(level, msg.at()).isEmpty() ? msg.at() : msg.at().above();
        boolean done = switch (msg.op()) {
            case EditPost.ADD -> Posts.add(level, town, stand);
            case EditPost.REMOVE -> Posts.remove(level, town, msg.index());
            case EditPost.BEAT -> Posts.extend(level, town, msg.index(), stand);
            case EditPost.STILL -> Posts.standStill(level, town, msg.index());
            default -> false;
        };
        if (!done) Cue.no(player, msg.at(), Why.PLACE);
    }

    /** A wall planned (or cleared) from the view: refused with a knock-out at its far end, else the outlines at once. */
    private static void plan(ServerPlayer player, PlanWall msg) {
        Sessions.Session s = Sessions.get(player);
        if (!PostRules.civic(player, s)) return;
        if (Planning.wall(player, s, msg.from(), msg.to(), msg.height(), msg.turns(), msg.item(), msg.erase()) == 0) {
            Cue.no(player, msg.to(), Why.PLACE);
            return;
        }
        PacketDistributor.sendToPlayer(player, new PlanSpots(Planning.spots(player.serverLevel(), s.post(), s.range())));
    }

    private static void command(ServerPlayer player, Command msg) {
        Sessions.Session s = Sessions.get(player);
        if (s == null || msg.units().isEmpty()) return;
        if (msg.kind() == OrderKind.WORK && !PostRules.civic(player, s)) return;
        int n = Orders.issue(player.serverLevel(), PostRules.lookout(player.serverLevel(), player, s.post(), s.range()), player,
                msg.units(), msg.kind(), msg.target(), msg.targetEntity(), msg.queue(), msg.stance(), msg.facing(), msg.slots(), msg.faces());
        if (n == 0 && msg.kind().onGround()) Cue.no(player, msg.target(), Why.PLACE); // knocked out at the spot, under the camera
        else if (n == 0) Cue.no(player, Why.PLACE);
    }
}
