"""Sample only child menu-memory fixtures. No game connection, launcher or active-process lookup."""
import argparse
import os
from pathlib import Path
import subprocess
import sys

from playbench.mac import MacCounters


def trial(classes, mode, index):
    log = Path(f"menu-{index}-{mode}.log")
    # The workload is deliberately synthetic. Keep its identities out of playbench comparisons.
    cmd = [os.environ.get("MENU_JAVA", "java"), "-Dsample=true", "-Xms512m", "-Xmx4096m",
           "-XX:ReservedCodeCacheSize=512m", "-XX:ActiveProcessorCount=4", "-XX:SoftRefLRUPolicyMSPerMB=10",
           "-XX:+UseStringDeduplication", f"-Xlog:gc:file={log}", "-ea", "-cp", classes,
           "com.cybersicilian.exile_core.client.perf.CheckMenuHeap", mode, "3365", "3790", "3674"]
    with subprocess.Popen(cmd, stdout=subprocess.PIPE, stdin=subprocess.PIPE, text=True) as child:
        with child.stdin as answers:
            first = child.stdout.readline().split()
            if first != ["PID", str(child.pid)]:
                raise ValueError("Use the real Java executable without a wrapper")
            counters = MacCounters(child.pid, "synthetic")
            steps = []
            for line in child.stdout:
                if line.startswith("read "):
                    steps.append(line.split()[1])
                    print(index, mode, steps[-1], counters.sample()["physicalBytes"], "bytes", flush=True)
                    answers.write("x")
                    answers.flush()
                else:
                    print(line.strip(), flush=True)
        if child.wait() or steps != ["load", "idle", "refill"]:
            raise ValueError("Incomplete fixture")
    for entry in log.read_text().splitlines():
        if any(tag in entry for tag in ("Periodic Collection", "Pause Full", "Pause Remark")):
            print(entry)


if __name__ == "__main__":
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("classes")
    opts = args.parse_args()
    if sys.platform != "darwin":
        args.error("Physical footprint comparison requires macOS")
    for i, mode in enumerate(("on", "off", "off", "on")):
        trial(opts.classes, mode, i)
