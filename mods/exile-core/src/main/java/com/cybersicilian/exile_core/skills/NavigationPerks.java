package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Navigation's perks (#2421): what the compass card (Exile Wilderness's {@code CompassBar}) marks beyond the skill's
 * own fidelity. The server sends each player their {@link Marks} when they change; Star Bearing and Back Bearing need
 * nothing from it (the client knows the sky and where it last died) and are known there through {@link FightSync}.
 * <ul>
 *   <li><b>Star Bearing</b>: at night under open sky, the card shows its cardinals without a compass.</li>
 *   <li><b>Waymark</b>: sneak-use a compass on a block to pin your own pip there; one at a time, again on it to lift.</li>
 *   <li><b>Back Bearing</b>: where you last died shows on the card.</li>
 *   <li><b>Homeward</b>: your bed shows on the card anywhere in its world.</li>
 *   <li><b>Lead the Way</b>: party members within 32 blocks read the card at your Navigation level.</li>
 * </ul>
 * Anyone may also carry a <b>lead</b>: a place somebody pointed them to ({@link #lead}), shown on the card for a while
 * whatever their perks (Fencing's Know a Guy is the first to use it).
 */
public final class NavigationPerks {
    public static final String STAR_BEARING = "navigation.star_bearing", WAYMARK = "navigation.waymark",
            BACK_BEARING = "navigation.back_bearing", HOMEWARD = "navigation.homeward", LEAD_THE_WAY = "navigation.lead_the_way";
    static final double LEAD_RANGE = 32;
    static final int EVERY = 20;
    private static final String MARK = "exile_waymark", MARK_IN = "exile_waymark_in", LEAD = "exile_lead",
            LEAD_IN = "exile_lead_in", LEAD_UNTIL = "exile_lead_until";

    /**
     * Server to client: this world's waymark, bed and lead, if shown, and a Navigation level lent by a party leader
     * (0: none).
     */
    public record Marks(Optional<BlockPos> waymark, Optional<BlockPos> bed, Optional<BlockPos> lead, int lent)
            implements CustomPacketPayload {
        public static final Type<Marks> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "nav_marks"));
        public static final StreamCodec<FriendlyByteBuf, Marks> CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Marks::waymark, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Marks::bed,
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Marks::lead, ByteBufCodecs.VAR_INT, Marks::lent, Marks::new).cast();
        static final Marks NONE = new Marks(Optional.empty(), Optional.empty(), Optional.empty(), 0);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static final Map<UUID, Marks> SENT = new ConcurrentHashMap<>();
    /** The local player's marks, as the server last said. Plain data, safe on either side. */
    private static volatile Marks client = Marks.NONE;

    private NavigationPerks() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Marks.TYPE, Marks.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> client = msg)));
        NeoForge.EVENT_BUS.addListener(NavigationPerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(NavigationPerks::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    /** Client side: the waymark in the local player's world, if any. */
    public static Optional<BlockPos> waymark() { return client.waymark(); }

    /** Client side: the local player's bed, when Homeward shows it in this world. */
    public static Optional<BlockPos> bed() { return client.bed(); }

    /** Client side: the place somebody pointed the local player to, while it lasts. */
    public static Optional<BlockPos> lead() { return client.lead(); }

    /** Client side: the Navigation level a party leader lends (0: none). */
    public static int lent() { return client.lent(); }

    /**
     * Points {@code p} to {@code to} in their present world: it shows on their compass card for {@code ticks}, or until
     * another lead replaces it. Needs no perk.
     */
    public static void lead(ServerPlayer p, BlockPos to, long ticks) {
        CompoundTag d = p.getPersistentData();
        d.putLong(LEAD, to.asLong());
        d.putString(LEAD_IN, p.level().dimension().location().toString());
        d.putLong(LEAD_UNTIL, p.level().getGameTime() + ticks);
        send(p);
    }

    static boolean compass(ItemStack s) {
        return s.is(Items.COMPASS) || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("compass");
    }

    /** Waymark: sneak-use a compass on a block pins the pip there, or lifts it when it is already there. */
    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !compass(e.getItemStack()) || p.level().getBlockState(e.getPos()).is(Blocks.LODESTONE)
                || !NicheActs.real(p) || !ExileSkills.has(p, WAYMARK)
                || e.getItemStack().is(Items.COMPASS) && MiningVeins.surveying(p, e.getPos())) return;
        CompoundTag d = p.getPersistentData();
        String world = p.level().dimension().location().toString();
        boolean same = d.contains(MARK) && d.getLong(MARK) == e.getPos().asLong() && world.equals(d.getString(MARK_IN));
        if (same) {
            d.remove(MARK);
            d.remove(MARK_IN);
        } else {
            d.putLong(MARK, e.getPos().asLong());
            d.putString(MARK_IN, world);
        }
        p.level().playSound(null, e.getPos(), same ? SoundEvents.ITEM_FRAME_REMOVE_ITEM : SoundEvents.LODESTONE_COMPASS_LOCK,
                SoundSource.PLAYERS, 0.8F, 1.2F);
        send(p);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % EVERY == 0 && NicheActs.real(p)) send(p);
    }

    /** Sends this player's marks when they changed. */
    static void send(ServerPlayer p) {
        Marks next = marks(p);
        if (next.equals(SENT.get(p.getUUID()))) return;
        if (ToClient.send(p, next)) SENT.put(p.getUUID(), next);
    }

    static Marks marks(ServerPlayer p) {
        CompoundTag d = p.getPersistentData();
        String world = p.level().dimension().location().toString();
        Optional<BlockPos> mark = d.contains(MARK) && world.equals(d.getString(MARK_IN)) && ExileSkills.has(p, WAYMARK)
                ? Optional.of(BlockPos.of(d.getLong(MARK))) : Optional.empty();
        Optional<BlockPos> bed = ExileSkills.has(p, HOMEWARD)
                ? Optional.ofNullable(com.cybersicilian.exile_core.house.Houses.bed(p, p.level().dimension())) : Optional.empty();
        Optional<BlockPos> lead = d.contains(LEAD) && world.equals(d.getString(LEAD_IN))
                && p.level().getGameTime() < d.getLong(LEAD_UNTIL) ? Optional.of(BlockPos.of(d.getLong(LEAD))) : Optional.empty();
        // A token is a live bearing, not a persistent waypoint. The previous lead returns when the token goes away.
        return new Marks(mark, bed, GiftPerks.bearing(p).or(() -> lead), lent(p));
    }

    /** The best Navigation level among party members within 32 blocks who hold Lead the Way, if above this player's. */
    static int lent(ServerPlayer p) {
        int own = Senses.level(p, Senses.NAVIGATION), best = 0;
        for (ServerPlayer leader : Fellows.partyNear(p, p.position(), LEAD_RANGE)) {
            if (leader == p || !ExileSkills.has(leader, LEAD_THE_WAY)) continue;
            best = Math.max(best, Senses.level(leader, Senses.NAVIGATION));
        }
        return best > own ? best : 0;
    }
}
