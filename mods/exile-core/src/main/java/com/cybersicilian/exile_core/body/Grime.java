package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * The grimy state (DESIGN-CALLS: Hygiene, #855; rules in exile-rules {@code body/Hygiene}). Dirty work makes a player
 * grimy: picking up or handling {@code #exile_core:hygiene/grimy} items (rot, night soil), working or breaking
 * {@code #exile_core:hygiene/grimy} blocks (a composter), or wading in {@code #c:is_swamp} water. Field-dressing and
 * corpses call {@link #soil} from their own systems. A soap ({@code #exile_core:hygiene/soaps}) used on yourself, or
 * standing in the rain, washes it off. While grimy, brown motes drift off you now and then; FoodEvents adds the
 * grimy-hands poisoning chance, and {@link GrimeSync} tints a grimy player's skin brown for everyone who sees them.
 */
public final class Grime {
    public static final TagKey<Item> GRIMY_ITEMS = TagKey.create(Registries.ITEM, id("hygiene/grimy"));
    public static final TagKey<Block> GRIMY_BLOCKS = TagKey.create(Registries.BLOCK, id("hygiene/grimy"));
    public static final TagKey<Item> SOAPS = TagKey.create(Registries.ITEM, id("hygiene/soaps"));
    public static final TagKey<Biome> WADES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_swamp"));
    private static final DustParticleOptions GRIME = new DustParticleOptions(new Vector3f(0.36f, 0.27f, 0.16f), 0.8f);

    private Grime() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static void init(IEventBus modBus) {
        GrimeSync.init(modBus);
        NeoForge.EVENT_BUS.addListener((ItemEntityPickupEvent.Post e) -> {
            if (e.getPlayer() instanceof ServerPlayer p && e.getOriginalStack().is(GRIMY_ITEMS)) soil(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (e.getEntity() instanceof ServerPlayer p) used(p, e.getItemStack());
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            if (p.level().getBlockState(e.getPos()).is(GRIMY_BLOCKS)) soil(p);
            else if (com.cybersicilian.exile_core.house.RoomUses.washes(p, e.getPos())) washAtSink(p);
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent e) -> {
            if (e.getPlayer() instanceof ServerPlayer p && e.getState().is(GRIMY_BLOCKS)) soil(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && p.tickCount % 20 == 5) tick(p);
        });
    }

    public static boolean grimy(Player player) {
        return player instanceof ServerPlayer sp && ExileXp.of(sp).grimy();
    }

    /** Right-clicking an item in the air: a soap washes you, a grimy item dirties your hands. */
    public static void used(ServerPlayer player, ItemStack stack) {
        if (stack.is(SOAPS)) wash(player);
        else if (stack.is(GRIMY_ITEMS)) soil(player);
    }

    /** Makes the player grimy (a squelch and a puff of grime the first time). */
    public static void soil(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        PlayerData d = ExileXp.of(player);
        if (d.grimy()) return;
        d.setGrimy(true);
        GrimeSync.changed(player);
        Cue.burst(player.serverLevel(), player.position().add(0, 1, 0), SoundEvents.MUD_STEP, 0.6f, 0.8f, GRIME, 8);
    }

    /**
     * A sink in a bathroom (house/RoomUses, 2026-12-09): plain water washes there, grime and Soiled both, where
     * elsewhere only soap or rain does.
     */
    private static void washAtSink(ServerPlayer player) {
        boolean soiled = player.hasEffect(com.cybersicilian.exile_core.body.continence.ExileContinence.SOILED);
        if (soiled) player.removeEffect(com.cybersicilian.exile_core.body.continence.ExileContinence.SOILED);
        if (!ExileXp.of(player).grimy() && soiled) {
            Cue.burst(player.serverLevel(), player.position().add(0, 1, 0), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 0.7f, 1.2f,
                    ParticleTypes.BUBBLE_POP, 10);
        }
        wash(player);
    }

    /** Washes the player clean (bubbles and a splash). */
    public static void wash(ServerPlayer player) {
        PlayerData d = ExileXp.of(player);
        if (!d.grimy()) return;
        d.setGrimy(false);
        GrimeSync.changed(player);
        Cue.burst(player.serverLevel(), player.position().add(0, 1, 0), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 0.7f, 1.2f,
                ParticleTypes.BUBBLE_POP, 10);
    }

    private static void tick(ServerPlayer player) {
        boolean grimy = ExileXp.of(player).grimy();
        if (grimy && Sky.wetFromSky(player.level(), player.blockPosition().above())) {
            wash(player);
        } else if (!grimy && player.isInWater() && player.level().getBiome(player.blockPosition()).is(WADES)) {
            soil(player);
        } else if (grimy && player.tickCount % 80 == 5) {
            Vec3 at = player.position().add(0, 0.8, 0);
            Cue.motes(player.serverLevel(), at, GRIME, 2, 0.3);
        }
    }
}
