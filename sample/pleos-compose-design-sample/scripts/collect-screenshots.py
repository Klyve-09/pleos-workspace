#!/usr/bin/env python3
"""Decode Compose test screenshots collected by Android's UTP output collector."""
import base64
from pathlib import Path

project = Path(__file__).resolve().parents[1]
sources = list((project / "app/build/outputs/connected_android_test_additional_output").rglob("*.png.b64"))
if not sources:
    raise SystemExit("Run :app:connectedDebugAndroidTest before collecting screenshots.")

destination = project / "docs/screenshots"
destination.mkdir(parents=True, exist_ok=True)
for source in sources:
    # Some device collectors append this shell status marker to file contents.
    payload = source.read_text().split("utp_shell_exit_code=", 1)[0].strip()
    png = base64.b64decode(payload, validate=True)
    if not png.startswith(b"\x89PNG\r\n\x1a\n"):
        raise ValueError(f"Not a PNG: {source}")
    target = destination / source.name.removesuffix(".b64")
    target.write_bytes(png)
    print(f"{target.relative_to(project)} ({len(png)} bytes)")
