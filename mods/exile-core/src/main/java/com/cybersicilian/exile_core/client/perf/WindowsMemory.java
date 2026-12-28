package com.cybersicilian.exile_core.client.perf;

import com.sun.jna.*;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import java.util.Map;

/** Windows x64 only. Use the JNA already shipped by Minecraft. No WMI processes or admin rights. */
final class WindowsMemory implements AutoCloseable {
    interface Kernel extends StdCallLibrary {
        int K32GetProcessMemoryInfo(Pointer process, Pointer counters, int bytes);
        Pointer GetCurrentProcess();
        int K32GetPerformanceInfo(Pointer info, int bytes);
    }
    interface Pdh extends StdCallLibrary {
        int PdhOpenQueryW(WString path, long user, PointerByReference query);
        int PdhAddEnglishCounterW(Pointer query, WString path, long user, PointerByReference counter);
        int PdhCollectQueryData(Pointer query);
        int PdhGetFormattedCounterValue(Pointer counter, int format, Pointer type, Pointer value);
        int PdhGetFormattedCounterArrayW(Pointer counter, int format, IntByReference bytes,
                                        IntByReference count, Pointer items);
        int PdhCloseQuery(Pointer query);
    }

    private final Kernel kernel;
    // PROCESS_MEMORY_COUNTERS_EX and PERFORMANCE_INFORMATION, including natural alignment.
    private final Memory process = new Memory(80), system = new Memory(104);
    private final String pid = "pid_" + ProcessHandle.current().pid() + "_";
    private Pdh pdh;
    private Pointer query, pages, dedicated, shared;

    WindowsMemory() {
        this(Native.load("kernel32",Kernel.class), counters());
    }

    private static Pdh counters() {
        try { return Native.load("pdh",Pdh.class); }
        catch (LinkageError | RuntimeException unavailable) { return null; }
    }

    WindowsMemory(Kernel kernel, Pdh pdh) {
        this.kernel = kernel;
        this.pdh = pdh;
        if (pdh == null) return;
        try {
            var handle = new PointerByReference();
            if (pdh.PdhOpenQueryW(null,0,handle) != 0) return;
            query = handle.getValue();
            pages = counter("\\Memory\\Pages Input/sec");
            dedicated = counter("\\GPU Process Memory(*)\\Dedicated Usage");
            shared = counter("\\GPU Process Memory(*)\\Shared Usage");
        } catch (LinkageError | RuntimeException unavailable) { close(); }
    }

    private Pointer counter(String path) {
        var handle = new PointerByReference();
        return pdh.PdhAddEnglishCounterW(query,new WString(path),0,handle) == 0 ? handle.getValue() : null;
    }

    void sample(Map<String,Object> fields) {
        process.setInt(0,80);
        if (kernel.K32GetProcessMemoryInfo(kernel.GetCurrentProcess(),process,80) != 0) {
            fields.put("pageFaults",Integer.toUnsignedLong(process.getInt(4)));
            fields.put("peakWorkingSetBytes",process.getLong(8));
            fields.put("workingSetBytes",process.getLong(16));
            fields.put("privateBytes",process.getLong(72));
        }
        if (kernel.K32GetPerformanceInfo(system,104) != 0) {
            long size = system.getLong(80);
            fields.put("commitBytes",size * system.getLong(8));
            fields.put("commitLimitBytes",size * system.getLong(16));
            fields.put("availableBytes",size * system.getLong(40));
        }
        if (query != null && pdh.PdhCollectQueryData(query) == 0) {
            if (pages != null) try (var value = new Memory(16)) {
                if (pdh.PdhGetFormattedCounterValue(pages,0x400,null,value)==0
                        && (value.getInt(0)==0 || value.getInt(0)==1))
                    fields.put("pagesInputPerSec",value.getLong(8));
            }
            read(fields,"gpuDedicatedBytes",dedicated);
            read(fields,"gpuSharedBytes",shared);
        }
    }

    // PDH_FMT_COUNTERVALUE_ITEM_W on x64: pointer, status, padding, LARGE value.
    private void read(Map<String,Object> fields,String key,Pointer handle) {
        if (handle == null) return;
        var bytes = new IntByReference();
        var count = new IntByReference();
        int format = 0x400; // PDH_FMT_LARGE
        if (pdh.PdhGetFormattedCounterArrayW(handle,format,bytes,count,null) != 0x800007d2
                || bytes.getValue() <= 0 || bytes.getValue() > 1_048_576) return;
        try (var data = new Memory(bytes.getValue())) {
            if (pdh.PdhGetFormattedCounterArrayW(handle,format,bytes,count,data) != 0
                    || count.getValue() > data.size()/24) return;
            long sum = 0;
            boolean found = false;
            for (int i=0; i<count.getValue(); i++) {
                long at = i*24L;
                int status = data.getInt(at+8);
                if (status != 0 && status != 1) continue;
                var name = data.getPointer(at);
                if (name == null || !name.getWideString(0).startsWith(pid)) continue;
                sum += data.getLong(at+16);
                found = true;
            }
            if (found) fields.put(key,sum);
        }
    }

    public void close() {
        if (query != null) {
            try { pdh.PdhCloseQuery(query); }
            catch (RuntimeException | LinkageError ignored) {}
            query = null;
        }
    }
}
