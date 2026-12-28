package exile;

import com.cybersicilian.exile_earlywindow.GameStart;
import com.cybersicilian.exile_core.client.perf.PlayRequest;
import java.awt.*;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import static exile.Instances.*;
import static exile.Theme.*;

public final class Launcher {
    private final JComboBox<String> channels = new JComboBox<>(new String[]{"Local / URL","Stable","Beta","Nightly"});
    private final JButton mark = button("Mark good",false), revert = button("Roll back",false);
    private Installed knownGood;
    private final JButton account = button("Sign in with Microsoft",false);
    private final JLabel access = label("",SMALL,PALE);
    private static Path deliveryConfig = Target.HOME.resolve(".exilecraft/delivery.json");
    private Delivery remote;
    private boolean signingIn;
    private final JComboBox<Target> targets = new JComboBox<>();
    private final JComboBox<Installed> builds = new JComboBox<>();
    private final JTextField source = new JTextField();
    private final JButton update = button("Install Exilecraft", true), play = button("Play", true);
    private final JButton check = symbol("↻","Check for pack updates"), pick = button("Release…", false);
    private final JButton locate = button("Locate…", false), folder = button("Files", false);
    private final JCheckBox carry = new JCheckBox("Copy worlds and settings", true);
    private final JButton old = button("Import saves…", false), reports = button("Diagnostics", false);
    private final JLabel fresh = label("New instance   ·   No saves selected", BASE, QUIET);
    private final JLabel status = label(" ", BASE, TEXT), available = label(" ", BASE.deriveFont(Font.BOLD,21f), TEXT);
    private final JLabel version = label("Minecraft " + Target.MC + "  ·  NeoForge " + Target.NEO, SMALL, GOLD);
    private final JComboBox<MemoryMode> memory = new JComboBox<>(MemoryMode.values());
    private HeapSlider heap;
    private Optimization.Options options;
    private final JButton tune = button("Optimizations…",false);
    final JPanel pane = new Landscape();
    private final JProgressBar progress = new JProgressBar();
    private final List<JComponent> controls = List.of(targets, builds, memory, tune, source, update, play, check, pick, locate, folder, carry, old, channels, mark, revert, reports);
    private final Reports diagnostics;
    private Release release;
    private Path custom;
    private boolean busy;
    private GameStart pending;
    private record Opened(String message, GameStart start) {}
    private String operation = "launcher";

    private void layout() {
        JPanel panel = Theme.frame();
        pane.add(panel, BorderLayout.SOUTH);
        combo(memory);
        var pref = SETTINGS.resolveSibling("memory");
        memory.setSelectedItem(MemoryMode.read(pref));
        int memoryWidth = memory.getFontMetrics(memory.getFont()).stringWidth(MemoryMode.AUTO.display(8192)) + 64;
        memory.setPreferredSize(new Dimension(memoryWidth,34));
        memory.getAccessibleContext().setAccessibleName("Computer memory profile");
        memory.setToolTipText("Select a rendering profile. The RAM slider sets the Java heap separately.");
        heap=new HeapSlider(pref.resolveSibling("heap-gib"),mode(),MemoryMode.systemMiB(),this::message);
        var tuning=pref.resolveSibling("optimizations");
        options=Optimization.Options.read(tuning);
        if(!Optimization.Options.valid(tuning)) tune.setText("⚠ Optimizations…");
        tune.setToolTipText("Automatic hardware choices and individual overrides for the next launch");
        tune.addActionListener(e->{
            if (pending!=null) { keepOpen(); sync(); }
            OptimizationPanel.open(pane,mode(),options,tuning,next->{
                options=next;
                message("Optimizations saved · applies on next supported launch");
            });
        });
        memory.addActionListener(e -> {
            var choice=mode();
            heap.profile(choice);
            try {
                choice.save(pref);
                message("Java heap "+new HeapLimit(choice,heap.selection()).size()+" GiB · applies on next launch");
            } catch (IOException error) { message("Could not save memory preference."); }
        });
        var user = row(label("Memory",SMALL,GOLD),memory,access,account);
        user.setBorder(new EmptyBorder(16,0,0,0));

        account.addActionListener(e -> authenticate());
        JPanel caption = new JPanel(new BorderLayout(0,3));
        caption.setOpaque(false);
        caption.add(version,BorderLayout.SOUTH);
        caption.add(available,BorderLayout.CENTER);
        available.setPreferredSize(new Dimension(320,32));
        combo(channels);
        channels.setPreferredSize(new Dimension(126,36));
        channels.getAccessibleContext().setAccessibleName("Release channel");
        combo(targets);
        combo(builds);
        targets.getAccessibleContext().setAccessibleName("Launcher");
        builds.getAccessibleContext().setAccessibleName("Installed versions");
        carry.setOpaque(false);
        var actions = band(caption,row(channels,pick,check,update,play));
        if (PlayReports.TRIAL) {
            var notice = new JPanel(new BorderLayout(0,5));
            notice.setOpaque(false);
            notice.add(actions, BorderLayout.CENTER);
            var disclosure = new JPanel(new GridLayout(2,1));
            disclosure.setOpaque(false);
            disclosure.add(label("Playtest · Startup memory, exits and out-of-memory signals go to Exilecraft admins even if joining fails.", SMALL,GOLD));
            disclosure.add(label("In game, share GPU, paging, frames and cache activity for up to 30 min. No raw logs. /stopperf stops sharing.", SMALL,TEXT));
            notice.add(disclosure, BorderLayout.SOUTH);
            panel.add(notice,BorderLayout.NORTH);
        } else panel.add(actions,BorderLayout.NORTH);
        var selection = new JPanel(new BorderLayout(22,0));
        selection.setOpaque(false);
        selection.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1,0,1,0,DIM),
                new EmptyBorder(12,0,13,0)));
        var launcher = field("GAME LAUNCHER",band(targets,locate));
        launcher.setPreferredSize(new Dimension(310,launcher.getPreferredSize().height));
        selection.add(launcher,BorderLayout.WEST);
        var versions = new JPanel(new BorderLayout());
        versions.setOpaque(false);
        fresh.setBorder(new EmptyBorder(0,0,0,0));
        versions.add(fresh,BorderLayout.WEST);
        versions.add(builds,BorderLayout.CENTER);
        selection.add(field("INSTANCE",band(versions,row(folder,old))));
        var settings=new JPanel(new BorderLayout(0,9));
        settings.setOpaque(false);
        settings.add(selection,BorderLayout.CENTER);
        settings.add(band(heap,tune),BorderLayout.SOUTH);
        panel.add(settings,BorderLayout.CENTER);
        var foot = new JPanel(new BorderLayout(0,6));
        foot.setOpaque(false);
        progress.setBorderPainted(false);
        progress.setPreferredSize(new Dimension(1,3));
        status.setPreferredSize(new Dimension(265,24));
        foot.add(progress,BorderLayout.NORTH);
        var state=new JPanel(new BorderLayout(9,0));
        state.setOpaque(false);
        state.add(label("◆",SMALL,GOLD),BorderLayout.WEST);
        state.add(status,BorderLayout.CENTER);
        foot.add(band(state,row(carry,mark,revert,reports)),BorderLayout.CENTER);
        var history=button("Changelog",false);
        history.addActionListener(e->Changes.open(pane));
        history.setToolTipText("View release notes and launcher update status");
        var info=row(label("Launcher  "+Changes.data.version(),SMALL,TEXT),history);
        reports.setToolTipText("Diagnostic reports and privacy");
        info.setBorder(new EmptyBorder(16,0,0,0));

        pane.add(band(user,info),BorderLayout.NORTH);
        panel.add(foot,BorderLayout.SOUTH);
        reports.addActionListener(e -> {
            if (PlayReports.choose(pane, selected(), diagnostics)) launch(true);
        });
        diagnostics.start(text -> SwingUtilities.invokeLater(() -> reports.setText(text.equals("Logs · Offline") ? "Diagnostics" : text)));
    }

    private static JPanel field(String name,JComponent control) {
        var field=new JPanel(new BorderLayout(0,6));
        field.setOpaque(false);
        field.add(label(name,SMALL,GOLD),BorderLayout.NORTH);
        field.add(control,BorderLayout.CENTER);
        control.setPreferredSize(new Dimension(280,36));
        return field;
    }

    private Delivery remote() throws IOException {
        if (remote!=null) return remote;
        if (!Files.isRegularFile(deliveryConfig))
            throw new IOException("Private delivery needs " + deliveryConfig + "\nUse Local / URL for the bundled pack.");
        if (remote==null) remote=new Delivery(deliveryConfig);
        return remote;
    }
    private void authenticate() {
        if (signingIn) { if (remote!=null) remote.login.cancel(); return; }
        if (busy) return;
        operation="authentication";
        try {
            var login=remote().login;
            if (login.signedIn()) {
                release=null;
                run(() -> { login.logout(); return true; }, ok -> message("Signed out of Exilecraft."));
                return;
            }
            signingIn=true;
            message("Complete Microsoft sign-in in your browser.");
            run(() -> { login.signIn(uri -> Desktop.getDesktop().browse(uri)); return true; }, ok -> {
                signingIn=false;
                if (channels.getSelectedIndex()==0) channels.setSelectedIndex(1);
                else check();
            });
        } catch (Exception e) { signingIn=false; error(e); }
    }

    private void channelDialog() {
        var content = new JPanel(new BorderLayout(8,12));
        content.add(new JLabel("Private HTTPS release URL or a local release.json or .mrpack"), BorderLayout.NORTH);
        content.add(source,BorderLayout.CENTER);
        JButton browse = button("Browse…", false);
        browse.addActionListener(e -> {
            Path file = choose(false);
            if (file != null) source.setText(file.toString());
        });
        content.add(browse,BorderLayout.EAST);
        String initial = source.getText();
        if (JOptionPane.showConfirmDialog(pane,content,"Release source",JOptionPane.OK_CANCEL_OPTION)
                == JOptionPane.OK_OPTION) {
            if (channels.getSelectedIndex()!=0) channels.setSelectedIndex(0);
            else check();
        }
        else source.setText(initial);
    }

    private static final Path SETTINGS = Target.HOME.resolve(".exilecraft/launcher.json");

    static String preferences(List<Target> found, String fallback) {
        if (!Files.isRegularFile(SETTINGS)) return fallback;
        try {
            var data = Release.parse(Files.newInputStream(SETTINGS), 65536);
            Target preferred = Target.at(Path.of(data.get("root").getAsString()));
            found.remove(preferred);
            found.addFirst(preferred);
            String value = data.get("source").getAsString();
            if (!value.isBlank() && (value.startsWith("https://") || Files.isRegularFile(Path.of(value))))
                return value;
        } catch (IOException | RuntimeException ignored) { /* stale settings */ }
        return fallback;
    }

    private void remember(Target target, String value) {
        try {
            if (value.startsWith("https://")) {
                URI uri = URI.create(value);
                if (uri.getRawQuery() != null || uri.getRawFragment() != null) value = "";
            } else if (!value.isBlank()) value = Path.of(value).toAbsolutePath().toString();
            Path folder = Files.createDirectories(SETTINGS.getParent());
            Path temp = Files.createTempFile(folder, "config-", ".tmp");
            Files.writeString(temp, Release.JSON.toJson(java.util.Map.of("root", target.root().toString(), "source", value)));
            Files.move(temp, SETTINGS, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { message("Installed. Could not save preferences."); }
    }

    private boolean bundled() { return remote!=null && remote.shared(); }

    Launcher(List<Target> found, String channel, Reports diagnostics, Delivery embedded, boolean explicitSource) {
        remote=embedded;
        this.diagnostics = diagnostics;
        layout();
        for (var target : found) targets.addItem(target);
        targets.setPrototypeDisplayValue(new Target(Path.of("Minecraft data folder"), null));
        builds.setPrototypeDisplayValue(new Installed(Path.of("."), "Exilecraft release", ""));
        source.setColumns(24);
        int initial = bundled() ? 1+Delivery.CHANNELS.indexOf(remote.initialChannel) :
                Files.isRegularFile(deliveryConfig) ? 1 : 0;
        if (initial>0 && Files.isRegularFile(SETTINGS.resolveSibling("channel"))) {
            try {
                int saved = Integer.parseInt(Files.readString(SETTINGS.resolveSibling("channel")));
                if ((saved>0 || saved==0 && !channel.isBlank()) && saved<channels.getItemCount()) initial=saved;
            } catch (IOException | NumberFormatException ignored) { }
        }
        if (explicitSource) initial=0;
        channels.setSelectedIndex(initial);
        source.setText(channel);
        source.setCaretPosition(0);
        source.setToolTipText("Trusted release.json file or HTTPS URL, or local .mrpack");
        update.setToolTipText("Install in a new instance. Earlier versions stay available.");
        locate.addActionListener(e -> {
            Path dir = choose(true);
            if (dir != null) run(() -> Target.at(dir), t -> {
                targets.addItem(t);
                targets.setSelectedItem(t);
            });
        });
        targets.addActionListener(e -> refresh());
        builds.addActionListener(e -> { custom = null; sync(); });
        carry.addActionListener(e -> sync());
        old.addActionListener(e -> {
            Path path = choose(true);
            if (path != null) { custom = path; carry.setSelected(true); sync(); message(path.toString()); }
        });
        pick.addActionListener(e -> channelDialog());
        check.addActionListener(e -> { if (channels.getSelectedIndex()==0 && source.getText().isBlank()) channelDialog(); else check(); });
        channels.addActionListener(e -> {
            if (channels.getSelectedIndex()==0 && source.getText().isBlank()) {
                release = null;
                sync();
                message("Choose a local archive or private release URL.");
            } else check();
        });
        mark.setToolTipText("Confirm this release worked in a world and retain it as the rollback target.");
        mark.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(pane,"Have you played this version successfully?\nSet it as your rollback target?",
                    "Known-good version",JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            try { markGood(target(),selected()); knownGood=selected(); sync(); message("Rollback target recorded."); }
            catch (IOException error) { error(error); }
        });
        revert.addActionListener(e -> {
            try {
                var good = rollback(target());
                builds.setSelectedItem(good);
                message("Restored the earlier instance with its own saves.");
            } catch (IOException error) { error(error); }
        });
        update.addActionListener(e -> installRelease());
        play.addActionListener(e -> {
            if (pending != null) {
                keepOpen();
                message("Exilecraft will stay open.");
                sync();
                return;
            }
            Installed item = selected();
            if (!item.archived()) { launch(false); return; }
            operation = "restore";
            Target t = target();
            run(() -> Offload.restore(t, item, this::message), restored -> {
                refresh();
                builds.setSelectedItem(restored);
                message("Restored " + restored.title() + " with its own saves.");
            });
        });
        folder.addActionListener(e -> {
            Path game = selected().game();
            run(() -> { Desktop.getDesktop().open(game.toFile()); return true; }, ok -> message(game.toString()));
        });
        refresh();
        if (initial!=0 && bundled()) check();
        else if (initial!=0) message("Sign in with Microsoft for private releases.");
        else if (!channel.isBlank()) check();
    }

    private MemoryMode mode() { return (MemoryMode) memory.getSelectedItem(); }
    private Target target() {
        var t=(Target) targets.getSelectedItem();
        return t==null ? null : t.withMemory(mode()).withHeap(heap.selection()).withOptions(options);
    }
    private Installed selected() { return (Installed) builds.getSelectedItem(); }
    private Path origin() { return custom != null ? custom : selected() == null || selected().archived() ? null : selected().game(); }
    private void refresh() {
        custom = null;
        builds.removeAllItems();
        try {
            if (target() != null) for (var item : list(target())) builds.addItem(item);
            knownGood = target()==null ? null : pointed(target(),GOOD,listOrEmpty());
            if (target()!=null) {
                var active = pointed(target(),ACTIVE,listOrEmpty());
                if (active!=null) builds.setSelectedItem(active);
            }
            // Already-current players may open Minecraft directly after checking releases.
            var current = selected();
            var owner = target();
            if (current != null && owner != null)
                Thread.startVirtualThread(() -> ServerList.invite(owner, current.game()));
            diagnostics.watch(listOrEmpty());
            if (owner != null) for (var item : Offload.archived(owner)) builds.addItem(item);
            message(target() == null ? "Open Minecraft or Prism once, then locate its data folder." :
                    selected() == null ? "Choose the group's release to install." : "Ready");
        } catch (Exception e) { error(e); }
        sync();
    }
    private List<Installed> listOrEmpty() {
        return java.util.stream.IntStream.range(0, builds.getItemCount()).mapToObj(builds::getItemAt).toList();
    }
    private void sync() {
        for (var control : controls) control.setEnabled(!busy);
        heap.slider.setEnabled(!busy);
        heap.reset.setEnabled(!busy);
        boolean authenticated = remote!=null && !bundled() && remote.login.signedIn();
        account.setVisible(!bundled() && Files.isRegularFile(deliveryConfig));
        access.setVisible(!bundled());
        account.setEnabled(!bundled() && (!busy || signingIn) && Files.isRegularFile(deliveryConfig));
        account.setToolTipText(Files.isRegularFile(deliveryConfig) ? "Microsoft personal accounts" : "No private server configured");
        account.setText(signingIn ? "Cancel sign-in" : authenticated ? "Sign out" : "Sign in with Microsoft");
        access.setText(authenticated ? (remote.login.mode.equals("minecraft") ? "Java ownership verified" : "Microsoft ID only") :
                Files.isRegularFile(deliveryConfig) ? "Private releases" : "Local preview");
        progress.setIndeterminate(busy);
        progress.setVisible(busy);
        pick.setVisible(channels.getSelectedIndex()==0);
        if (busy) return;
        boolean installed = false;
        if (release != null) for (int i = 0; i < builds.getItemCount(); i++)
            installed |= builds.getItemAt(i).hash().equals(release.sha256());
        update.setText(selected() == null ? "Install Exilecraft" : "Update");
        play.setVisible(selected() != null);
        play.putClientProperty("secondary",release!=null && !installed);
        builds.setToolTipText(selected()==null ? null : selected().toString());
        update.setVisible(!installed && (release != null || selected() == null));
        boolean compact = update.isVisible() && play.isVisible();
        available.setFont(BASE.deriveFont(Font.BOLD,compact || pick.isVisible() ? 17f : 21f));
        available.setText(release == null ? "Choose a release" :
                (compact && pick.isVisible() ? "" : "Modpack  ") + release.title());
        available.setToolTipText(release == null ? null : release.title());
        boolean archived = selected()!=null && selected().archived();
        mark.setVisible(selected()!=null && !archived);
        mark.setEnabled(selected()!=null && !selected().equals(knownGood));
        mark.setText(selected()!=null && selected().equals(knownGood) ? "Known good" : "Mark good");
        revert.setVisible(knownGood!=null && !knownGood.equals(selected()));
        revert.setToolTipText(knownGood==null ? null : knownGood.title());
        folder.setVisible(selected() != null);
        builds.setVisible(selected() != null);
        fresh.setVisible(selected() == null);
        fresh.setText(custom == null || !carry.isSelected() ? "New instance" : "Import saves");
        fresh.setToolTipText(custom==null ? null : custom.toString());
        targets.setToolTipText(target() == null ? null : target().root().toString());
        carry.setVisible(origin() != null);
        old.setToolTipText("Select a game folder to copy saves and settings from on install.");
        update.setEnabled(target() != null && release != null && !installed);
        play.setText(pending != null ? "Keep open" : archived ? "↓ Restore" : PlayReports.TRIAL ? "▶ Play & share" : target() != null && target().prism() ? "▶ Play" : "Open Minecraft");
        play.setEnabled(selected() != null);
        play.setToolTipText(pending == null ? null : "Exilecraft will close once the game starts. Click to keep it open.");
        folder.setEnabled(selected() != null);
        carry.setEnabled(origin() != null);
        carry.setText(custom == null ? "Keep saves" : "Import saves");
        carry.setToolTipText(origin() == null ? null : origin().toString());
    }

    private Path choose(boolean dir) {
        var chooser = new JFileChooser();
        chooser.setFileHidingEnabled(false);
        if (dir) chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        else chooser.setFileFilter(new FileNameExtensionFilter("Exilecraft release", "json", "mrpack"));
        return chooser.showOpenDialog(pane) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile().toPath() : null;
    }
    private void check() {
        operation = "check";
        available.setText("Checking release…");
        String value = source.getText().strip();
        release = null;
        message("Checking release …");
        int index = channels.getSelectedIndex();
        if (index!=0 && (remote==null || !remote.ready())) {
            sync();
            message(Files.isRegularFile(deliveryConfig) ? "Sign in with Microsoft for private releases." : "Private releases need delivery.json. Use Local / URL for this preview.");
            return;
        }
        run(() -> {
            if (index==0) return Release.read(value);
            return remote().check(Delivery.CHANNELS.get(index-1));
        }, result -> {
            if (bundled() || Files.isRegularFile(deliveryConfig)) try {
                Files.createDirectories(SETTINGS.getParent());
                Files.writeString(SETTINGS.resolveSibling("channel"), Integer.toString(index));
            } catch (IOException ignored) { message("Could not save channel."); }
            release = result;
            if (target() != null && listOrEmpty().stream().noneMatch(i -> i.hash().equals(result.sha256()))) {
                try {
                    if (list(target()).stream().anyMatch(i -> i.hash().equals(result.sha256()))) refresh();
                } catch (IOException ignored) { /* The channel remains usable while the target is unavailable. */ }
            }
            message(target() == null ? "Locate Minecraft or Prism to install." :
                    selected() == null ? "Ready to install" :
                    selected().hash().equals(result.sha256()) ? "Up to date" : "Pack update available");
        });
    }
    private void installRelease() {
        operation = "install";
        Target t = target();
        Path from = carry.isSelected() ? origin() : null;
        Release r = release;
        try {
            boolean needsLoader = !t.ready();
            String prompt = "Install Exilecraft " + r.title() + " in a new instance?\n" +
                    "Only install packs from a source you trust. Close Minecraft and its launcher first.\n" +
                    (from == null ? "Start with a fresh game directory." : "Copy player data from " + from) +
                    "\nOlder builds may be offloaded. Their saves stay available through Restore." +
                    (needsLoader ? "\nDownload and run the official NeoForge installer for " + t.root() + "?" : "");
            if (JOptionPane.showConfirmDialog(pane, prompt, "Install Exilecraft", JOptionPane.OK_CANCEL_OPTION)
                    != JOptionPane.OK_OPTION) return;
            run(() -> install(t, r, from, needsLoader, this::message), item -> {
                refresh();
                builds.setSelectedItem(item);
                diagnostics.event("installed", item.hash(), null);
                message("Installed " + item.title());
                remember(t, source.getText().strip());
            });
        } catch (Exception ex) { error(ex); }
    }
    private void launch(boolean record) {
        operation = "launch";
        Target target = target();
        Installed item = selected();
        run(() -> {
            if (!target.ready()) throw new IOException("Restore NeoForge " + Target.NEO + " first.");
            if (!Files.isRegularFile(item.game().resolve("mods/exile_core.jar"))) throw new IOException("Exile Core missing.");
            var result = target.register(item.game(), item.id(), item.title());
            ServerList.invite(target, item.game());
            var start = prepareStart(target,item.game(),result);
            PlayRequest.Startup observer = null;
            try {
                if (record) {
                    if (!PlayReports.supported(item)) throw new IOException("Update the game before recording.");
                    PlayRequest.arm(item.game(), item.hash(), PlayReports.flags(item, result));
                    PlayReports.open(item.game());
                } else if (PlayReports.TRIAL) observer=PlayReports.observe(item);
                else PlayReports.clear(item.game());
                var builder = new ProcessBuilder(target.command(item.id()));
                builder.environment().remove("EXILECRAFT_PLAYTEST");
                builder.environment().remove("EXILECRAFT_OBSERVER");
                Process process = builder.redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                if (process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS) && process.exitValue() != 0)
                    throw new IOException("Could not open launcher. Start it manually and select " + item.title());
                diagnostics.event("opened", item.hash(), null);
                String next = target.prism() ? "Launch requested from Prism" : "Select " + item.title() + " and press Play.";
                return new Opened(result.notice.isEmpty() ? next : result.notice + " · " + next,start);
            } catch (Exception failure) {
                if (start != null) start.close();
                if (observer!=null) observer.signal("failed");
                if (record || PlayReports.TRIAL) PlayReports.clear(item.game());
                throw failure;
            }
        }, opened -> {
            message(opened.message());
            if (opened.start() != null) monitor(opened.start(),item,target);
        });
    }

    static GameStart prepareStart(Target target,Path game,Target.Registration result) {
        if (result != Target.Registration.MANAGED || !MemoryMode.Support.inspect(game).features()
                || !target.options().enabled(Optimization.CLOSE,target.memory(),Optimization.Machine.detect())) return null;
        return GameStart.request(game);
    }

    private void keepOpen() {
        if (pending == null) return;
        var old=pending;
        pending=null;
        Thread.startVirtualThread(old::close);
    }

    static boolean canClose(boolean started, boolean working, boolean signingIn, boolean sameSelection, boolean dialog) {
        return started && !working && !signingIn && sameSelection && !dialog;
    }

    private void monitor(GameStart start, Installed item, Target owner) {
        pending=start;
        Thread.startVirtualThread(() -> {
            boolean ready;
            try (start) { ready=start.await(); }
            SwingUtilities.invokeLater(() -> {
                if (pending != start) return;
                pending=null;
                var window=SwingUtilities.getWindowAncestor(pane);
                if (window != null && window.isShowing()
                        && canClose(ready,busy,signingIn,item.equals(selected()) && owner.equals(target()),
                            java.util.Arrays.stream(window.getOwnedWindows()).anyMatch(Window::isShowing))) {
                    window.dispose();
                } else sync();
            });
        });
    }

    private void message(String text) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(()->message(text));
            return;
        }
        status.setText(text);
        status.setToolTipText(text);
    }
    private void error(Exception e) {
        diagnostics.event(operation, release == null ? "" : release.sha256(), e);
        String detail = e.getMessage() == null ? e.toString() : e.getMessage();
        message(detail);
        if (operation.equals("check") && bundled()) {
            available.setText(selected()==null ? "Release unavailable" : selected().title());
            return;
        }
        JOptionPane.showMessageDialog(pane, detail, "Exilecraft", JOptionPane.ERROR_MESSAGE);
    }
    private <T> void run(Callable<T> work, Consumer<T> done) {
        keepOpen();
        busy = true;
        sync();
        Thread.startVirtualThread(() -> {
            try {
                T result = work.call();
                SwingUtilities.invokeLater(() -> {
                    busy = false;
                    done.accept(result);
                    sync();
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> { busy = false; signingIn=false; sync(); error(e); });
            }
        });
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--detect")) {
            for (var target : Target.detect()) System.out.println(target + "  ready=" + target.ready() + "  " + list(target));
            return;
        }
        Delivery embedded=Delivery.bundled();
        if (SelfUpdate.start(embedded,args)) return;
        if (args.length>0 && args[0].equals("--version")) {
            System.out.println("Exilecraft "+Changes.data.version()+" build "+Changes.data.build()+" · "+
                    System.getProperty("exile.status",SelfUpdate.status));
            return;
        }
        if (args.length>0 && args[0].equals("--check")) {
            if (embedded==null) throw new IOException("This launcher has no bundled delivery configuration.");
            System.out.println(embedded.check(args.length>1 ? args[1] : embedded.initialChannel).title());
            return;
        }
        Path here = Path.of(Launcher.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
        Path channel = here.resolve("release.json");
        if (!Files.isRegularFile(deliveryConfig) && Files.isRegularFile(here.resolve("delivery.json")))
            deliveryConfig = here.resolve("delivery.json");
        String source = args.length > 0 ? args[0] : Files.exists(channel) ? channel.toString() : "";
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        Theme.use();
        Reports log = new Reports(SETTINGS.getParent());
        SwingUtilities.invokeLater(() -> {
            var found = Target.detect();
            String saved = preferences(found, source);
            var ui = new Launcher(found, args.length > 0 ? source : saved, log, embedded, args.length>0);
            var frame = new JFrame("Exilecraft   ·   "+Changes.data.version());
            frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            frame.addWindowListener(new java.awt.event.WindowAdapter() {
                public void windowClosing(java.awt.event.WindowEvent e) {
                    if (ui.signingIn) ui.remote.login.cancel();
                    else if (!ui.busy) { ui.keepOpen(); frame.dispose(); }
                    else ui.message("Wait for the current operation to finish.");
                }
            });
            var icon = Theme.art("launcher.png");
            frame.setIconImages(List.of(Theme.art("16.png"), Theme.art("32.png"), icon));
            // A signed update can run from a child JVM outside the native bootstrap.
            if (Taskbar.isTaskbarSupported()) {
                var taskbar = Taskbar.getTaskbar();
                if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) taskbar.setIconImage(icon);
            }
            frame.setContentPane(ui.pane);
            frame.pack();
            frame.setMinimumSize(new Dimension(890, 540));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            SelfUpdate.ready();
        });
    }
}
