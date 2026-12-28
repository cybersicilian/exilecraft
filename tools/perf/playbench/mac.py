"""One passive counter source for an already identified macOS client. Never finds or starts a game."""
import ctypes as c
import time

from .telemetry import require


class MacCounters:
    def __init__(self, pid, digest):
        self.pid = pid
        self.digest = digest
        self.start_id = None
        libproc = c.CDLL("/usr/lib/libproc.dylib", use_errno=True)
        self.usage = libproc.proc_pid_rusage
        self.usage.argtypes = (c.c_int, c.c_int, c.c_void_p)
        self.sysctl = c.CDLL(None, use_errno=True).sysctlbyname
        self.sysctl.argtypes = (c.c_char_p, c.c_void_p, c.POINTER(c.c_size_t), c.c_void_p, c.c_size_t)

    def sample(self):
        # Darwin sys/resource.h rusage_info_v4 has a 16 byte UUID before the uint64 counters.
        usage = (c.c_uint64*64)()
        if self.usage(self.pid, 4, c.byref(usage)):
            raise OSError(c.get_errno(), "Could not sample process")
        # The parent can be slow to reap a child. Darwin still returns a final record with zero bytes.
        if usage[11]:  # ri_proc_exit_abstime
            raise ProcessLookupError("Observed process has exited")
        stamp = time.time_ns()
        require(self.start_id in (None, usage[10]), "PID recycled")
        self.start_id = usage[10]
        # sys/sysctl.h xsw_usage. A restricted sandbox can hide this system-wide counter.
        swap = (c.c_uint64*4)()
        size = c.c_size_t(c.sizeof(swap))
        ok = self.sysctl(b"vm.swapusage", c.byref(swap), c.byref(size), None, 0) == 0
        return dict(unixNs=stamp, pid=self.pid, build=self.digest, physicalBytes=usage[9], peakBytes=usage[30],
                    rssBytes=usage[8], pageins=usage[6], readBytes=usage[18], writtenBytes=usage[19],
                    swapBytes=swap[2] if ok and size.value >= 24 else None)
