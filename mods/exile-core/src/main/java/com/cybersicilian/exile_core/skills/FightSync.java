package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The fight perks the client acts on itself (#2421), sent to their holder's client when the set changes, so
 * {@code skills/client/FightClient} can draw or steer without asking the server: Archery's Arc Shot and Quick Draw,
 * Siegecraft's Field of Fire, Alchemy's Salt Sense (the second salt's ghost, {@code alchemy.client.SchemeHand}) and
 * Exploration's Core Samples (richness on IE's core sample, {@code mixin.compat.ie.CoresampleRichnessMixin}) and Reading's
 * Squint and Bookmark ({@code reading.client.LegibleText}, {@code reading.client.Bookmarks}), and Navigation's Star Bearing and
 * Back Bearing (Exile Wilderness's compass card), Observation's Long Look ({@code compat.jade.ObservationClient}), and
 * Self Awareness's Gut Feeling, Pins and Needles and Body Clock ({@code hud.client.InnerEar}), and Agility's Ledge Hang
 * (ParCool's stamina lives on the client, {@code compat.movement.ParCoolStamina}). Same shape
 * as {@code combat.AimSync}. Any perk the client must know joins {@link #CLIENT_PERKS}.
 */
public record FightSync(List<String> perks) implements CustomPacketPayload {
    public static final String ARC_SHOT = "archery.arc_shot", QUICK_DRAW = "archery.quick_draw",
            FIELD_OF_FIRE = "siegecraft.field_of_fire", SALT_SENSE = "alchemy.salt_sense",
            CORE_SAMPLES = "exploration.core_samples";
    /** Every perk a client needs to know it holds. */
    static final List<String> CLIENT_PERKS = List.of(OddJobsWaveNinePerks.JUNK_SENSE, ARC_SHOT, QUICK_DRAW, "gunnery.hip_brace", FIELD_OF_FIRE, SALT_SENSE, CORE_SAMPLES,
            com.cybersicilian.exile_core.reading.ReadingPerks.SQUINT, com.cybersicilian.exile_core.reading.ReadingPerks.BOOKMARK,
            HelmPerks.ICE_RUN, HelmPerks.STEADY_DECK,
            NavigationPerks.STAR_BEARING, NavigationPerks.WAYMARK, NavigationPerks.BACK_BEARING, ObservationPerks.LONG_LOOK,
            Precision.RULE_OF_THUMB, Precision.DEAD_RECKONING, NoticePerks.EMBER_EYES, WeatherAndSensePerks.COUNT_THE_SECONDS,
            com.cybersicilian.exile_core.body.TreatmentItem.SPLINT_SELF,
            Senses.GUT_FEELING, Senses.PINS_AND_NEEDLES, Senses.BODY_CLOCK,
            com.cybersicilian.exile_core.stamina.Stamina.LEDGE_HANG,
            "channeling.palm", "channeling.spell_fusion", "channeling.reprise", "channeling.storm_within", "sentinel.shield_up", "sentinel.iron_grip",
            StancePerks.OFF_THE_BLOCKS, "agility.skid_stop", "agility.handrail", HandVerbPerks.SAVOUR, "archery.pick_the_shaft", "getting_ambushed.over_the_shoulder", "photography.frame_up", "photography.self_portrait", "photography.spirit_photography", "skating.snowplough",
            FarmPerks.MUTATION_SENSE, TradePerks.SHARP_EYE, TradePerks.BARTER, HuntingPerks.TROPHY_SCORE, SmithingMakePerks.REMELT,
            com.cybersicilian.exile_core.food.EatingPerks.SNIFF);

    public static final Type<FightSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fight_perks"));
    public static final StreamCodec<FriendlyByteBuf, FightSync> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), FightSync::perks, FightSync::new).cast();
    private static final int CHECK_TICKS = 40;
    private static final Map<UUID, List<String>> SENT = new ConcurrentHashMap<>();
    /** The local player's client perks; none until the server says. */
    private static volatile Set<String> client = Set.of();

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Whether the local player holds this perk (client side; only the ids in {@link #CLIENT_PERKS} are ever known). */
    public static boolean clientHas(String perk) { return client.contains(perk); }

    public static void init(IEventBus modBus) {
        DarkVoyage.init(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(TYPE, CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> client = Set.copyOf(msg.perks()))));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % CHECK_TICKS == 0) send(sp, false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) send(sp, true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) send(sp, true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    static void send(ServerPlayer sp, boolean always) {
        List<String> held = new ArrayList<>();
        for (String perk : CLIENT_PERKS) if (ExileSkills.has(sp, perk)) held.add(perk);
        if (HelmPerks.braking(sp)) held.add(HelmPerks.BRAKE + sp.getVehicle().getUUID());
        if (Stance.sliding(sp)) held.add("sprinting.slide");
        if (GlidePerks.strafing(sp)) held.add(GlidePerks.STRAFE);
        if (WaterPerks.canTread(sp)) held.add("swimming.tread_water");
        if (OffMap.bushwhack(sp)) held.add(OddJobsWaveSevenPerks.BUSHWHACK);
        if (GunsmithShots.mounted(sp)) held.add("gunnery.mounted");
        if (StillnessPerks.steady(sp)) held.add(StillnessPerks.STEADY);
        if (StillnessPerks.stillTicks(sp) >= GunneryRest.AIMED || ExileSkills.has(sp, GunneryRest.REST))
            held.add(GunneryRest.REST);
        if (GritPerks.fullStride(sp)) held.add(GritPerks.GRIT_TEETH);
        if (Naps.dreaming(sp)) held.add("napping.dream_walk");
        if (FeatSenses.clearStorm(sp)) held.add(FeatSenses.CLEAR_STORM);
        if (!always && held.equals(SENT.get(sp.getUUID()))) return;
        if (ToClient.send(sp, new FightSync(List.copyOf(held)))) SENT.put(sp.getUUID(), held);
    }
}
