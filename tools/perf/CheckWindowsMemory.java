package com.cybersicilian.exile_core.client.perf;

import com.sun.jna.*;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import java.util.HashMap;

/** Synthetic x64 layout and per-process filtering. No native Windows calls. */
final class CheckWindowsMemory implements WindowsMemory.Kernel, WindowsMemory.Pdh {
    public Pointer GetCurrentProcess() { return Pointer.createConstant(-1); }
    public int K32GetProcessMemoryInfo(Pointer process, Pointer data, int bytes) {
        assert bytes == 80 && data.getInt(0)==80;
        data.setInt(4,-1);
        data.setLong(8,6_000_000_001L);
        data.setLong(16,5_000_000_000L);
        data.setLong(72,7_000_000_000L);
        return 1;
    }
    public int K32GetPerformanceInfo(Pointer info, int bytes) {
        assert bytes==104;
        info.setLong(8,3_000_000);
        info.setLong(16,4_000_000);
        info.setLong(40,40_000);
        info.setLong(80,4096);
        return 1;
    }
    public int PdhOpenQueryW(WString path, long user, PointerByReference query) {
        query.setValue(Pointer.createConstant(1));
        return 0;
    }
    public int PdhAddEnglishCounterW(Pointer query,WString path,long user,PointerByReference counter) {
        counter.setValue(Pointer.createConstant(path.toString().contains("Dedicated") ? 2 : 3));
        return 0;
    }
    public int PdhCollectQueryData(Pointer query) { return 0; }
    public int PdhCloseQuery(Pointer query) { return 0; }
    public int PdhGetFormattedCounterValue(Pointer counter,int format,Pointer type,Pointer value) {
        value.setInt(0,0);
        value.setLong(8,32);
        return 0;
    }
    public int PdhGetFormattedCounterArrayW(Pointer counter, int format, IntByReference bytes,
                                             IntByReference count, Pointer items) {
        if (Pointer.nativeValue(counter)==3) return 1;
        if (items==null) {
            bytes.setValue(1024);
            return 0x800007d2;
        }
        count.setValue(4);
        for (int i=0; i<4; i++) {
            Pointer name = items.share(128+200*i);
            name.setWideString(0,"pid_"+ProcessHandle.current().pid()+(i==2 ? "0" : "")+"_luid_"+i);
            items.setPointer(i*24,name);
            items.setInt(i*24+8,i==3 ? 2 : 0);
            items.setLong(i*24+16,100+i);
        }
        return 0;
    }
    static void run() {
        var mock = new CheckWindowsMemory();
        var fields = new HashMap<String,Object>();
        try (var win = new WindowsMemory(mock,mock)) { win.sample(fields); }
        assert fields.get("workingSetBytes").equals(5_000_000_000L);
        assert fields.get("pageFaults").equals(4294967295L);
        assert fields.get("peakWorkingSetBytes").equals(6_000_000_001L);
        assert fields.get("commitLimitBytes").equals(4_000_000L * 4096);
        assert fields.get("pagesInputPerSec").equals(32L);
        assert fields.get("gpuDedicatedBytes").equals(201L);
        assert !fields.containsKey("gpuSharedBytes");
        fields.clear();
        try (var win = new WindowsMemory(mock,null)) { win.sample(fields); }
        assert fields.containsKey("workingSetBytes") && !fields.containsKey("gpuDedicatedBytes");
        System.out.println("PASS simulated Win64 process, paging and optional per-PID GPU readings");
    }
}
