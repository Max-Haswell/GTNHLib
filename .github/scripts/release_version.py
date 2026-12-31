#!/usr/bin/env python3
"""Select the fork release tag for every supported push, regardless of commit wording.

The internal mod version is the release number: tag ``v18`` builds with
``modVersion = 18.0.0``. Pass ``--mod-version-file`` to rewrite that line in
the given properties file before the build.
"""

import argparse
import re
import subprocess
import sys
from pathlib import Path


TAG_PATTERN = re.compile(r"v([1-9][0-9]*)\Z")
MOD_VERSION_LINE = re.compile(r"^modVersion[ \t]*=.*$", re.MULTILINE)


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def numeric_tags(tags):
    return sorted(
        ((int(match.group(1)), tag) for tag in tags if (match := TAG_PATTERN.fullmatch(tag))),
        reverse=True,
    )


def select_tag(ref_type, ref_name, commit="HEAD"):
    if ref_type == "tag":
        return ref_name if TAG_PATTERN.fullmatch(ref_name) else None

    commit = git("rev-parse", "--verify", f"{commit}^{{commit}}")
    at_commit = numeric_tags(git("tag", "--points-at", commit, "--list", "v[0-9]*").splitlines())
    if at_commit:
        return at_commit[0][1]

    tags = numeric_tags(git("tag", "--list", "v[0-9]*").splitlines())
    latest = tags[0][0] if tags else 0
    return f"v{latest + 1}"


def internal_version_for_tag(tag):
    match = TAG_PATTERN.fullmatch(tag)
    if not match:
        raise ValueError(f"not a fork release tag: {tag}")
    return f"{match.group(1)}.0.0"


def sync_mod_version(properties_file, tag):
    """Rewrite the single ``modVersion`` line of ``properties_file`` to the tag's number."""
    path = Path(properties_file)
    text = path.read_text(encoding="utf-8")
    updated, replacements = MOD_VERSION_LINE.subn(
        f"modVersion = {internal_version_for_tag(tag)}", text
    )
    if replacements != 1:
        raise ValueError(f"{path} must contain exactly one modVersion line")
    if updated != text:
        path.write_text(updated, encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ref-type", required=True)
    parser.add_argument("--ref-name", required=True)
    parser.add_argument("--commit", default="HEAD")
    parser.add_argument(
        "--mod-version-file",
        help="properties file whose modVersion line is set to <release number>.0.0 for the selected tag",
    )
    args = parser.parse_args()
    tag = select_tag(args.ref_type, args.ref_name, args.commit)
    if tag is None:
        print(f"Ignoring tag {args.ref_name}: fork releases use v1, v2, ...", file=sys.stderr)
    elif args.mod_version_file:
        sync_mod_version(args.mod_version_file, tag)
    print(tag or "")


if __name__ == "__main__":
    main()
