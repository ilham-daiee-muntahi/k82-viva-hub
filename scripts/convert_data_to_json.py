#!/usr/bin/env python3
"""
Convert data/{anatomy,biochemistry,physiology}/*.js wrapper files into clean pure .json files,
remove the .js wrappers, and verify item/card/SOE counts.
"""

import json
import os
import re

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA_DIR = os.path.join(REPO_ROOT, "data")


def write_json(path: str, obj) -> None:
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")


def convert_anatomy() -> None:
    anat_dir = os.path.join(DATA_DIR, "anatomy")
    manifest_js = os.path.join(anat_dir, "manifest.js")
    if not os.path.exists(manifest_js):
        print("[anatomy] Already converted")
        return
    with open(manifest_js, "r", encoding="utf-8") as f:
        raw = f.read().strip()
    m = re.match(r"^window\.__ANAT_MANIFEST__\s*=\s*(\{.*\});?$", raw, re.S)
    assert m, "Invalid anatomy/manifest.js"
    manifest = json.loads(m.group(1))

    total_items = 0
    for mod in manifest.get("modules", []):
        js_name = mod["file"]
        json_name = re.sub(r"\.js$", ".json", js_name)
        js_path = os.path.join(anat_dir, js_name)
        with open(js_path, "r", encoding="utf-8") as mf:
            mraw = mf.read().strip()
        mm = re.match(r"^window\.__ANAT_REGISTER_MODULE__\([^,]+,\s*[^,]+,\s*(\[.*\])\);?$", mraw, re.S)
        assert mm, f"Invalid anatomy module {js_name}"
        items = json.loads(mm.group(1))
        total_items += len(items)
        write_json(os.path.join(anat_dir, json_name), items)
        os.remove(js_path)
        mod["file"] = json_name

    k80_js_name = manifest.get("k80_file", "k80_cards.js")
    k80_json_name = re.sub(r"\.js$", ".json", k80_js_name)
    k80_js_path = os.path.join(anat_dir, k80_js_name)
    with open(k80_js_path, "r", encoding="utf-8") as kf:
        kraw = kf.read().strip()
    km = re.match(r"^window\.__ANAT_REGISTER_K80__\((\{.*\})\);?$", kraw, re.S)
    assert km, "Invalid k80_cards.js"
    k80 = json.loads(km.group(1))
    write_json(os.path.join(anat_dir, k80_json_name), k80)
    os.remove(k80_js_path)
    manifest["k80_file"] = k80_json_name

    write_json(os.path.join(anat_dir, "manifest.json"), manifest)
    os.remove(manifest_js)

    assert total_items == 4431, f"Expected 4431 Anatomy items, got {total_items}"
    assert len(k80.get("B1", [])) == 70 and len(k80.get("B2", [])) == 100
    print(f"[anatomy] Converted {len(manifest['modules'])} modules ({total_items} items) + k80_cards.json")


def convert_standard_subject(subj: str, expected_count: int) -> None:
    sdir = os.path.join(DATA_DIR, subj)
    manifest_js = os.path.join(sdir, "manifest.js")
    with open(manifest_js, "r", encoding="utf-8") as f:
        raw = f.read().strip()
    m = re.match(r"^window\.__VIVA_MANIFEST__\s*=\s*(\{.*\});?$", raw, re.S)
    assert m, f"Invalid {subj}/manifest.js"
    manifest = json.loads(m.group(1))

    total_items = 0
    new_module_files = {}
    for mod_name, js_name in manifest.get("module_files", {}).items():
        json_name = re.sub(r"\.js$", ".json", js_name)
        js_path = os.path.join(sdir, js_name)
        json_path = os.path.join(sdir, json_name)
        if os.path.exists(js_path):
            with open(js_path, "r", encoding="utf-8") as mf:
                mraw = mf.read().strip()
            mm = re.match(r'^window\.__VIVA_REGISTER_MODULE__\(".*?",\s*(\[.*\])\);?$', mraw, re.S)
            assert mm, f"Invalid {subj}/{js_name}"
            items = json.loads(mm.group(1))
            write_json(json_path, items)
            os.remove(js_path)
        else:
            items = json.load(open(json_path, encoding="utf-8"))
        total_items += len(items)
        new_module_files[mod_name] = json_name

    manifest["module_files"] = new_module_files

    soe_js = os.path.join(sdir, "soe_sets.js")
    soe_count = 0
    if os.path.exists(soe_js):
        with open(soe_js, "r", encoding="utf-8") as sf:
            sraw = sf.read().strip()
        sm = re.match(r"^window\.__VIVA_REGISTER_SOE_SETS__\((\[.*\])\);?$", sraw, re.S)
        assert sm, f"Invalid {subj}/soe_sets.js"
        sets = json.loads(sm.group(1))
        soe_count = len(sets)
        write_json(os.path.join(sdir, "soe_sets.json"), sets)
        os.remove(soe_js)
        manifest["soe_file"] = "soe_sets.json"

    write_json(os.path.join(sdir, "manifest.json"), manifest)
    os.remove(manifest_js)

    assert total_items == expected_count, f"Expected {expected_count} {subj} items, got {total_items}"
    print(f"[{subj}] Converted {len(new_module_files)} modules ({total_items} items) + {soe_count} SOE sets")


def main() -> None:
    convert_anatomy()
    convert_standard_subject("biochemistry", 3451)
    convert_standard_subject("physiology", 1507)


if __name__ == "__main__":
    main()
