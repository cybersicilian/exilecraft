from playbench.target_probe import compare
compare("CheckTransition", "loading", ("start", "loaded", "play", "reload", "released"), ("resume", "cleanup", "blur", "upload"))
