from playbench.target_probe import compare

compare("com.cybersicilian.exile_core.client.perf.CheckCapture", "capture",
        ("start", "idle", "active", "trimmed", "released"),
        ("resizeNs", "firstNs", "warmNs", "trimNs", "resumeNs",
         "firstSubmit", "firstCpu", "trimSubmit", "trimCpu", "resumeSubmit", "resumeCpu"))
