#!/usr/bin/env python3
from __future__ import annotations

import ast
import io
import re
import subprocess
import sys
import tokenize
from pathlib import Path

CHAR_LITERAL = re.compile(r"'(\\u[0-9a-fA-F]{4}|\\.|[^'\\])'")


def kotlin_comment_lines(text: str) -> list[int]:
    found: list[int] = []
    stack: list[str] = []
    i, n = 0, len(text)
    while i < n:
        mode = stack[-1] if stack else "code"
        c = text[i]
        if mode in ("code", "template"):
            if text.startswith("//", i) or text.startswith("/*", i):
                found.append(text.count("\n", 0, i) + 1)
                if text.startswith("//", i):
                    end = text.find("\n", i)
                    i = n if end < 0 else end
                    continue
                depth, i = 1, i + 2
                while i < n and depth:
                    if text.startswith("/*", i):
                        depth, i = depth + 1, i + 2
                    elif text.startswith("*/", i):
                        depth, i = depth - 1, i + 2
                    else:
                        i += 1
                continue
            if text.startswith('"""', i):
                stack.append("raw")
                i += 3
                continue
            if c == '"':
                stack.append("string")
                i += 1
                continue
            if c == "'":
                match = CHAR_LITERAL.match(text, i)
                if match:
                    i = match.end()
                    continue
            if c == "{":
                stack.append(mode)
            elif c == "}" and stack:
                stack.pop()
            i += 1
            continue
        if mode == "string" and c == "\\":
            i += 2
            continue
        if mode == "string" and c == '"':
            stack.pop()
            i += 1
            continue
        if mode == "raw" and text.startswith('"""', i):
            while i < n and text[i] == '"':
                i += 1
            stack.pop()
            continue
        if text.startswith("${", i):
            stack.append("template")
            i += 2
            continue
        i += 1
    return found


def xml_comment_lines(text: str) -> list[int]:
    return [text.count("\n", 0, m.start()) + 1 for m in re.finditer(r"<!--", text)]


def python_comment_lines(text: str) -> list[int]:
    found = [
        token.start[0]
        for token in tokenize.generate_tokens(io.StringIO(text).readline)
        if token.type == tokenize.COMMENT and not (token.start[0] == 1 and token.string.startswith("#!"))
    ]
    for node in ast.walk(ast.parse(text)):
        if isinstance(node, (ast.Module, ast.ClassDef, ast.FunctionDef, ast.AsyncFunctionDef)) and ast.get_docstring(node, clean=False) is not None:
            found.append(node.body[0].lineno)
    return sorted(found)


def shell_comment_lines(text: str) -> list[int]:
    return [
        number
        for number, line in enumerate(text.split("\n"), 1)
        if line.lstrip().startswith("#") and not (number == 1 and line.startswith("#!"))
    ]


CHECKERS = {
    ".kt": kotlin_comment_lines,
    ".kts": kotlin_comment_lines,
    ".xml": xml_comment_lines,
    ".py": python_comment_lines,
    ".sh": shell_comment_lines,
}


def comment_lines(path: Path) -> list[int]:
    checker = CHECKERS.get(path.suffix)
    return checker(path.read_text(encoding="utf-8")) if checker else []


def tracked_files(root: Path) -> list[Path]:
    output = subprocess.run(["git", "ls-files"], cwd=root, capture_output=True, text=True, check=True).stdout
    return [root / name for name in output.splitlines() if Path(name).suffix in CHECKERS and (root / name).is_file()]


def violations(root: Path) -> list[str]:
    return [f"{path.relative_to(root)}:{line}" for path in tracked_files(root) for line in comment_lines(path)]


def main() -> int:
    found = violations(Path(__file__).resolve().parents[2])
    for item in found:
        print(item)
    if found:
        print(f"{len(found)} comments found; use names and tests instead.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
