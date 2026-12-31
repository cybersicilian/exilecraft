package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.ExileSkills;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/** One API per CC computer. Resolve the actual terminal and the file's character on the server.
 * Lua never supplies a player, location, relationship change or amount. */
public final class ProgramDesk implements ILuaAPI {
    private final IComputerSystem system;
    private ProgramStage.Take take;

    public static void init(IEventBus modBus, IEventBus game) {
        ComputerCraftAPI.registerAPIFactory(ProgramDesk::new);
        ComputerCraftAPI.registerAPIFactory(UnitDesk::new);
        ProgramStage.init(game);
        TurtleDrive.init(modBus, game);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ProgrammingGameTest.class));
    }

    private ProgramDesk(IComputerSystem system) { this.system = system; }

    @Override public String[] getNames() { return new String[]{"exilePrograms"}; }

    static boolean localFile(String path) {
        if (path.isBlank() || path.length() > 256 || path.chars().anyMatch(Character::isISOControl)) return false;
        var name = ProgramAuthors.norm(path);
        return !name.equals("rom") && !name.startsWith("rom/") && !name.startsWith("../") && !name.contains("/../")
                && ProgramAuthors.isProgram(name);
    }

    private ProgramAuthors.Entry file(String path) {
        return localFile(path) ? ProgramAuthors.get(system.getLevel().getServer()).file(system.getID(), path) : null;
    }

    /** Shared screens are public to read but cannot establish who typed a privileged command. */
    private ServerPlayer editor(String key, UUID author) {
        var editor = CcPrograms.editor(system.getLevel().getServer(), system.getID());
        return editor != null
                && (author == null || Characters.id(editor).equals(author))
                && ExileSkills.has(editor, key) ? editor : null;
    }

    @LuaFunction(mainThread = true)
    public final boolean annotate(String path, int line, String words) {
        var file = file(path);
        if (file == null || editor("programming.comment", file.author()) == null || !file.notes().annotate(line, words))
            return false;
        ProgramAuthors.get(system.getLevel().getServer()).setDirty();
        return true;
    }

    @LuaFunction(mainThread = true)
    public final String notes(String path) {
        var file = file(path);
        return file == null ? "" : file.notes().read();
    }

    @LuaFunction(mainThread = true)
    public final boolean step(String path) {
        return localFile(path) && editor("programming.step_through", null) != null;
    }

    @LuaFunction(mainThread = true)
    public final boolean watch(String path) {
        var file = file(path);
        if (file == null) return false;
        var author = Characters.awake(system.getLevel().getServer(), file.author());
        return author != null && ExileSkills.has(author, "programming.watchdog");
    }

    @LuaFunction(mainThread = true)
    public final String stage(String path, String mode) {
        take = null;
        var file = file(path);
        if (file == null || !(mode.equals("duck") || mode.equals("puppet"))) return null;
        boolean show = mode.equals("puppet");
        var actor = editor(show ? "programming.puppet_show" : "programming.rubber_duck", file.author());
        if (actor == null) return null;
        var start = ProgramStage.start(system, actor, path, file.notes());
        if (show) take = start;
        return start == null ? null : start.side().getName();
    }

    @LuaFunction(mainThread = true)
    public final boolean curtain(String path) {
        var prior = take;
        take = null;
        var file = file(path);
        if (prior == null || file == null || !path.equals(prior.path())) return false;
        var actor = editor("programming.puppet_show", file.author());
        return actor != null && ProgramStage.finish(system, actor, prior, file.notes());
    }
}
