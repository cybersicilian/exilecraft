import java.nio.file.Path;
import jdk.jfr.consumer.RecordingFile;

/** Stream only timing, weights and class/method names. No thread or event payloads. */
class AllocationSites {
    public static void main(String[] args) throws Exception {
        try (var recording = new RecordingFile(Path.of(args[0]))) {
            while (recording.hasMoreEvents()) {
                var event = recording.readEvent();
                if (!event.getEventType().getName().equals("jdk.ObjectAllocationSample")) continue;
                var line = new StringBuilder().append(event.getStartTime().toEpochMilli())
                        .append('\t').append(event.getLong("weight"));
                if (event.getStackTrace() != null) for (var frame : event.getStackTrace().getFrames()) {
                    var method = frame.getMethod();
                    if (method != null) line.append('\t').append(method.getType().getName()).append('#').append(method.getName());
                }
                System.out.println(line);
            }
        }
    }
}
