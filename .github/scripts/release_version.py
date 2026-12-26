#!/usr/bin/env python3
"""Select the fork release tag for every supported push, regardless of commit wording."""

import argparse
import re
import subprocess
import sys


TAG_PATTERN = re.compile(r"v([1-9][0-9]*)\Z")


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


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ref-type", required=True)
    parser.add_argument("--ref-name", required=True)
    parser.add_argument("--commit", default="HEAD")
    args = parser.parse_args()
    tag = select_tag(args.ref_type, args.ref_name, args.commit)
    if tag is None:
        print(f"Ignoring tag {args.ref_name}: fork releases use v1, v2, ...", file=sys.stderr)
    print(tag or "")


if __name__ == "__main__":
    main()
