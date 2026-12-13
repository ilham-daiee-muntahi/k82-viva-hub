#!/usr/bin/env python3
"""
Extract and split Viva Hub data & web assets from the three finalized source sites
into:
  - data/{anatomy,biochemistry,physiology}/
  - app/src/main/assets/web/anatomy/{index.html,styles.css,app.js,bg-anim.js}
"""

import json
import os
import re
import shutil
from collections import OrderedDict

SRC_ROOT = "/data/data/com.termux/files/home/storage/shared/Documents/PROFF VIVA ANATOMY/viva thread"
REPO_ROOT = "/data/data/com.termux/files/home/Code/projects/k82-viva-hub"

ANAT_HTML_SRC = os.path.join(SRC_ROOT, "anatomy finalised", "index.html")
BIO_DIR_SRC = os.path.join(SRC_ROOT, "Finalized site biochemistry")
PHYS_DIR_SRC = os.path.join(SRC_ROOT, "Finalized site physio")

DATA_DIR = os.path.join(REPO_ROOT, "data")
ANAT_DATA_DIR = os.path.join(DATA_DIR, "anatomy")
BIO_DATA_DIR = os.path.join(DATA_DIR, "biochemistry")
PHYS_DATA_DIR = os.path.join(DATA_DIR, "physiology")

ANAT_WEB_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "web", "anatomy")


def slugify(value: str) -> str:
    s = value.lower().strip()
    s = re.sub(r"&", "and", s)
    s = re.sub(r"[^a-z0-9]+", "_", s)
    s = re.sub(r"_+", "_", s).strip("_")
    return s or "other"


def copy_js_data(src_dir: str, dst_dir: str, label: str) -> None:
    os.makedirs(dst_dir, exist_ok=True)
    for fn in os.listdir(dst_dir):
        if fn.endswith(".js"):
            os.remove(os.path.join(dst_dir, fn))
    count = 0
    for fn in sorted(os.listdir(src_dir)):
        if fn.endswith(".js"):
            shutil.copy2(os.path.join(src_dir, fn), os.path.join(dst_dir, fn))
            count += 1
    print(f"[{label}] Copied {count} .js files to {dst_dir}")


def extract_anatomy() -> None:
    os.makedirs(ANAT_DATA_DIR, exist_ok=True)
    os.makedirs(ANAT_WEB_DIR, exist_ok=True)
    for fn in os.listdir(ANAT_DATA_DIR):
        if fn.endswith(".js"):
            os.remove(os.path.join(ANAT_DATA_DIR, fn))

    with open(ANAT_HTML_SRC, "r", encoding="utf-8") as f:
        html = f.read()

    # Locate boundaries
    style_start = html.find("<style>")
    style_end = html.find("</style>", style_start)
    body_start = html.find("<body>", style_end)
    first_script = html.find("<script>", body_start)

    idx_ds = html.find("const DATASET = ", first_script)
    end_ds = html.find(";\n", idx_ds)
    idx_k80 = html.find("const K80_CARDS = ", end_ds)
    end_k80 = html.find(";\n", idx_k80)
    end_s0 = html.find("</script>", end_k80)

    end_s2 = html.rfind("</script>")
    s2_start = html.rfind("<script>", 0, end_s2)

    assert all(x >= 0 for x in [style_start, style_end, body_start, first_script, idx_ds, end_ds, idx_k80, end_k80, end_s0, s2_start, end_s2]), "Failed to locate Anatomy boundaries"

    head_html = html[:style_start]
    css_text = html[style_start + len("<style>"):style_end]
    body_html = html[body_start + len("<body>"):first_script]
    dataset_json = html[idx_ds + len("const DATASET = "):end_ds]
    k80_json = html[idx_k80 + len("const K80_CARDS = "):end_k80]
    core_js = html[end_k80 + 2:end_s0]
    bg_anim_js = html[s2_start + len("<script>"):end_s2]

    dataset = json.loads(dataset_json)
    k80_cards = json.loads(k80_json)

    items = dataset["items"]
    assert len(items) == 4431, f"Expected 4431 Anatomy items, got {len(items)}"
    assert len(k80_cards.get("B1", [])) == 70, f"Expected 70 B1 K80 cards, got {len(k80_cards.get('B1', []))}"
    assert len(k80_cards.get("B2", [])) == 100, f"Expected 100 B2 K80 cards, got {len(k80_cards.get('B2', []))}"

    # Group items by (board, module) preserving order
    grouped = OrderedDict()
    for it in items:
        key = (it.get("board", "B1"), it.get("module", "Other"))
        grouped.setdefault(key, []).append(it)

    used_filenames = set()
    modules_meta = []
    total_written = 0

    for (board, mod_name), mod_items in grouped.items():
        base_slug = f"{board.lower()}_{slugify(mod_name)}"
        fname = f"{base_slug}.js"
        idx = 2
        while fname in used_filenames:
            fname = f"{base_slug}_{idx}.js"
            idx += 1
        used_filenames.add(fname)

        out_path = os.path.join(ANAT_DATA_DIR, fname)
        payload = (
            f"window.__ANAT_REGISTER_MODULE__("
            f"{json.dumps(board, ensure_ascii=False)}, "
            f"{json.dumps(mod_name, ensure_ascii=False)}, "
            f"{json.dumps(mod_items, ensure_ascii=False, separators=(',', ':'))});\n"
        )
        with open(out_path, "w", encoding="utf-8") as mf:
            mf.write(payload)

        modules_meta.append({
            "board": board,
            "module": mod_name,
            "file": fname,
            "count": len(mod_items),
        })
        total_written += len(mod_items)

    assert total_written == len(items), f"Mismatch writing items: {total_written} vs {len(items)}"

    # Write k80_cards.js
    with open(os.path.join(ANAT_DATA_DIR, "k80_cards.js"), "w", encoding="utf-8") as kf:
        kf.write(
            "window.__ANAT_REGISTER_K80__("
            + json.dumps(k80_cards, ensure_ascii=False, separators=(",", ":"))
            + ");\n"
        )

    # Write manifest.js
    manifest = {
        "meta": dataset["meta"],
        "modules": modules_meta,
        "k80_file": "k80_cards.js",
    }
    with open(os.path.join(ANAT_DATA_DIR, "manifest.js"), "w", encoding="utf-8") as mnf:
        mnf.write(
            "window.__ANAT_MANIFEST__ = "
            + json.dumps(manifest, ensure_ascii=False, separators=(",", ":"))
            + ";\n"
        )

    # Write extracted web shell files (raw base before Android adaptations)
    with open(os.path.join(ANAT_WEB_DIR, "styles.css"), "w", encoding="utf-8") as f:
        f.write(css_text.lstrip("\n"))

    with open(os.path.join(ANAT_WEB_DIR, "bg-anim.js"), "w", encoding="utf-8") as f:
        f.write(bg_anim_js.lstrip("\n"))

    with open(os.path.join(ANAT_WEB_DIR, "app.raw.js"), "w", encoding="utf-8") as f:
        f.write(core_js.lstrip("\n"))

    # Construct clean modular index.raw.html
    head_clean = head_html.rstrip() + '\n<link rel="stylesheet" href="styles.css">\n</head>\n'
    raw_html = (
        head_clean
        + "<body>\n"
        + body_html.strip("\n")
        + '\n<script src="/data/anatomy/manifest.js"></script>\n'
        + '<script src="app.js"></script>\n'
        + '<script src="/web/vendor/p5.min.js"></script>\n'
        + '<script src="bg-anim.js"></script>\n'
        + "</body>\n</html>\n"
    )
    with open(os.path.join(ANAT_WEB_DIR, "index.raw.html"), "w", encoding="utf-8") as f:
        f.write(raw_html)

    print(f"[Anatomy] Extracted {total_written} items across {len(modules_meta)} module files + k80_cards.js (B1={len(k80_cards['B1'])}, B2={len(k80_cards['B2'])})")


def main() -> None:
    copy_js_data(os.path.join(BIO_DIR_SRC, "data"), BIO_DATA_DIR, "Biochemistry")
    copy_js_data(os.path.join(PHYS_DIR_SRC, "data"), PHYS_DATA_DIR, "Physiology")
    extract_anatomy()


if __name__ == "__main__":
    main()
