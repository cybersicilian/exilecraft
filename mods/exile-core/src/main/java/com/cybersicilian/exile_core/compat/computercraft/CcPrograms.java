package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.character.Characters;
import dan200.computercraft.shared.computer.inventory.AbstractComputerMenu;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/**
 * CC: Tweaked's file opens, from {@code mixin.compat.computercraft.FsApiMixin}, handed to {@link ProgramAuthors}. Lua
 * runs on CC's computer threads, so each call hops to the server thread before reading players or saved data. Names
 * CC types: loaded only from that mixin, which applies only with CC: Tweaked.
 */
public final class CcPrograms {
    private CcPrograms() {}

    /** {@code fs.open(path, mode)} succeeded on computer {@code id}. */
    public static void opened(int id, String path, String mode) {
        boolean writes = mode.startsWith("w") || mode.startsWith("a");
        onServer(server -> {
            if (!writes) ProgramAuthors.ran(server, id, path);
            else {
                UUID author = atTerminal(server, id);
                if (author != null) ProgramAuthors.written(server, id, path, author);
            }
        });
    }

    /** {@code fs.move} or {@code fs.copy} succeeded. */
    public static void carried(int id, String from, String to, boolean move) {
        onServer(server -> ProgramAuthors.carried(server, id, from, to, move));
    }

    /**
     * The character ({@link Characters#id}) of the player with computer {@code id}'s terminal open (a computer's,
     * turtle's or pocket computer's screen).
     */
    static @Nullable UUID atTerminal(MinecraftServer server, int id) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p instanceof FakePlayer) && p.containerMenu instanceof AbstractComputerMenu menu
                    && menu.getComputer() != null && menu.getComputer().getID() == id) {
                return Characters.id(p);
            }
        }
        return null;
    }

    private static void onServer(java.util.function.Consumer<MinecraftServer> task) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) server.execute(() -> task.accept(server));
    }
}
