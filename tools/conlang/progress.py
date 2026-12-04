"""A text progress bar on stderr: what stage, how far, how long, how long left. Silent when stderr isn't a terminal
(pipes and logs stay clean) or when CONLANG_QUIET is set; CONLANG_PROGRESS=1 forces it on."""
from __future__ import annotations

import os
import sys
import time


class Bar:
    def __init__(self, label: str, total: int, width: int = 28):
        self.label, self.total, self.width = label, max(total, 1), width
        self.done, self.t0, self.last = 0, time.monotonic(), ""
        force = os.environ.get("CONLANG_PROGRESS") == "1"
        self.on = force or (sys.stderr.isatty() and not os.environ.get("CONLANG_QUIET"))
        self._draw("")

    def step(self, what: str = "", n: int = 1) -> None:
        self.done = min(self.done + n, self.total)
        self._draw(what)

    def say(self, text: str) -> None:
        """A line of output above the bar: the bar is wiped, the line printed, the bar redrawn below it."""
        if self.on:
            sys.stderr.write("\r\033[K")
            sys.stderr.flush()
        print(text, flush=True)
        self._draw(self.last)

    def close(self, what: str = "done") -> None:
        self.done = self.total
        self._draw(what)
        if self.on:
            sys.stderr.write("\n")
            sys.stderr.flush()

    def _draw(self, what: str) -> None:
        self.last = what
        if not self.on:
            return
        frac = self.done / self.total
        fill = int(frac * self.width)
        took = time.monotonic() - self.t0
        left = took / frac - took if 0 < frac < 1 else 0.0
        eta = f" ~{left:4.0f}s left" if 0 < frac < 1 else ""
        line = (f"\r{self.label} [{'#' * fill}{'.' * (self.width - fill)}] {self.done}/{self.total} "
                f"{frac:4.0%} {took:5.1f}s{eta}  {what}")
        cols = 120
        try:
            cols = os.get_terminal_size(sys.stderr.fileno()).columns
        except OSError:
            pass
        sys.stderr.write(line[:cols - 1].ljust(cols - 1))
        sys.stderr.flush()

    def __enter__(self) -> "Bar":
        return self

    def __exit__(self, *exc) -> None:
        self.close("done" if exc[0] is None else "stopped")
