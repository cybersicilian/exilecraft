package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile.rules.weather.Lightning;
import com.cybersicilian.exile.rules.weather.Thermals;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Two climate hooks (idea 9, #876; rules in exile-rules {@code weather/Thermals} and {@code weather/Lightning}).
 * <ul>
 *   <li>Thermals: a player gliding on wings over {@code #exile_core:weather/thermals} (a lit campfire, lava, magma, a
 *   forge) rises, more the closer the heat. Paragliders lifts its own gliders from its wind sources.</li>
 *   <li>Lightning: out under a thunderstorm, worn or held {@code #exile_core:weather/conductive} gear (and pieces
 *   other mods count through {@link #conductors}) draws strikes; a lightning rod a mod registers through
 *   {@link #rods} (a copper rod modifier) takes the strike instead, harmlessly.</li>
 * </ul>
 */
public final class SkyHooks {
    public static final TagKey<Block> THERMALS = TagKey.create(Registries.BLOCK, id("weather/thermals"));
    public static final TagKey<Item> CONDUCTIVE = TagKey.create(Registries.ITEM, id("weather/conductive"));

    private static final List<ToIntFunction<ServerPlayer>> CONDUCTORS = new CopyOnWriteArrayList<>();
    private static final List<Predicate<net.minecraft.world.item.ItemStack>> CONDUCTIVE_ITEMS = new CopyOnWriteArrayList<>();
    private static final List<Predicate<ServerPlayer>> RODS = new CopyOnWriteArrayList<>();

    private SkyHooks() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** Metal pieces no item tag can see (Tinkers gear by its materials): added to the tagged count. */
    public static void conductors(ToIntFunction<ServerPlayer> count) { CONDUCTORS.add(count); }

    /** Registers material-aware conductive gear, including armour whose item ID is shared by many materials. */
    public static void conductiveItems(Predicate<net.minecraft.world.item.ItemStack> test) { CONDUCTIVE_ITEMS.add(test); }

    /** Whether this individual item conducts, including material-aware gear. */
    public static boolean conductive(net.minecraft.world.item.ItemStack stack) {
        return stack.is(CONDUCTIVE) || CONDUCTIVE_ITEMS.stream().anyMatch(test -> test.test(stack));
    }

    /** Something carried that draws lightning on purpose (a copper rod modifier). */
    public static void rods(Predicate<ServerPlayer> carries) { RODS.add(carries); }

    private record Strike(LightningBolt bolt,long tick) {}
    private static final java.util.List<Strike> pending=new java.util.ArrayList<>();
    static void init(IEventBus game) {
        game.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post event)->{
            for(var it=pending.iterator();it.hasNext();) {
                Strike strike=it.next();
                ServerLevel l=(ServerLevel)strike.bolt.level();
                if(l.getGameTime()<strike.tick)continue;
                it.remove();
                if(l.hasChunkAt(strike.bolt.blockPosition()))l.addFreshEntity(strike.bolt);
            }
        });
        game.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event)->pending.clear());
        game.addListener((PlayerTickEvent.Post e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.isSpectator()) return;
            if (p.isFallFlying()) thermal(p);
            if (p.tickCount % (Lightning.CHECK_SECONDS * 20) == 7) lightning(p);
        });
    }

    /** The height of the first thermal source below the player within range, or 0. */
    public static int heatBelow(ServerLevel level, BlockPos from) {
        BlockPos.MutableBlockPos at = from.mutable();
        for (int h = 1; h <= Thermals.RANGE; h++) {
            at.move(0, -1, 0);
            BlockState s = level.getBlockState(at);
            if (s.is(THERMALS)) return s.hasProperty(CampfireBlock.LIT) && !s.getValue(CampfireBlock.LIT) ? 0 : h;
            if (!s.isAir()) return 0; // a roof or the ground: no thermal past it
        }
        return 0;
    }

    private static void thermal(ServerPlayer player) {
        double lift = Thermals.lift(heatBelow(player.serverLevel(), player.blockPosition()));
        if (lift <= 0) return;
        player.setDeltaMovement(player.getDeltaMovement().add(0, lift, 0));
        player.hurtMarked = true; // the client flies the player: send the push
    }

    /** Worn and held conductive pieces, plus any a mod counts. */
    public static int metalPieces(ServerPlayer player) {
        int n = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (player.getItemBySlot(slot).is(CONDUCTIVE)) n++;
        for (ToIntFunction<ServerPlayer> c : CONDUCTORS) n += c.applyAsInt(player);
        return n;
    }

    /** Whether the player carries something a mod registered through {@link #rods}. */
    public static boolean carriesRod(ServerPlayer player) {
        return RODS.stream().anyMatch(r -> r.test(player));
    }

    private static void lightning(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        Lightning.Outcome out = Lightning.check(metalPieces(player), Sky.thunderingAt(level, head), level.canSeeSky(head),
                carriesRod(player), player.getRandom().nextDouble());
        if (out == Lightning.Outcome.NONE) return;
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(player.getX(), player.getY(), player.getZ());
        bolt.setVisualOnly(out == Lightning.Outcome.DRAWN);
        boolean warned=false;
        for(ServerPlayer q:level.players()) if(q.distanceToSqr(player)<1024 && com.cybersicilian.exile_core.character.Characters.has(q,"thunder_knee")) {
            warned=true;
            q.playNotifySound(net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER.value(),net.minecraft.sounds.SoundSource.WEATHER,.3f,1.6f);
        }
        if(warned)pending.add(new Strike(bolt,level.getGameTime()+20));
        else level.addFreshEntity(bolt);
    }
}
