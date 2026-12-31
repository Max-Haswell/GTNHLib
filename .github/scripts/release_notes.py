#!/usr/bin/env python3
"""Render the fork's Russian GitHub release notes from commits or a curated list.

Release layout, following the v14 release: title `GTNHLib - vN`; body sections
`### Внесённые изменения` (a numbered table of changes with commit links), a `---`
separator, then `### Установка` with the three installation steps.
"""

import argparse
import json
import re
import subprocess
from pathlib import Path


TAG_PATTERN = re.compile(r"v([1-9][0-9]*)\Z")
NOTE_PATTERN = re.compile(r"^Release-Notes?:\s*(.+)$", re.IGNORECASE)
CURATED_DIRECTORY = Path(__file__).resolve().parent.parent / "release-notes"


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def commit_for(ref):
    return git("rev-parse", "--verify", f"{ref}^{{commit}}")


def is_ancestor(older, newer):
    result = subprocess.run(
        ["git", "merge-base", "--is-ancestor", older, newer],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        check=False,
    )
    return result.returncode == 0


def previous_tag(tag, commit):
    number = int(TAG_PATTERN.fullmatch(tag).group(1))
    tags = []
    for candidate in git("tag", "--list", "v[0-9]*").splitlines():
        match = TAG_PATTERN.fullmatch(candidate)
        if match and int(match.group(1)) < number:
            tags.append((int(match.group(1)), candidate))
    for _, candidate in sorted(tags, reverse=True):
        if is_ancestor(commit_for(f"refs/tags/{candidate}"), commit):
            return candidate
    return None


def descriptions_for(commit, subject):
    # Every Release-Notes trailer is its own change in the table, so one commit that bundles
    # several changes lists each of them instead of collapsing into its subject line
    notes = []
    for line in git("show", "-s", "--format=%b", commit).splitlines():
        note = NOTE_PATTERN.fullmatch(line.strip())
        if note:
            notes.append(note.group(1).strip())
    return notes or [subject.replace("[skip release]", "").strip()]


def changes_for(tag, commit, curated_directory=CURATED_DIRECTORY):
    curated = curated_directory / f"{tag}.json"
    if curated.is_file():
        entries = json.loads(curated.read_text(encoding="utf-8"))
        changes = []
        for entry in entries:
            ref = entry["commit"]
            sha = ref.lower() if re.fullmatch(r"[0-9a-fA-F]{40}", ref) else commit_for(ref)
            changes.append((sha, entry["description"]))
        return changes

    previous = previous_tag(tag, commit)
    if previous:
        revision = f"{commit_for(f'refs/tags/{previous}')}..{commit}"
        output = git("log", "--no-merges", "--reverse", "--format=%H%x09%s", revision)
    else:
        output = git("log", "--no-merges", "-1", "--format=%H%x09%s", commit)
    if not output:
        output = git("log", "-1", "--format=%H%x09%s", commit)

    changes = []
    for line in output.splitlines():
        sha, subject = line.split("\t", 1)
        for description in descriptions_for(sha, subject):
            changes.append((sha, description))
    return changes


def markdown(text):
    return re.sub(r"([\\|`*_\[\]<>])", r"\\\1", " ".join(text.split()))


def render(tag, repository, server, changes):
    base = f"{server.rstrip('/')}/{repository}"
    asset = f"GTNHLib-{tag}.jar"
    lines = [
        "### Внесённые изменения",
        "",
        "| # | Описание изменения | Коммит |",
        "| --- | --- | --- |",
    ]
    for index, (sha, description) in enumerate(changes, 1):
        lines.append(f"| {index} | {markdown(description)} | [`{sha[:7]}`]({base}/commit/{sha}) |")
    lines.extend(
        [
            "",
            "---",
            "",
            "### Установка",
            "",
            f"1. Скачайте [**{asset}**]({base}/releases/download/{tag}/{asset}) из раздела с файлами релиза ниже.",
            "2. Установите Minecraft **1.7.10** с **Forge 10.13.4.1614** и [UniMixins 0.1.23 или новее](https://github.com/Max-Haswell/UniMixins/tree/arena%2F0cecca00-unimixins), если они ещё не установлены. Для UniMixins нужен файл `unimixins-all` (не `-dev`).",
            f"3. Поместите `{asset}` в папку `mods` клиента или сервера. При обновлении удалите старую версию GTNHLib и перезапустите игру или сервер.",
        ]
    )
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tag", required=True)
    parser.add_argument("--repository", required=True, help="GitHub owner/repository")
    parser.add_argument("--server", default="https://github.com")
    args = parser.parse_args()
    if not TAG_PATTERN.fullmatch(args.tag):
        parser.error("tag must be v1, v2, ...")
    commit = commit_for(f"refs/tags/{args.tag}")
    print(render(args.tag, args.repository, args.server, changes_for(args.tag, commit)), end="")


if __name__ == "__main__":
    main()
