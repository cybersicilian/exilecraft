package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.judge.Json;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Private transport to one save's Annal child. Both callers are workers. No hosted identity or endpoint. */
public final class AnnalWire implements SimWire {
    public static final String ID = "annal-local-v1";
    private static final int LIMIT = 64 << 20;
    private final Process child;
    private volatile boolean standaloneCompanies;

    /** Older local adapters require an economy snapshot before any economy report, even one with no towns. */
    public boolean standaloneCompanies() { return standaloneCompanies; }
    private final DataInputStream input;
    private final DataOutputStream output;

    public AnnalWire(Path program, Path folder) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(program.toString(), folder.toString());
        builder.environment().remove("EXILE_SIM_KEY");
        child = builder.redirectError(ProcessBuilder.Redirect.INHERIT).start();
        input = new DataInputStream(child.getInputStream());
        output = new DataOutputStream(child.getOutputStream());
    }

    public String token() { return ID; }

    // A failed pipe cannot recover by retrying a half-read frame. Fail this session
    // visibly so that a world waiting at spawn can return control to the player.
    private synchronized Map<?, ?> send(String method, List<Object> args) {
        try {
            byte[] bytes = Json.write(List.of(method, args)).getBytes(StandardCharsets.UTF_8);
            if (bytes.length > LIMIT) throw new IOException("oversized request");
            output.writeInt(bytes.length);
            output.write(bytes);
            output.flush();
            int size = input.readInt();
            if (size < 0 || size > LIMIT) throw new IOException("oversized reply");
            byte[] reply = new byte[size];
            input.readFully(reply);
            return (Map<?, ?>) Json.parse(new String(reply, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            child.destroy();
            throw new IllegalStateException("Annal " + method + " failed", ex);
        }
    }

    public Answer call(String method, List<Object> args) {
        Object error = send(method, args).get("error");
        return error == null ? Answer.DONE : new Answer(error.toString());
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> read(Map<?, ?> reply) {
        if (reply.containsKey("error")) throw new IllegalStateException(String.valueOf(reply.get("error")));
        return (List<Map<String, Object>>) reply.get("rows");
    }

    public List<Map<String, Object>> rows(String view) {
        List<Map<String, Object>> rows = read(send(view, List.of()));
        if (view.equals("my_worlds")) {
            standaloneCompanies = rows.stream().anyMatch(r -> Boolean.TRUE.equals(r.get("standalone_companies")));
        }
        return rows;
    }

    public Map<String, Object> towns(long checkpoint, String snapshot) {
        return read(send("towns", List.of(checkpoint, snapshot))).getFirst();
    }

    /** One dimension's building round (#3353): its towns' report in; the book's checkpoint and, per town out of sight,
     *  the steps laid for each work since it was last seen, out. */
    public Map<String, Object> building(long checkpoint, String level, String report) {
        return read(send("building", List.of(checkpoint, level, report))).getFirst();
    }

    private final java.util.concurrent.atomic.AtomicBoolean closed = new java.util.concurrent.atomic.AtomicBoolean();

    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        try {
            output.close();
            if (!child.waitFor(3, TimeUnit.SECONDS)) child.destroyForcibly();
        } catch (IOException ex) {
            child.destroyForcibly();
        } catch (InterruptedException ex) {
            child.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }
}
