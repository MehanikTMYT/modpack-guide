#!/usr/bin/env python3
"""Validate authored resources and produce a reproducible client resource pack."""
import hashlib
import json
from pathlib import Path
import re
import zipfile
import yaml

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "resourcepack"
BOOK = PACK / "assets/modpack_guide/guides/modpack_guide/book"

def validate():
    metadata = json.loads((PACK / "pack.mcmeta").read_text(encoding="utf-8"))
    assert metadata["pack"]["min_format"] == [84, 0]
    assert metadata["pack"]["max_format"] == [84, 0]
    definition = json.loads((PACK / "assets/modpack_guide/guideme_guides/book.json").read_text(encoding="utf-8"))
    assert definition["default_language"] == "en_us"
    english = {p.name for p in BOOK.glob("*.md")}
    russian = {p.name for p in (BOOK / "_ru_ru").glob("*.md")}
    assert english == russian and "index.md" in english, "translation coverage"
    keys = []
    for language in ("en_us", "ru_ru"):
        keys.append(set(json.loads((PACK / f"assets/modpack_guide/lang/{language}.json").read_text(encoding="utf-8"))))
    required = {
        "modpack_guide.book", "modpack_guide.opened_page", "modpack_guide.opened_section",
        "modpack_guide.no_page", "modpack_guide.unknown_item", "modpack_guide.no_guideme",
        "modpack_guide.no_emi", "modpack_guide.no_stack", "modpack_guide.no_recipes",
        "modpack_guide.recipes_for", "modpack_guide.open_guide",
        "key.modpack_guide.open_guide", "key.category.modpack_guide_controls",
    }
    assert keys[0] == keys[1] and required <= keys[0], "lang parity and command/keybind keys"
    count = 0
    for page in BOOK.rglob("*.md"):
        assert re.fullmatch(r"[a-z0-9_./-]+", page.relative_to(BOOK).as_posix())
        content = page.read_text(encoding="utf-8")
        assert "\ufffd" not in content, f"replacement character in {page}"
        segments = content.split("---", 2)
        assert len(segments) == 3 and not segments[0].strip(), page
        frontmatter = yaml.safe_load(segments[1])
        navigation = frontmatter["navigation"]
        assert navigation["title"] and isinstance(navigation["position"], int)
        if "parent" in navigation:
            assert (page.parent / navigation["parent"]).is_file(), page
        item_ids = frontmatter.get("item_ids", [])
        if item_ids:
            assert isinstance(item_ids, list), page
            for item_id in item_ids:
                assert isinstance(item_id, str) and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", item_id), (page, item_id)
        for command in re.findall(r'<CommandLink command="([^"]+)"', segments[2]):
            assert command.startswith("/"), (page, command)
        for target in re.findall(r"\]\(([^)]+)\)", segments[2]):
            resolved = (page.parent / target).resolve()
            assert resolved.is_relative_to(BOOK.resolve()) and resolved.is_file(), (page, target)
        assert "\n# " in segments[2]
        count += 1
    for resource in PACK.rglob("*.json"):
        json.loads(resource.read_text(encoding="utf-8"))
    # цели контекстных соответствий должны существовать в книге
    mappings = json.loads((PACK / "assets/modpack_guide/guide_context/mappings.json").read_text(encoding="utf-8"))
    assert mappings["default_section"] in {p.name for p in BOOK.glob("*.md")}
    assert isinstance(mappings["rules"], list) and mappings["rules"]
    for rule in mappings["rules"]:
        assert ("page" in rule) ^ ("section" in rule), rule
        assert any(k in rule for k in ("item", "block", "recipe", "machine", "namespace")), rule
        target = rule.get("page") or rule.get("section")
        assert (BOOK / target).is_file(), f"mapping target missing: {target}"
    return count

def build():
    count = validate()
    output = ROOT / "build/modpack-guide-26.1.2-resourcepack.zip"
    output.parent.mkdir(exist_ok=True)
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for resource in sorted(PACK.rglob("*")):
            if resource.is_file():
                entry = zipfile.ZipInfo(resource.relative_to(PACK).as_posix(), (2026, 10, 27, 0, 0, 0))
                entry.compress_type = zipfile.ZIP_DEFLATED
                entry.external_attr = 0o100644 << 16
                archive.writestr(entry, resource.read_bytes())
    print(f"PASS: {count} localized pages, JSON, navigation, links and UTF-8; runtime not tested")
    print(f"{hashlib.sha256(output.read_bytes()).hexdigest()}  {output.name}")

if __name__ == "__main__":
    build()
