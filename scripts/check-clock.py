#!/usr/bin/env python3
"""Read-only Linux clock check. Does not change time or synchronization settings."""
import argparse
import json
import time

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--seconds", type=float, default=90)
args = parser.parse_args()
if args.seconds < 1:
    parser.error("--seconds must be at least 1")
if not hasattr(time, "CLOCK_MONOTONIC_RAW"):
    parser.error("Linux CLOCK_MONOTONIC_RAW is required")


def raw():
    return time.clock_gettime(time.CLOCK_MONOTONIC_RAW)


start = (raw(), time.time(), time.monotonic())
previous = start[1]
backwards = []
while raw() - start[0] < args.seconds:
    now = time.time()
    if now < previous - 0.001:
        backwards.append(previous - now)
    previous = now
    time.sleep(0.01)

finish = (raw(), time.time(), time.monotonic())
elapsed = [finish[i] - start[i] for i in range(3)]
wall_rate = elapsed[1] / elapsed[0]
monotonic_rate = elapsed[2] / elapsed[0]
stable = not backwards and max(abs(wall_rate - 1), abs(monotonic_rate - 1)) <= 0.001
print(json.dumps({
    "stable": stable,
    "raw_elapsed_seconds": round(elapsed[0], 6),
    "wall_elapsed_seconds": round(elapsed[1], 6),
    "monotonic_elapsed_seconds": round(elapsed[2], 6),
    "backward_steps": len(backwards),
    "largest_backward_seconds": round(max(backwards, default=0), 6),
    "wall_rate": round(wall_rate, 6),
    "monotonic_rate": round(monotonic_rate, 6),
}, ensure_ascii=False))
raise SystemExit(0 if stable else 1)
