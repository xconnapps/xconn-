#!/usr/bin/env python3
"""Bundle the full Qur'an text (Uthmani + tajweed markup) into the APK.

Ali, after 1.10.28: only As-Saffat's written text was fetched and no
other surah came. The written text depended on the network and on
per-surah caches, so a blocked/failed fetch (or a poisoned cache)
left every uncached surah without text. Radical fix: the complete
text ships inside the app, one asset file per surah
(app/src/main/assets/quran/NNN.tsv, lines: ayah<TAB>uthmani<TAB>tajweed),
validated here against the known ayah counts and verse keys, so every
surah's text is present offline for reading, the player, tracking and
the linked phone. Sources (v1.10.35, Ali: rely on a Saudi specialist centre):
the plain text column is the King Fahd Complex for the Printing
of the Holy Qur'an (Madinah) Hafs Unicode package v3.0 from its
official developer platform
(https://qurancomplex.gov.sa/quran-developer-platform,
package quran-data-hafs-3.0.zip, SHA-256
6d4b6b2b6a290bda1d8e3179bc6aab7d49f6faedd3f2d31f7d589d5e6e99f8f4),
ayah end markers stripped, shown letter for letter. The
Complex offers no machine-readable tajweed colour data, so the
tajweed column is Quran.com uthmani_tajweed markup used ONLY
as colour marks mapped onto the Complex text; its spelling is
never displayed. Run with the extracted KFGQPC JSON path as
argv[1]; tajweed markup is fetched from Quran.com.
"""
import json
import os
import subprocess
import sys

AYAH_COUNTS = [
    7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,
    112,78,118,64,77,227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,
    54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,96,29,22,24,13,
    14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,
    29,19,36,25,22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,
    11,8,3,9,5,4,7,3,6,3,5,4,5,6,
]
UA = "Mozilla/5.0 (Android TV) XconnNoorQuranTV/1.4"


def fetch(kind):
    url = f"https://api.quran.com/api/v4/quran/verses/{kind}"
    out = subprocess.check_output(
        ["curl", "-s", "-A", UA, "-H", "Accept: application/json", url],
        timeout=120)
    verses = json.loads(out)["verses"]
    by_key = {}
    for v in verses:
        by_key[v["verse_key"]] = v["text_" + kind].strip()
    return by_key


def main():
    import re
    rows = json.load(open(sys.argv[1], encoding="utf-8"))
    uthmani = {}
    for r in rows:
        txt = re.sub(r"\s*\u06dd[٠-٩]+$", "", r["aya_text_unicode"]).strip()
        uthmani[f"{r['sura_no']}:{r['aya_no']}"] = txt
    tajweed = fetch("uthmani_tajweed")
    assert len(uthmani) == 6236, len(uthmani)
    assert len(tajweed) == 6236, len(tajweed)
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                        "app", "src", "main", "assets", "quran")
    os.makedirs(root, exist_ok=True)
    total = 0
    for surah in range(1, 115):
        lines = []
        for ayah in range(1, AYAH_COUNTS[surah - 1] + 1):
            key = f"{surah}:{ayah}"
            u, t = uthmani[key], tajweed[key]
            assert u and t, key
            assert "\t" not in u and "\n" not in u, key
            assert "\t" not in t and "\n" not in t, key
            lines.append(f"{ayah}\t{u}\t{t}")
        path = os.path.join(root, f"{surah:03d}.tsv")
        with open(path, "w", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")
        total += os.path.getsize(path)
    print(f"wrote 114 surah files, {total} bytes total")


if __name__ == "__main__":
    sys.exit(main())
