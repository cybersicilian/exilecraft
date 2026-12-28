package exile;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;
import static exile.Release.*;
import static java.nio.file.StandardCopyOption.*;

record Target(Path root, Path profiles, BooleanSupplier busy, MemoryMode memory, int heapGiB,
              Optimization.Options options) {
    static final String TUNING="META-INF/exilecraft/optimizations-v1";
    Target(Path root, Path profiles, BooleanSupplier busy, MemoryMode memory, int heapGiB) {
        this(root,profiles,busy,memory,heapGiB,Optimization.Options.AUTO);
    }
    Target withOptions(Optimization.Options value) { return new Target(root,profiles,busy,memory,heapGiB,value); }
    Target(Path root, Path profiles, BooleanSupplier busy, MemoryMode mode) { this(root,profiles,busy,mode,0); }
    Target withHeap(int gib) { return new Target(root,profiles,busy,memory,gib,options); }
    private HeapLimit limit(Path game) {
        return limit(game,Optimization.Machine.detect());
    }
    private HeapLimit limit(Path game, Optimization.Machine hardware) {
        var preset=memory.forGame(game);
        var flags=MemoryMode.supports(game,TUNING)
                ? options.resolve(memory,hardware,MemoryMode.supports(game,ClientFeatures.SUPPORT)) : Optimization.Flags.EMPTY;
        var heap=new HeapLimit(preset,preset==memory.effective()?heapGiB:0,flags);
        if(memory.unknown() || !MemoryMode.supports(game,TUNING) || !MemoryMode.supports(game,ClientFeatures.SUPPORT))
            return heap;
        return heap.benchmark(System.getProperty("exilecraft.trialHeapMiB"))
                .diagnostics(System.getProperty("exilecraft.benchmarkNmt"));
    }
    private static final BooleanSupplier RUNNING = Target::running;

    Target(Path root, Path profiles) { this(root, profiles, RUNNING); }
    Target(Path root, Path profiles, BooleanSupplier busy) { this(root, profiles, busy, MemoryMode.AUTO); }
    Target withMemory(MemoryMode requested) { return new Target(root, profiles, busy, requested,heapGiB,options); }

    static final String MC = "1.21.1", NEO = "21.1.267", LOADER = "neoforge-" + NEO;
    static final String INSTALLER_HASH = "25bbe66e82205abeccdfd23bdac61e6a8e9ff1333885f3c9f31d392a5ec97e60";
    static final String OS = System.getProperty("os.name");
    static final boolean MAC = OS.startsWith("Mac"), WIN = OS.startsWith("Windows");
    static final Path HOME = Path.of(System.getProperty("user.home"));
    boolean prism() { return profiles == null; }
    public String toString() { return (prism() ? "Prism" : "Minecraft") + "  ·  " + root; }

    static List<Target> detect() {
        Path data = MAC ? HOME.resolve("Library/Application Support") :
                WIN ? Path.of(System.getenv().getOrDefault("APPDATA", HOME.resolve("AppData/Roaming").toString())) :
                Path.of(System.getenv().getOrDefault("XDG_DATA_HOME", HOME.resolve(".local/share").toString()));
        var roots = new LinkedHashSet<Path>();
        for (String env : List.of("MINECRAFT_HOME", "PRISMLAUNCHER_HOME")) {
            String value = System.getenv(env);
            if (value != null && !value.isBlank()) roots.add(Path.of(value));
        }
        roots.add(data.resolve("PrismLauncher"));
        roots.add(HOME.resolve(".var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher"));
        roots.add(MAC ? data.resolve("minecraft") : (WIN ? data : HOME).resolve(".minecraft"));
        roots.add(HOME.resolve(".minecraft"));
        roots.add(HOME.resolve("snap/minecraft-launcher/common/.minecraft"));
        var targets = new LinkedHashSet<Target>();
        for (Path root : roots) {
            try { targets.add(at(root)); } catch (IOException ignored) { /* absent */ }
        }
        return new ArrayList<>(targets);
    }

    static Target at(Path dir) throws IOException {
        Path root = dir.toRealPath();
        if (Files.isRegularFile(root.resolve("prismlauncher.cfg")))
            return new Target(root, null);
        for (String name : List.of("launcher_profiles_microsoft_store.json", "launcher_profiles.json")) {
            if (Files.isRegularFile(root.resolve(name), LinkOption.NOFOLLOW_LINKS))
                return new Target(root, root.resolve(name));
        }
        throw new IOException("Choose a Minecraft data folder with launcher profiles or a Prism data folder");
    }

    Path instances() throws IOException {
        if (!prism()) return root.resolve("exilecraft");
        for (String line : Files.readAllLines(root.resolve("prismlauncher.cfg"))) {
            if (line.startsWith("InstanceDir=") && !line.substring(12).isBlank()) {
                String path = line.substring(12).replace("\\\\", "\\");
                if (path.startsWith("@") || path.contains("\"")) throw new IOException("Unsupported Prism InstanceDir");
                return root.resolve(path).normalize();
            }
        }
        return root.resolve("instances");
    }

    /** Only game folders are candidates. Dependencies still have to match the release SHA-512. */
    List<Path> localGames() throws IOException {
        var sources = new ArrayList<Path>();
        if (prism()) {
            if (Files.isDirectory(instances())) try (var dirs = Files.list(instances())) {
                for (var dir : dirs.toList()) {
                    sources.add(dir.resolve(".minecraft"));
                    sources.add(dir.resolve("minecraft"));
                }
            }
        } else {
            sources.add(root);
            var data = parse(Files.newInputStream(profiles), 16 << 20).getAsJsonObject("profiles");
            if (data == null) throw new IOException("Missing launcher profiles");
            for (var entry : data.entrySet()) {
                var obj = entry.getValue().getAsJsonObject();
                if (!obj.has("gameDir") || !obj.get("gameDir").isJsonPrimitive()) continue;
                try {
                    Path dir = Path.of(obj.get("gameDir").getAsString());
                    if (dir.isAbsolute() && !(WIN && dir.toString().startsWith("\\\\"))) sources.add(dir);
                } catch (InvalidPathException ignored) { /* unrelated launcher profile */ }
            }
        }
        return sources.stream().filter(dir -> Files.isDirectory(dir.resolve("mods"))).toList();
    }

    boolean ready() throws IOException {
        if (prism()) return true;
        Path version = root.resolve("versions/" + LOADER + "/" + LOADER + ".json");
        if (!Files.exists(version)) return false;
        var json = parse(Files.newInputStream(version), 4 << 20);
        return LOADER.equals(json.get("id").getAsString()) && MC.equals(json.get("inheritsFrom").getAsString());
    }

    static boolean running() {
        try (var all = ProcessHandle.allProcesses()) {
            return all.filter(p -> p.pid() != ProcessHandle.current().pid()).map(ProcessHandle::info)
                    .anyMatch(info -> {
                        String cmd = info.command().orElse("").replace('\\','/').toLowerCase(Locale.ROOT);
                        return cmd.contains("/minecraft.app/") || cmd.endsWith("/minecraftlauncher.exe")
                                || cmd.endsWith("/minecraft-launcher") || cmd.endsWith("/prismlauncher")
                                || cmd.endsWith("/prismlauncher.exe") || Arrays.asList(info.arguments()
                                    .orElse(new String[0])).contains("--gameDir");
                    });
        }
    }

    void requireClosed() throws IOException {
        if (busy.getAsBoolean()) throw new IOException("Close Minecraft and its launcher, then try again.");
    }

    private void backup(byte[] bytes) throws IOException {
        Path folder = Files.createDirectories(instances().resolve(".profile-backups"));
        Files.write(Files.createTempFile(folder, "before-", ".json"), bytes);
    }

    void preflight(boolean consent) throws IOException {
        if (ready()) return;
        if (!consent) throw new IOException("NeoForge " + NEO + " needs installation");
        if (!Files.isRegularFile(root.resolve("versions/" + MC + "/" + MC + ".json")))
            throw new IOException("Run Minecraft Java " + MC + " once in the official launcher first.");
    }

    void ensureLoader(Path stage, boolean consent, Consumer<String> status) throws IOException, InterruptedException {
        if (ready()) return;
        preflight(consent);
        status.accept("Preparing NeoForge " + NEO + " …");
        Path installer = stage.resolve("installer.jar");
        write(web(URI.create("https://maven.neoforged.net/releases/net/neoforged/neoforge/" + NEO +
                "/" + LOADER + "-installer.jar")), installer, 32 * MIB);
        if (!INSTALLER_HASH.equals(sha(installer, "SHA-256"))) throw new IOException("NeoForge checksum mismatch");
        requireClosed();
        backup(Files.readAllBytes(profiles));
        Path log = instances().resolve("neoforge-install.log");
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", WIN ? "java.exe" : "java").toString(),
                "-jar", installer.toString(), "--install-client", root.toString())
                .directory(stage.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (p.waitFor() != 0 || !ready()) throw new IOException("NeoForge installation failed. See " + log);
    }

    void prismConfig(Path dir, String title) throws IOException { prismConfig(dir, title, null); }
    void prismConfig(Path dir, String title, Instances.Installed source) throws IOException {
        var components = List.of(Map.of("uid","net.minecraft","version",MC,"important",true),
                Map.of("uid","net.neoforged","version",NEO,"important",true));
        Files.writeString(dir.resolve("mmc-pack.json"), JSON.toJson(Map.of("formatVersion",1,"components",components)));
        Files.writeString(dir.resolve("instance.cfg"), "[General]\nInstanceType=OneSix\nname=" + title +
                "\n" + ProfileMemory.prism(source, limit(dir.resolve(".minecraft"))));
    }

    // Only migrate the old generated name when the receipt still matches it exactly.
    private String priorName(Path game, String id) throws IOException {
        if (!id.matches("Exilecraft-[0-9a-f]{12}")) return null;
        Path receipt = game.getParent().resolve(Instances.RECEIPT);
        if (!Files.isRegularFile(receipt,LinkOption.NOFOLLOW_LINKS)) return null;
        var data = parse(Files.newInputStream(receipt),65536);
        String hash = data.get("sha256").getAsString(), old = data.get("title").getAsString();
        return hash.matches("[0-9a-f]{64}") && id.equals("Exilecraft-"+hash.substring(0,12))
                && old.endsWith("  ·  " + hash.substring(0,8))
                ? old : null;
    }

    enum Registration {
        MANAGED(""), NO_REPORT("Settings applied, report unavailable"), CUSTOM("Custom Java settings kept"), LEGACY("This version uses Standard memory"),
        UNDETECTED("RAM unavailable, previous settings kept");
        final String notice;
        Registration(String notice) { this.notice = notice; }
    }

    Registration register(Path game, String id, String title) throws IOException {
        return register(game, id, title, null);
    }

    Registration register(Path game, String id, String title, Instances.Installed source) throws IOException {
        var hardware=Optimization.Machine.detect();
        var preset = limit(game,hardware);
        if (memory.unknown() && heapGiB==0) return registerSettings(game,id,title,source,preset);
        if (MemoryMode.supports(game,TUNING) && MemoryMode.supports(game,ClientFeatures.SUPPORT)) {
            requireClosed();
            var plan=new ClientFeatures.Plan(memory,hardware,options);
            Path receipt=game.resolveSibling(".exilecraft-optimizations.json");
            // Invalidate a previous measurement before attempting a new profile.
            MemoryMode.write(receipt,JSON.toJson(plan.manifest(preset,false)));
            var outcome=ClientFeatures.catalog().configure(this,game,plan,
                    ()->registerSettings(game,id,title,source,preset));
            if(outcome==Registration.MANAGED) {
                try { MemoryMode.write(receipt,JSON.toJson(plan.manifest(preset,true,game))); }
                catch(IOException unavailable) { return Registration.NO_REPORT; }
            }
            return outcome;
        }
        return CompactMod.pinned().configure(this,game,preset.mode()==MemoryMode.COMPACT,
                ()->registerSettings(game,id,title,source,preset));
    }

    private Registration registerSettings(Path game, String id, String title, Instances.Installed source,
                                          HeapLimit preset) throws IOException {
        boolean unknown = memory.unknown() && heapGiB==0;
        var outcome = preset.mode() == memory.effective() ? Registration.MANAGED : Registration.LEGACY;
        if (prism()) {
            String prior = priorName(game,id);
            Path cfg = game.getParent().resolve("instance.cfg");
            if (!Files.isRegularFile(cfg,LinkOption.NOFOLLOW_LINKS)) return Registration.CUSTOM;
            String before = Files.readString(cfg);
            String updated = unknown ? before : preset.updatePrism(before);
            if (unknown) outcome = Registration.UNDETECTED;
            else if (!preset.matchesPrism(updated)) outcome = Registration.CUSTOM;
            if (prior != null) updated = updated.replaceFirst("(?m)^name=" + java.util.regex.Pattern.quote(prior) + "$",
                    java.util.regex.Matcher.quoteReplacement("name=" + title));
            if (updated.equals(before)) return outcome;
            requireClosed();
            Path tmp = Files.createTempFile(cfg.getParent(),"exile-", ".tmp");
            try {
                Files.writeString(tmp,updated);
                Path copies = Files.createDirectories(instances().resolve(".profile-backups"));
                Files.writeString(Files.createTempFile(copies, "before-", ".cfg"), before);
                if (!before.equals(Files.readString(cfg))) throw new IOException("Prism settings changed. Retry.");
                Files.move(tmp,cfg,ATOMIC_MOVE,REPLACE_EXISTING);
            } finally { Files.deleteIfExists(tmp); }
            return outcome;
        }
        byte[] before = Files.readAllBytes(profiles);
        var data = parse(new ByteArrayInputStream(before), 16 << 20);
        var entries = data.getAsJsonObject("profiles");
        if (entries == null) throw new IOException("Missing launcher profiles");
        if (entries.has(id)) {
            var old = entries.getAsJsonObject(id);
            if (!old.has("gameDir") || !game.toString().equals(old.get("gameDir").getAsString()) ||
                    !LOADER.equals(old.get("lastVersionId").getAsString()))
                throw new IOException("Existing profile conflicts with " + id);
            String prior = priorName(game,id);
            boolean rename = prior != null && old.has("name") && prior.equals(old.get("name").getAsString());
            String flags = old.has("javaArgs") && old.get("javaArgs").isJsonPrimitive() ? old.get("javaArgs").getAsString() : "";
            if (unknown) outcome = Registration.UNDETECTED;
            else if (!HeapLimit.generated(flags)) outcome = Registration.CUSTOM;
            boolean change = !unknown && HeapLimit.generated(flags) && !preset.official().equals(flags);
            if (!rename && !change) return outcome;
            if (rename) old.addProperty("name", title);
            if (change) old.addProperty("javaArgs", preset.official());
        } else {
            var flags = ProfileMemory.official(entries, source, preset);
            if (!HeapLimit.generated(flags)) outcome = Registration.CUSTOM;
            entries.add(id, JSON.toJsonTree(Map.of("type","custom","name",title,"created",Instant.now().toString(),
                    "lastVersionId",LOADER,"gameDir",game.toString(),"icon","Furnace","javaArgs",flags)));
        }
        saveProfiles(before, data);
        return outcome;
    }

    /** Remove only an unmodified launcher-owned entry. Prism discovers instances by directory. */
    boolean unregister(Instances.Installed item) throws IOException {
        if (prism()) return true;
        byte[] before = Files.readAllBytes(profiles);
        var data = parse(new ByteArrayInputStream(before), 16 << 20);
        var entries = data.getAsJsonObject("profiles");
        if (entries == null) return false;
        for (var entry : entries.entrySet()) {
            if (item.id().equals(entry.getKey())) continue;
            var other = entry.getValue().getAsJsonObject();
            if (other.has("gameDir") && Path.of(other.get("gameDir").getAsString()).normalize().equals(item.game())) return false;
        }
        if (!entries.has(item.id())) return true;
        var old = entries.getAsJsonObject(item.id());
        if (!Set.of("type","name","created","lastUsed","lastVersionId","gameDir","icon","javaArgs").containsAll(old.keySet())
                || !item.game().toString().equals(old.get("gameDir").getAsString())
                || !LOADER.equals(old.get("lastVersionId").getAsString())
                || !"custom".equals(old.get("type").getAsString()) || !"Furnace".equals(old.get("icon").getAsString())
                || !memory.generated(old.get("javaArgs").getAsString())) return false;
        String name = old.get("name").getAsString();
        if (!name.equals(item.title()) && !name.equals(priorName(item.game(), item.id()))) return false;
        entries.remove(item.id());
        saveProfiles(before, data);
        return true;
    }

    private void saveProfiles(byte[] before, JsonObject data) throws IOException {
        requireClosed();
        Path temp = Files.createTempFile(root, "exile-", ".tmp");
        try {
            Files.writeString(temp, JSON.toJson(data));
            backup(before);
            if (!Arrays.equals(before, Files.readAllBytes(profiles))) throw new IOException("Profiles changed. Retry.");
            Files.move(temp, profiles, ATOMIC_MOVE, REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    List<String> command(String id) {
        if (prism()) {
            List<String> cmd = new ArrayList<>();
            if (MAC) cmd.addAll(List.of("open", "-a",
                    Files.isDirectory(Path.of("/Applications/PrismLauncher.app")) ? "PrismLauncher" : "Prism Launcher", "--args"));
            else if (root.startsWith(HOME.resolve(".var/app"))) cmd.addAll(List.of("flatpak", "run", "org.prismlauncher.PrismLauncher"));
            else if (WIN) {
                Path local = Path.of(System.getenv().getOrDefault("LOCALAPPDATA", HOME.resolve("AppData/Local").toString()));
                cmd.add(List.of(root, local.resolve("Programs/PrismLauncher"), Path.of("C:/Program Files/PrismLauncher"))
                        .stream().map(p -> p.resolve("prismlauncher.exe")).filter(Files::isRegularFile)
                        .findFirst().map(Path::toString).orElse("prismlauncher.exe"));
            } else cmd.add("prismlauncher");
            cmd.addAll(List.of("--dir", root.toString(), "--launch", id));
            return cmd;
        }
        if (MAC) return List.of("open", "-a", "Minecraft");
        if (WIN) {
            for (String folder : List.of("ProgramFiles(x86)", "ProgramFiles")) {
                if (System.getenv(folder) == null) continue;
                Path exe = Path.of(System.getenv(folder), "Minecraft Launcher", "MinecraftLauncher.exe");
                if (Files.isRegularFile(exe) && !profiles.getFileName().toString().contains("store"))
                    return List.of(exe.toString());
            }
            return List.of("explorer.exe", "shell:AppsFolder\\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft");
        }
        return List.of("minecraft-launcher");
    }
}
