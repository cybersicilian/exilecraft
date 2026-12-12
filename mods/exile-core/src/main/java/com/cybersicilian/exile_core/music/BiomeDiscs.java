package com.cybersicilian.exile_core.music;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.EitherHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Biome music discs (#1181, Ian's verdict on call 5: discs, not wax cylinders). A blank wax disc held up through a
 * biome's own track records it: it becomes a {@link #DISC} that plays that track in any jukebox. A biome has a track
 * when a jukebox song named for it exists, {@code data/exile_core/jukebox_song/biome/<ns>/<path>.json}, so the set is
 * data: adding a song file adds a disc, with no table here. Each biome's first disc pays Curating once
 * ({@link #COLLECTION}, more the further the set goes).
 *
 * <p>The songs name their sound event inline ({@code exile_core:music.<id>}, docs/music.md), so a disc can be recorded
 * before its track is cut: it plays once {@code tools/music/cut.py} writes the ogg and the sounds.json entry (#1245).
 */
public final class BiomeDiscs {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    /** How long the disc must be held up to take the track: ten seconds of standing and listening. */
    public static final int RECORD_TICKS = 200;
    /** The Curating act paid for each biome's first disc. */
    public static final ResourceLocation COLLECTION = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "disc_collection");
    /** The prefix of a player's firsts, one per biome recorded. */
    static final String FIRST = "biome_disc:";

    public static final DeferredItem<WaxDisc> WAX_DISC = ITEMS.registerItem("wax_disc", WaxDisc::new, new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> DISC = ITEMS.registerItem("biome_disc", Item::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    private BiomeDiscs() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(WAX_DISC.get());
        });
    }

    /** The song a biome's disc plays: {@code exile_core:biome/<ns>/<path>}. */
    public static ResourceKey<JukeboxSong> songKey(ResourceKey<Biome> biome) {
        ResourceLocation b = biome.location();
        return ResourceKey.create(Registries.JUKEBOX_SONG,
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "biome/" + b.getNamespace() + "/" + b.getPath()));
    }

    /** The song of the biome at {@code pos}, if it has one. */
    public static Optional<Holder<JukeboxSong>> songAt(Level level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().flatMap(b ->
                level.registryAccess().registryOrThrow(Registries.JUKEBOX_SONG).getHolder(songKey(b)).map(h -> (Holder<JukeboxSong>) h));
    }

    /** A recorded disc that plays {@code song}. */
    public static ItemStack disc(Holder<JukeboxSong> song) {
        ItemStack out = new ItemStack(DISC.get());
        out.set(DataComponents.JUKEBOX_PLAYABLE, new JukeboxPlayable(new EitherHolder<>(song), true));
        return out;
    }

    /** How many biomes' discs the player has recorded. */
    static int recorded(ServerPlayer player) {
        return (int) ExileXp.of(player).progress().firsts().stream().filter(k -> k.startsWith(FIRST)).count();
    }

    /** Records the song where the player stands; empty when the biome has none. Pays the biome's first disc once. */
    public static Optional<ItemStack> record(ServerPlayer player) {
        Optional<Holder<JukeboxSong>> song = songAt(player.level(), player.blockPosition());
        if (song.isEmpty()) return Optional.empty();
        String key = FIRST + song.get().unwrapKey().map(k -> k.location().toString()).orElse("?");
        if (!ExileXp.of(player).progress().seen(key)) {
            ExileXp.of(player).progress().first(key);
            NicheActs.credit(player, COLLECTION, null, recorded(player));
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.2f);
        }
        return Optional.of(disc(song.get()));
    }

    /** The blank: held up (as a horn is) for {@link #RECORD_TICKS}, it takes the biome's track. */
    public static final class WaxDisc extends Item {
        public WaxDisc(Properties props) { super(props); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (songAt(level, player.blockPosition()).isEmpty()) {
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.cybersicilian.exile_core.cue.Cue.no(sp, com.cybersicilian.exile_core.cue.Why.PLACE);   // no song here
                return InteractionResultHolder.fail(stack);
            }
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity entity) { return RECORD_TICKS; }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.TOOT_HORN; }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            if (!(entity instanceof ServerPlayer player)) return stack;
            Optional<ItemStack> disc = record(player);
            if (disc.isEmpty()) return stack;
            stack.consume(1, player);
            if (stack.isEmpty()) return disc.get();
            if (!player.getInventory().add(disc.get())) player.drop(disc.get(), false);
            return stack;
        }
    }
}
