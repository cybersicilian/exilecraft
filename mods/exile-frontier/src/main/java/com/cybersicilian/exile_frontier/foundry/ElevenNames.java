package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * S1 Eleven Names (#3250; {@code docs/score-and-scenes.md}, moment 14; {@code data/exile_frontier/exile/scenes/
 * eleven_names.json}). The Wake Hall's ledger lies open on a lectern at the head of the Archive's nave
 * ({@link FoundryArchive}). Using it the first time plays the scene to the reader alone: a slow push-in on the page
 * as it turns to the eleven names. Then the page opens in their hands ({@link Cue#read}); every later use opens the
 * page at once.
 *
 * <p>The page lists the hall's eleven pods in their row. A pod whose sleeper has woken carries the name they woke
 * under ({@link CryoData#sleepers}); one still shut is only marked sealed, since the order kept no name the reader
 * could know. The reader's own entry stands last, with their Iteration.
 *
 * <p>The ledger is found by where it stands, so it needs no block of its own: the lectern at
 * ({@value #LEDGER_X}, the Archive's floor + 1, {@value #LEDGER_Z}) in the overworld, once the Foundry is built. A
 * Foundry built before the ledger was added has no lectern there, and so no scene.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class ElevenNames {
    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "eleven_names");
    /** Where the ledger's lectern stands in the Archive (the Foundry is built about the world's origin). */
    static final int LEDGER_X = 2, LEDGER_Z = -5;
    /** The names the ledger holds: the hall's eleven. */
    static final int NAMES = 11;
    /** The lectern faces south down the nave: the scene's frame looks back at the reader (yaw 0 is +z). */
    private static final float TOWARD_READER = 0.0F;
    /** Readers waiting for their scene's safe moment, so a second use doesn't queue it twice. */
    private static final Set<UUID> QUEUED = new HashSet<>();

    private ElevenNames() {
    }

    /** Where the ledger stands in this world, or null before the Foundry is built. */
    static BlockPos ledger(MinecraftServer server) {
        FoundryData foundry = FoundryData.get(server);
        return foundry.foundryBuilt()
                ? new BlockPos(LEDGER_X, foundry.foundryTop() - FoundryArchive.H + 1, LEDGER_Z) : null;
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer player)
                || e.getHand() != InteractionHand.MAIN_HAND || level.dimension() != Level.OVERWORLD
                || e.getPos().getX() != LEDGER_X || e.getPos().getZ() != LEDGER_Z
                || !level.getBlockState(e.getPos()).is(Blocks.LECTERN) || !e.getPos().equals(ledger(level.getServer()))) {
            return;
        }
        // The ledger is not a book to take: the lectern's own screen never opens.
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        read(level, player, e.getPos());
    }

    /** The reader's first use plays the scene and then opens the page; after that the page opens at once. */
    static void read(ServerLevel level, ServerPlayer reader, BlockPos ledger) {
        if (!QUEUED.add(reader.getUUID())) return;
        Scenes.Anchor at = new Scenes.Anchor(ledger.getX() + 0.5, ledger.getY(), ledger.getZ() + 0.5, TOWARD_READER, -1);
        Scenes.playWhenSafe(reader, SCENE, p -> at, (p, played) -> {
            if (!played) {   // seen already (or no scene on file, or no safe moment came): just the page
                QUEUED.remove(p.getUUID());
                open(level, p, ledger);
            }
        }, p -> {
            QUEUED.remove(p.getUUID());
            if (!p.hasDisconnected() && p.isAlive()) open(level, p, ledger);
        });
    }

    private static void open(ServerLevel level, ServerPlayer reader, BlockPos ledger) {
        level.playSound(null, ledger, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0F, 0.9F);
        Cue.read(reader, page(reader));
    }

    /** The ledger's page as this reader finds it: the title, ten entries in pod order, and their own last. */
    static List<Component> page(ServerPlayer reader) {
        CryoData cryo = CryoData.get(reader.getServer());
        UUID me = Characters.id(reader);
        String[] woken = new String[NAMES];
        int mine = -1;
        for (CryoData.Sleeper s : cryo.sleepers()) {
            if (s.pod() < 0 || s.pod() >= NAMES) continue;
            if (s.id().equals(me)) {
                mine = s.pod();
            } else if (woken[s.pod()] == null && !s.name().isEmpty()) {
                woken[s.pod()] = s.name();   // late arrivals share a pod: the ledger keeps the first name
            }
        }
        if (mine < 0) mine = NAMES - 1;   // a reader the hall has no pod for is written in at the foot of the row
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("exile_frontier.ledger.title"));
        lines.add(Component.translatable("exile_frontier.ledger.sealed_in"));
        for (int pod = 0; pod < NAMES; pod++) {
            if (pod == mine) continue;
            lines.add(woken[pod] != null
                    ? Component.translatable("exile_frontier.ledger.woken", pod + 1, woken[pod])
                    : Component.translatable("exile_frontier.ledger.sealed", pod + 1));
        }
        lines.add(Component.translatable("exile_frontier.ledger.reader", mine + 1, Characters.name(reader),
                Math.max(1, cryo.iteration(me))));
        return lines;
    }
}
