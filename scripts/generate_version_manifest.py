#!/usr/bin/env python3
"""
Generate data/version.json with SHA-256 and Git blob SHA-1 hashes for every file under data/.
Run this whenever question/card files under data/ are updated before pushing to GitHub.
"""

import hashlib
import json
import os
from datetime import datetime, timezone

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA_DIR = os.path.join(REPO_ROOT, "data")
OUT_PATH = os.path.join(DATA_DIR, "version.json")


def compute_hashes(path: str):
    with open(path, "rb") as f:
        raw = f.read()
    sha256 = hashlib.sha256(raw).hexdigest()
    git_header = f"blob {len(raw)}\0".encode("utf-8")
    git_sha = hashlib.sha1(git_header + raw).hexdigest()
    return len(raw), sha256, git_sha


def main() -> None:
    files = {}
    for root, _, filenames in os.walk(DATA_DIR):
        for fn in sorted(filenames):
            full = os.path.join(root, fn)
            rel = os.path.relpath(full, DATA_DIR).replace(os.sep, "/")
            if rel == "version.json":
                continue
            size, sha256, git_sha = compute_hashes(full)
            files[rel] = {
                "size": size,
                "sha256": sha256,
                "git_sha": git_sha,
            }

    ordered_files = dict(sorted(files.items()))
    now = datetime.now(timezone.utc)
    manifest = {
        "version": now.strftime("%Y.%m.%d-%H%M"),
        "generated_at": now.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "file_count": len(ordered_files),
        "files": ordered_files,
    }
    with open(OUT_PATH, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)
        f.write("\n")
    print(f"Generated {OUT_PATH} ({len(ordered_files)} files, version={manifest['version']})")


if __name__ == "__main__":
    main()
