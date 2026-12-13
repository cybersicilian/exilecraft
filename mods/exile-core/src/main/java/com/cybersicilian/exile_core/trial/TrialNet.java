package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The trial screen's wire (operators only): the server sends a {@link TrialView} when the screen opens and after every
 * action; the screen sends an {@link Act} (a switch, a skill level, a perk, a loadout) or a {@link Gear} (an item put in a
 * slot). Every action runs through {@link TrialActions}, the same code as {@code /exile trial}.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class TrialNet {
    private TrialNet() {}

    /** What an {@link Act} does; {@code arg} and {@code value} as each needs. */
    public enum Verb {
        /** Send the view again. */ ASK,
        /** value 1 on, 0 off. */ IMMORTAL, RECORD,
        HEAL, STOP,
        /** arg a skill id or {@code all}, value the level. */ SKILL,
        /** arg the perk id, value 1 take, 0 drop. */ PERK,
        /** arg a skill id or {@code all}, value 1 take every perk its level allows, 0 drop them all. */ PERKS,
        /** arg the attribute id, value the points. */ ATTRIBUTE,
        /** arg the loadout's name. */ SAVE, LOAD, DELETE,
        RESTORE,
        /** Empty the inventory. */ CLEAR,
        /** arg a boss's call id (#2706): call it here as {@code /exile boss <id> trial}. */ BOSS,
        /** Send away every boss called so ({@code /exile boss clear}). */ BOSS_CLEAR
    }

    public record Act(Verb verb, String arg, int value) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "trial_act"));
        public static final StreamCodec<ByteBuf, Act> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.map(i -> Verb.values()[i], Verb::ordinal), Act::verb,
                ByteBufCodecs.stringUtf8(256), Act::arg,
                ByteBufCodecs.VAR_INT, Act::value, Act::new);

        public Act(Verb verb) { this(verb, "", 0); }

        @Override
        public Type<Act> type() { return TYPE; }
    }

    /** Puts {@code stack} in inventory slot {@code slot} (an empty stack empties it). */
    public record Gear(int slot, ItemStack stack) implements CustomPacketPayload {
        public static final Type<Gear> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "trial_gear"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Gear> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Gear::slot, ItemStack.OPTIONAL_STREAM_CODEC, Gear::stack, Gear::new);

        @Override
        public Type<Gear> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("1");
        if (FMLEnvironment.dist.isClient()) {
            r.playToClient(TrialView.TYPE, TrialView.CODEC,
                    (v, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_core.trial.client.TrialScreen.receive(v)));
        } else {
            r.playToClient(TrialView.TYPE, TrialView.CODEC, (v, ctx) -> {});
        }
        r.playToServer(Act.TYPE, Act.CODEC, (a, ctx) -> ctx.enqueueWork(() -> operator(ctx, p -> send(p, false, act(p, a)))));
        r.playToServer(Gear.TYPE, Gear.CODEC,
                (g, ctx) -> ctx.enqueueWork(() -> operator(ctx, p -> send(p, false, TrialActions.slot(p, g.slot(), g.stack())))));
    }

    /** Opens the screen on {@code p}'s client; false when the client cannot show it (no Exile Core there). */
    static boolean open(ServerPlayer p) {
        return ToClient.canReceive(p, TrialView.TYPE) && send(p, true, TrialActions.Said.NONE);
    }

    private static boolean send(ServerPlayer p, boolean open, TrialActions.Said said) {
        return ToClient.send(p, TrialView.of(p, open, said));
    }

    private static void operator(IPayloadContext ctx, Consumer<ServerPlayer> run) {
        if (ctx.player() instanceof ServerPlayer p && p.hasPermissions(2)) run.accept(p);
    }

    private static TrialActions.Said act(ServerPlayer p, Act a) {
        boolean on = a.value() != 0;
        return switch (a.verb()) {
            case ASK -> TrialActions.Said.NONE;
            case IMMORTAL -> TrialActions.immortal(p, on);
            case RECORD -> TrialActions.record(p, on);
            case HEAL -> TrialActions.heal(p);
            case STOP -> TrialActions.stop(p);
            case SKILL -> TrialActions.skill(p, a.arg(), a.value());
            case PERK -> TrialActions.perk(p, a.arg(), on);
            case PERKS -> TrialActions.perks(p, a.arg(), on);
            case ATTRIBUTE -> TrialActions.attribute(p, a.arg(), a.value());
            case SAVE -> TrialActions.save(p, a.arg());
            case LOAD -> TrialActions.load(p, a.arg());
            case DELETE -> TrialActions.delete(p, a.arg());
            case RESTORE -> TrialActions.restore(p);
            case CLEAR -> TrialActions.clear(p);
            case BOSS -> shown(p, BossCallCommand.summon(p, a.arg(), true));
            case BOSS_CLEAR -> shown(p, BossCallCommand.clearAll(p.server));
        };
    }

    /**
     * A boss call's answer, in the operator's chat too, as {@code /exile boss} gives it: the screen closes on a call,
     * so the fight starts at once. Not the action bar, which the pack keeps empty ({@code mixin/ActionBarMixin}).
     */
    private static TrialActions.Said shown(ServerPlayer p, TrialActions.Said said) {
        if (!said.text().isEmpty()) p.sendSystemMessage(net.minecraft.network.chat.Component.literal(said.text()));
        return said;
    }
}
