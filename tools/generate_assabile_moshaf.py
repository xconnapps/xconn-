#!/usr/bin/env python3
"""Regenerate app/src/main/assets/assabile_moshaf.tsv.

Crawls the Assabile reciter index (ar.assabile.com/quran, 10 pages,
585 reciters) and every reciter page, extracting the mushaf subpage
links (/ <slug>/moshaf/<reading>) with their Arabic labels
(riwayah, style, surah count, note). The app expands each subpage
into its own selectable recitation (v1.10.26, Ali: add ALL of a
reciter's readings/riwayahs on Assabile as separate recitations).

First run 2026-12-28: 249 subpages across 110 reciters;
translated readings excluded since v1.10.46 (Ali), leaving 221.
Uses curl (the site truncates urllib reads) with modest parallelism.
"""
import html
import os
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app/src/main/assets/assabile_moshaf.tsv")


def fetch(url):
    return subprocess.run(
        ["curl", "-sL", "--retry", "2", "-A", "Mozilla/5.0", url],
        capture_output=True, timeout=120).stdout.decode("utf-8", "ignore")


def main():
    slugs = []
    for page in range(1, 11):
        h = fetch("https://ar.assabile.com/quran?page=%d" % page)
        for slug, name in re.findall(r'<a href="/([a-z0-9-]+)">\s*<b>([^<]+)</b>', h):
            if slug not in slugs:
                slugs.append(slug)
    print("reciters:", len(slugs), file=sys.stderr)
    if len(slugs) < 500:
        sys.exit("index crawl incomplete; refusing to overwrite catalog")

    def subpages(slug):
        h = fetch("https://ar.assabile.com/" + slug)
        rows, seen = [], set()
        pat = re.compile(r'<a[^>]+href="(/' + re.escape(slug)
                         + r'/moshaf/[^"]+)"[^>]*>(.*?)</a>', re.S)
        for m in pat.finditer(h):
            path, inner = m.group(1), m.group(2)
            if path in seen or "translated" in path:
                # v1.10.46 (Ali): no translated readings.
                continue
            seen.add(path)
            label = html.unescape(re.sub(r"<[^>]+>", " ", inner))
            label = re.sub(r"\s+", " ", label).strip()
            rows.append((slug, path, label))
        return rows

    rows = []
    with ThreadPoolExecutor(max_workers=8) as ex:
        for part in ex.map(subpages, slugs):
            rows.extend(part)
    print("subpages:", len(rows),
          "reciters with subpages:", len({r[0] for r in rows}),
          file=sys.stderr)
    if len(rows) < 200:
        sys.exit("subpage crawl incomplete; refusing to overwrite catalog")
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("# Assabile mushaf subpages (all readings/riwayahs), "
                "crawled 2026-12-28\n")
        f.write("# slug\tpath\tlabel (riwayah, style, surah count, note)\n")
        for slug, path, label in rows:
            f.write("%s\t%s\t%s\n" % (slug, path, label))
    print("wrote", OUT, file=sys.stderr)


if __name__ == "__main__":
    main()
