#!/usr/bin/env python3
"""Tiny UI Automator helper used by the release smoke test (CI only).

Usage: ui.py wait|tap  text|desc|class|id  VALUE  [timeout_seconds]
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ATTRS = {"text": "text", "desc": "content-desc", "class": "class", "id": "resource-id"}


def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True)
    out = subprocess.run(["adb", "shell", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout
    start = out.find("<?xml")
    return out[start:] if start >= 0 else ""


def find(attr, value, timeout):
    end = time.time() + timeout
    while time.time() < end:
        xml = dump()
        if xml:
            try:
                root = ET.fromstring(xml)
            except ET.ParseError:
                root = None
            if root is not None:
                # A system "<app> isn't responding" dialog from another app (often the emulator's
                # launcher) can cover the screen: dismiss it with "Wait" and look again.
                anr = [n for n in root.iter("node") if n.get("resource-id") == "android:id/aerr_wait"
                       or (n.get("package") == "android" and n.get("text") == "Wait")]
                if anr:
                    b = [int(x) for x in re.findall(r"\d+", anr[0].get("bounds", ""))]
                    subprocess.run(["adb", "shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)])
                    time.sleep(1)
                    continue
                for node in root.iter("node"):
                    if node.get(attr) == value:
                        b = [int(x) for x in re.findall(r"\d+", node.get("bounds", ""))]
                        return (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
        time.sleep(1)
    print(f"NOT FOUND: {attr}={value!r}", file=sys.stderr)
    import os
    out = os.environ.get("OUT", "device-output")
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, "ui-failure.xml"), "w") as f:
        f.write(xml)
    with open(os.path.join(out, "ui-failure.png"), "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    with open(os.path.join(out, "ui-failure-logcat.txt"), "w") as f:
        f.write(subprocess.run(["adb", "logcat", "-d"], capture_output=True, text=True).stdout)
    sys.exit(1)


def main():
    action, kind, value = sys.argv[1], sys.argv[2], sys.argv[3]
    timeout = float(sys.argv[4]) if len(sys.argv) > 4 else 20
    x, y = find(ATTRS[kind], value, timeout)
    if action == "tap":
        subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], check=True)
        time.sleep(1)
    print(f"{action} {kind}={value!r} at {x},{y}")


if __name__ == "__main__":
    main()
