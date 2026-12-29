from playbench.target_probe import compare

compare("CheckSceneDepth", "depth", ("start", "idle", "sampled", "released"), ("emptyNs", "firstNs"))
