#!/usr/bin/env python3
"""Builds the letter templates and the unit-test handwriting set.

Source: UJI Pen Characters (Version 2), F. Prat et al., UCI Machine Learning
Repository, CC BY 4.0.
https://archive.ics.uci.edu/ml/machine-learning-databases/uji-penchars/version2/ujipenchars2.txt

Usage: build_templates.py ujipenchars2.txt   (needs numpy; takes about a minute)

Templates come only from the "trn" writers and the test set only from the "tst"
writers, so the unit test measures accuracy on handwriting the app has not seen.
The maths must stay in step with Recognizer.kt.
"""
import pathlib
import sys

import numpy as np

N, PER_CASE, FAR = 32, 8, 0.25
ROOT = pathlib.Path(__file__).resolve().parent.parent / "app/src"


def load(path):
    out = []
    for line in open(path, encoding="utf-8"):
        line = line.strip()
        if line.startswith("WORD"):
            _, char, session = line.split()[:3]
            out.append((char, session, []))
        elif line.startswith("POINTS"):
            values = np.array(line.split("#")[1].split(), float)
            out[-1][2].append(values.reshape(-1, 2))
    return [s for s in out if s[0].isascii() and s[0].isalpha()]


def normalize(strokes):
    every = np.concatenate(strokes)
    size = max(np.ptp(every, axis=0).max(), 1e-6)
    strokes = [(s - every.min(0)) / size for s in strokes]
    lengths = [np.concatenate([[0], np.cumsum(np.hypot(*np.diff(s, axis=0).T))]) for s in strokes]
    starts = np.cumsum([0] + [c[-1] for c in lengths])
    points, tangents = [], []
    for pos in np.linspace(0, starts[-1], N):
        k = min(np.searchsorted(starts, pos, side="right") - 1, len(strokes) - 1)
        s, c = strokes[k], lengths[k]
        at = lambda u: np.array([np.interp(u, c, s[:, 0]), np.interp(u, c, s[:, 1])])
        u = min(pos - starts[k], c[-1])
        points.append(at(u))
        t = at(min(c[-1], u + 0.05)) - at(max(0, u - 0.05))
        length = np.hypot(*t)
        tangents.append(t / length if length > 1e-9 else [0, 0])
    points = np.array(points)
    return np.hstack([points - (points.min(0) + points.max(0)) / 2, tangents])


def distance(a, b):
    d = np.sqrt(((a[:, None, :2] - b[None, :, :2]) ** 2).sum(-1))
    cos = a[:, 2:] @ b[:, 2:].T
    order = np.abs(np.subtract.outer(np.arange(N), np.arange(N))) / N
    d = d + 0.5 * (1 - np.abs(cos)) + 0.4 * (1 - cos) / 2 + 0.6 * order
    return (d.min(0).mean() + d.min(1).mean()) / 2


def representatives(items):
    """Greedy k-medoids: indices of the PER_CASE samples that best cover all the others."""
    d = np.array([[distance(a, b) for b in items] for a in items])
    covered, chosen = np.full(len(items), FAR), []
    for _ in range(PER_CASE):
        j = np.maximum(covered[:, None] - d, 0).sum(0).argmax()
        chosen.append(j)
        covered = np.minimum(covered, d[:, j])
    return chosen


def main(path):
    samples = load(path)
    blob = bytearray()
    for char in sorted({s[0] for s in samples}):
        train = [(normalize(s[2]), len(s[2])) for s in samples if s[0] == char and s[1].startswith("trn")]
        for j in representatives([t for t, _ in train]):
            t, strokes = train[j]
            blob += bytes([ord(char.upper()), strokes])
            blob += np.rint(t * [254, 254, 127, 127]).astype(np.int8).tobytes()
    (ROOT / "main/res/raw/letters.bin").write_bytes(blob)

    lines = []
    for char, session, strokes in samples:
        if session.startswith("tst") and session.endswith("-01"):
            ink = ";".join(" ".join(str(int(v)) for v in s.ravel()) for s in strokes)
            lines.append(f"{char}\t{ink}\n")
    (ROOT / "test/resources/handwriting.tsv").write_text("".join(lines))
    print(f"{len(blob)} template bytes, {len(lines)} test drawings")


main(sys.argv[1])
