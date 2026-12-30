package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.gear.WornShield;
import java.util.function.BiPredicate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.ThrowPerks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Knife bandolier (#2985): throwing knives ride the arrow ammo slots ({@code #curios:ammo} takes them), and with
 * the bandolier worn the use key throws one whatever you hold. The use goes to the main hand first, as vanilla offers
 * it: eating, placing, drawing a bow or opening a chest come first. When it reaches an empty off hand and no worn shield
 * is drawn there ({@link WornShield}), the client ({@code client/KnifeBandolierClient}) sends {@link Throw} and the
 * server throws the first knife in the slots, at a quick flick's strength, with a short cooldown on knives.
 * <p>
 * Which items are knives is the tag {@link #KNIVES}; how one flies is its mod's, given by {@link #provideThrow} (Exile
 * Tinkers throws its throwing knife as Tinkers throws a held one). Core names no knife mod.
 */
public final class KnifeBandolier {
    /** Items the bandolier throws from the ammo slots. */
    public static final TagKey<Item> KNIVES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bandolier_knives"));
    /** Ticks between two throws from the bandolier. */
    static final int COOLDOWN = 10;

    /** Client to server: the use key reached an empty off hand with a bandolier worn. */
    public record Throw() implements CustomPacketPayload {
        public static final Type<Throw> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bandolier_throw"));
        public static final StreamCodec<FriendlyByteBuf, Throw> CODEC = StreamCodec.unit(new Throw());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static volatile BiPredicate<ServerPlayer, ItemStack> thrower = (p, knife) -> false;

    @FunctionalInterface
    public interface AimedThrow {
        boolean launch(ServerPlayer player, ItemStack knife, Mob target);
    }
    private static AimedThrow aimed;
    public static void provideAimedThrow(AimedThrow handler) { aimed = handler; }

    private KnifeBandolier() {}

    /** Set once by the knife's mod: throws {@code knife} (one, a copy out of the slot) from the player; true if it flew. */
    public static void provideThrow(BiPredicate<ServerPlayer, ItemStack> t) { thrower = t; }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Throw.TYPE, Throw.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && !storm(p)) throwOne(p);
                })));
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.combat.client.KnifeBandolierClient.init();
    }

    /** The first knife in the arrow ammo slots, or empty. Either side. */
    public static ItemStack knife(Player p) {
        return AmmoSlots.find(p, Ammo.Kind.ARROWS, s -> s.is(KNIVES));
    }

    /** Whether a use reaching this player's off hand throws a knife from the bandolier. Either side. */
    public static boolean throwsKnife(Player p) {
        if (!p.getOffhandItem().isEmpty() || WornShield.draws(p) || !NicheActs.wears(p, ClassAccessories.BANDOLIER)) return false;
        ItemStack knife = knife(p);
        return !knife.isEmpty() && !p.getCooldowns().isOnCooldown(knife.getItem());
    }

    /** Use the ordinary off-hand gesture while crouching. Pay only for tools actually launched. */
    private static boolean storm(ServerPlayer p) {
        if (aimed == null || !p.isShiftKeyDown() || p.isSpectator() || !p.isAlive() || !throwsKnife(p)
                || !ExileSkills.has(p, "throwing.storm_of_blades") || !ThrowPerks.stormReady(p)) return false;
        var eye = p.getEyePosition();
        var look = p.getLookAngle();
        var targets = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16),
                m -> m instanceof Enemy && m.isAlive() && !p.isAlliedTo(m) && m.distanceToSqr(p) <= 256
                        && m.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > .5 && p.hasLineOfSight(m));
        if (targets.isEmpty()) return false;
        targets.sort(java.util.Comparator.comparingDouble(p::distanceToSqr));
        int sent = 0;
        for (ItemStack stack : AmmoSlots.stacks(p, Ammo.Kind.ARROWS)) {
            if (!stack.is(KNIVES)) continue;
            int count = stack.getCount();
            var type = stack.getItem();
            for (int i=0; i<count; i++) {
                if (!aimed.launch(p, stack.copyWithCount(1), targets.get(sent % targets.size()))) break;
                if (sent++ == 0) ThrowPerks.spendStorm(p);
                if (!p.getAbilities().instabuild) stack.shrink(1);
                p.getCooldowns().addCooldown(type, COOLDOWN);
            }
        }
        return sent != 0;
    }

    /** Throws the first knife in the slots; true when one flew. */
    public static boolean throwOne(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive() || !throwsKnife(p)) return false;
        ItemStack knife = knife(p);
        if (!thrower.test(p, knife.copyWithCount(1))) return false;
        p.getCooldowns().addCooldown(knife.getItem(), COOLDOWN);
        if (!p.getAbilities().instabuild) knife.shrink(1);
        return true;
    }
}
