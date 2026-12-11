#!/usr/bin/env python3

from __future__ import annotations

import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

METADATA = "gradle/verification-metadata.xml"
KEYRING = "gradle/verification-keyring.keys"
ALLOWED = {METADATA, KEYRING}
NS = "{https://schema.gradle.org/dependency-verification}"
DIFF_PATH = re.compile(r"^(?:diff --git a/(\S+) b/(\S+)|--- (?:a/)?(\S+)|\+\+\+ (?:b/)?(\S+))", re.MULTILINE)


def parse(text: str) -> ET.Element:
    if "<!DOCTYPE" in text or "<!ENTITY" in text:
        raise ValueError("document type declarations are not allowed")
    return ET.fromstring(text)


def section(root: ET.Element, name: str) -> str:
    node = root.find(f"{NS}configuration/{NS}{name}")
    return "" if node is None else ET.tostring(node, encoding="unicode")


def artifacts(root: ET.Element) -> dict[tuple[str, str, str, str], list[tuple[str, str, str]]]:
    found = {}
    for component in root.iter(f"{NS}component"):
        key = (component.get("group", ""), component.get("name", ""), component.get("version", ""))
        for artifact in component.findall(f"{NS}artifact"):
            checks = sorted((check.tag.removeprefix(NS), check.get("value", ""), check.get("reason", "")) for check in artifact)
            found[key + (artifact.get("name", ""),)] = checks
    return found


def trust_rules(root: ET.Element) -> set[tuple[str, tuple[tuple[str, str], ...]]]:
    rules = set()
    for key in root.iter(f"{NS}trusted-key"):
        targets = [key] + key.findall(f"{NS}trusting")
        for target in targets:
            attributes = tuple(sorted((name, value) for name, value in target.attrib.items() if name != "id"))
            if attributes:
                rules.add((key.get("id", ""), attributes))
    return rules


def trusted_keys(root: ET.Element, known: dict) -> set[str]:
    keys = {key.get("id", "").upper() for key in root.iter(f"{NS}trusted-key")}
    keys |= {value.upper() for checks in known.values() for kind, value, _ in checks if kind == "pgp"}
    return keys


def classify(base_metadata: str, new_metadata: str, base_keyring: str, new_keyring: str) -> list[str]:
    try:
        base, new = parse(base_metadata), parse(new_metadata)
    except (ET.ParseError, ValueError) as error:
        return [f"metadata does not parse: {error}"]
    problems = []
    for name in ("verify-metadata", "verify-signatures", "keyring-format", "key-servers", "trusted-artifacts", "ignored-keys"):
        if section(base, name) != section(new, name):
            problems.append(f"{name} changed")
    before, after = artifacts(base), artifacts(new)
    keys = trusted_keys(base, before)
    old_rules, new_rules = trust_rules(base), trust_rules(new)
    if not old_rules <= new_rules:
        problems.append("trusted-keys changed")
    for key_id, attributes in sorted(new_rules - old_rules):
        if key_id.upper() not in keys or "version" not in dict(attributes):
            problems.append(f"trusted-keys gained a broad or new trust for {key_id}")
    if base_keyring != new_keyring:
        problems.append("the keyring gained or lost keys")
    for key, checks in before.items():
        if after.get(key) != checks:
            problems.append(f"{':'.join(key[:3])} {key[3]} was changed or removed")
    groups = {key[0] for key in before}
    for key in sorted(set(after) - set(before)):
        label = f"{':'.join(key[:3])} {key[3]}"
        for kind, value, reason in after[key]:
            if kind == "pgp" and value.upper() not in keys:
                problems.append(f"{label} is signed by a new key {value}")
            elif kind == "sha256" and key[0] not in groups:
                problems.append(f"{label} is unsigned and from a new group")
            elif kind not in ("pgp", "sha256"):
                problems.append(f"{label} has an unexpected {kind} check")
    return problems


def patch_paths(patch: str) -> set[str]:
    paths = set()
    for match in DIFF_PATH.finditer(patch):
        paths |= {path for path in match.groups() if path and path != "/dev/null"}
    return paths


def check_patch(tree: Path, patch_file: Path) -> list[str]:
    patch = patch_file.read_text(encoding="utf-8")
    if not patch.strip():
        return []
    outside = sorted(patch_paths(patch) - ALLOWED)
    if outside or "GIT binary patch" in patch:
        return [f"the patch touches {', '.join(outside) or 'binary files'}"]
    with tempfile.TemporaryDirectory() as tmp:
        copy = Path(tmp)
        for name in ALLOWED:
            (copy / name).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy(tree / name, copy / name)
        subprocess.run(["git", "init", "-q", str(copy)], check=True)
        applied = subprocess.run(["git", "-C", str(copy), "apply", "--whitespace=nowarn", str(patch_file.resolve())], capture_output=True, text=True)
        if applied.returncode != 0:
            return [f"the patch does not apply: {applied.stderr.strip()}"]
        read = lambda root, name: (root / name).read_text(encoding="utf-8")
        return classify(read(tree, METADATA), read(copy, METADATA), read(tree, KEYRING), read(copy, KEYRING))


def main(argv: list[str]) -> int:
    if len(argv) != 3:
        print("usage: verification-delta.py <checkout> <patch>", file=sys.stderr)
        return 2
    problems = check_patch(Path(argv[1]), Path(argv[2]))
    if problems:
        print("review")
        for problem in problems:
            print(f"- {problem}")
        return 1
    print("safe")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
