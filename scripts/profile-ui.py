"""Warm, read-only UI diagnostic. Switches tabs; never edits or saves research data."""
import argparse
import json
import pathlib
import re
import statistics
import subprocess
import time
import xml.etree.ElementTree as ET


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--label", default="after")
    parser.add_argument("--output", type=pathlib.Path, default=pathlib.Path("output/ui-repair"))
    args = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z0-9-]+", args.label):
        parser.error("Use letters, numbers or hyphens for the label")
    root = pathlib.Path(__file__).resolve().parent.parent
    adb = root / ".tools/android-sdk/platform-tools/adb.exe"
    destination = args.output.resolve()
    destination.mkdir(parents=True, exist_ok=True)

    def call(*arguments):
        return subprocess.check_output([str(adb), "-s", args.serial, *arguments])

    temporary = "/sdcard/granulyx-ui-profile.xml"
    try:
        call("shell", "uiautomator", "dump", temporary)
        tree = ET.fromstring(call("shell", "cat", temporary))
        names = ["Home", "Capture", "History", "Settings"]
        buttons = {}
        for node in tree.iter("node"):
            if node.get("text") in names:
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
                buttons[node.get("text")] = ((x1+x2)//2, (y1+y2)//2)
        if len(buttons) != 4:
            raise RuntimeError("Open the app with all four tabs visible and close any guide or dialog.")

        def taps(sequence, pause):
            # Coordinates come from the device UI, never user-provided command text.
            command = "; ".join(f"input tap {buttons[name][0]} {buttons[name][1]}; sleep {pause:.2f}" for name in sequence)
            call("shell", command)

        taps(names + ["Capture"], .35)
        runs = []
        for index in range(3):
            call("shell", "dumpsys", "gfxinfo", "com.granulyx.fm", "reset")
            taps(names * 8, .16)
            time.sleep(.4)
            raw = call("shell", "dumpsys", "gfxinfo", "com.granulyx.fm", "framestats").decode()
            (destination / f"{args.label}-frames-{index+1}.txt").write_text(raw, encoding="utf-8")
            total = int(re.search(r"Total frames rendered: (\d+)", raw)[1])
            janky = int(re.search(r"Janky frames: (\d+)", raw)[1])
            if total == 0:
                raise RuntimeError("No rendered frames were recorded.")
            result = {"run": index+1, "total": total, "janky": janky, "percent": 100*janky/total}
            runs.append(result)
            print(json.dumps(result), flush=True)
        taps(["Capture"], .4)
        (destination / f"{args.label}-capture.png").write_bytes(call("exec-out", "screencap", "-p"))
        evidence = {"serial": args.serial, "buttons": buttons, "switches_per_run": 32, "pause_seconds": .16,
                    "runs": runs, "median_janky_percent": statistics.median(run["percent"] for run in runs),
                    "scope": "Warm debug UI; ADB/ripple/idle frames included. Not a release or laboratory benchmark."}
        (destination / f"{args.label}-profile.json").write_text(json.dumps(evidence, indent=2), encoding="utf-8")
    finally:
        call("shell", "rm", "-f", temporary)


if __name__ == "__main__":
    main()
