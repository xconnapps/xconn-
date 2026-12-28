#!/usr/bin/env python3
"""Generate the offline city database asset from GeoNames dumps.

Tiers (balance of depth vs APK size / receiver memory):
  1. Worldwide: every GeoNames cities5000 place (all countries).
  2. Arab countries (22): EVERY populated place (cities, towns and
     villages, feature codes PPLC/PPLA*/PPL/PPLL/PPLS) from the
     per-country dumps, regardless of recorded population.
  3. Other Islamic-focus countries: governorate/province seats
     (PPLC/PPLA*) at any population plus places with pop >= 500.
Sections of cities (PPLX), farms (PPLF), historical/abandoned places
and settlements (STLMT) are excluded.

Output: app/src/main/assets/cities.dat = gzip TSV.
  line 1: #C <tab> code|arabic|english|french ; ...
  line 2: #T <tab> timezone ; ...
  rows:   searchKey \t nameAr \t nameEn \t admin1 \t lat \t lon \t
          tzIndex \t countryIndex \t population
Source data: GeoNames (CC BY 4.0), https://www.geonames.org/
"""
import gzip, os, re, sys, unicodedata, zipfile
from babel import Locale

SRC = sys.argv[1] if len(sys.argv) > 1 else "/tmp/cities"
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main",
                   "assets", "cities.dat")

ARAB = "SA YE OM AE QA BH KW IQ SY LB JO PS EG LY TN DZ MA MR SD DJ SO KM".split()
ISLAMIC = ("TR IR PK IN BD ID MY AF KZ UZ AZ BA AL NG SN ML TJ KG TM MV BN "
           "BF NE TD GM GN MZ").split()
KEEP = {"PPLC", "PPLA", "PPLA2", "PPLA3", "PPLA4", "PPLA5",
        "PPL", "PPLL", "PPLS"}
SEATS = {"PPLC", "PPLA", "PPLA2", "PPLA3", "PPLA4", "PPLA5"}

AR_COUNTRY_OVERRIDE = {
    "SA": "السعودية", "AE": "الإمارات", "US": "أمريكا", "GB": "بريطانيا",
    "PS": "فلسطين", "OM": "عُمان", "SY": "سوريا", "LY": "ليبيا",
    "IR": "إيران", "TR": "تركيا", "RU": "روسيا", "KR": "كوريا الجنوبية",
    "KP": "كوريا الشمالية", "CZ": "التشيك", "MM": "ميانمار",
    "CI": "ساحل العاج", "CD": "الكونغو الديمقراطية", "CG": "الكونغو",
    "LA": "لاوس", "VN": "فيتنام", "MD": "مولدوفا", "MK": "مقدونيا الشمالية",
    "SZ": "إسواتيني", "CV": "الرأس الأخضر", "ST": "ساو تومي وبرينسيب",
    "TL": "تيمور الشرقية", "BN": "بروناي", "VA": "الفاتيكان",
}

AR_NAME_OVERRIDE = {
    ("Tehran", "IR"): "طهران", ("Istanbul", "TR"): "إسطنبول",
    ("Male", "MV"): "ماليه", ("Conakry", "GN"): "كوناكري",
    ("Ashgabat", "TM"): "عشق آباد", ("Hyderabad", "IN"): "حيدر آباد",
    ("Islamabad", "PK"): "إسلام آباد", ("Astana", "KZ"): "أستانا",
    ("Makkah", "SA"): "مكة المكرمة", ("Al Madinah al Munawwarah", "SA"): "المدينة المنورة",
}

def norm(s):
    if not s:
        return ""
    out = []
    for ch in s:
        o = ord(ch)
        if 0x064B <= o <= 0x0652 or o in (0x0640, 0x0670):
            continue
        if ch in "إأآٱ":
            ch = "ا"
        elif ch == "ة":
            ch = "ه"
        elif ch == "ى":
            ch = "ي"
        elif ch == "ؤ":
            ch = "و"
        elif ch == "ئ":
            ch = "ي"
        out.append(ch)
    s = "".join(out).lower()
    s = unicodedata.normalize("NFKD", s)
    s = "".join(c for c in s if not unicodedata.combining(c))
    return s.strip()

BAD_AR = set("پچگژٹڈڑےھہۃۂکیۀ")  # Persian/Urdu-specific letters
def arabic_name(alternates, fallback):
    best = None
    for cand in alternates.split(","):
        cand = cand.strip()
        if not cand or any(c in BAD_AR for c in cand):
            continue
        if not any("\u0600" <= c <= "\u06FF" for c in cand):
            continue
        if any(c.isascii() and c.isalpha() for c in cand):
            continue
        # Prefer the common Arabic name: definite article and ة ending
        # score better; otherwise shorter usually = the common name.
        score = len(cand)
        if cand.startswith("ال"):
            score -= 3
        if cand.endswith("ة"):
            score -= 2
        if " " in cand:
            score += 1
        if best is None or score < best[0]:
            best = (score, cand)
    return best[1] if best else fallback

# --- reference tables -------------------------------------------------
admin1 = {}
with open(os.path.join(SRC, "admin1.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.rstrip("\n").split("\t")
        if len(p) >= 2:
            admin1[p[0]] = p[1]

country_en = {}
with open(os.path.join(SRC, "countryInfo.txt"), encoding="utf-8") as f:
    for line in f:
        if line.startswith("#"):
            continue
        p = line.rstrip("\n").split("\t")
        if len(p) >= 5 and p[0]:
            country_en[p[0]] = p[4]

ar_loc, fr_loc = Locale("ar"), Locale("fr")
def country_names(code):
    en = country_en.get(code, code)
    ar = AR_COUNTRY_OVERRIDE.get(code) or ar_loc.territories.get(code, en)
    fr = fr_loc.territories.get(code, en)
    return ar, en, fr

# --- collect places ---------------------------------------------------
places = {}   # geonameid -> dict
def add(p, tier):
    gid = p[0]
    if gid in places:
        return
    try:
        lat, lon = float(p[4]), float(p[5])
        pop = int(p[14] or 0)
    except ValueError:
        return
    if not (-90 <= lat <= 90 and -180 <= lon <= 180) or not p[17]:
        return
    name_en = p[2] or p[1]
    ar = arabic_name(p[3], name_en).replace("\u200c", " ")
    ar = AR_NAME_OVERRIDE.get((name_en, p[8]), ar)
    places[gid] = dict(
        ar=ar, en=name_en,
        admin=admin1.get(p[8] + "." + p[10], "") if p[10] else "",
        lat=lat, lon=lon, tz=p[17], cc=p[8], pop=pop, tier=tier)

# Tier 1: worldwide cities5000
with open(os.path.join(SRC, "cities5000.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.rstrip("\n").split("\t")
        if len(p) >= 18:
            add(p, 1)
world_count = len(places)

def country_rows(cc):
    z = zipfile.ZipFile(os.path.join(SRC, cc + ".zip"))
    name = [n for n in z.namelist()
            if n.endswith(".txt") and "readme" not in n][0]
    for line in z.open(name):
        p = line.decode("utf-8").rstrip("\n").split("\t")
        if len(p) >= 18 and p[6] == "P" and p[7] in KEEP:
            yield p

# Tier 2: Arab countries, every populated place
for cc in ARAB:
    for p in country_rows(cc):
        add(p, 2)
arab_count = len(places)

# Tier 3: Islamic-focus countries, seats + pop >= 500
for cc in ISLAMIC:
    for p in country_rows(cc):
        if p[7] in SEATS or int(p[14] or 0) >= 500:
            add(p, 3)

# Dedupe near-identical entries (same name+province within ~1km),
# keeping the largest population record.
seen = {}
for r in sorted(places.values(), key=lambda r: -r["pop"]):
    k = (r["cc"], r["admin"], norm(r["en"]), round(r["lat"], 2), round(r["lon"], 2))
    if k not in seen:
        seen[k] = r
rows = sorted(seen.values(), key=lambda r: (r["cc"], r["admin"], r["en"]))
print("after dedupe: %d" % len(rows))
countries = sorted({r["cc"] for r in rows})
tzs = sorted({r["tz"] for r in rows})
cidx = {c: i for i, c in enumerate(countries)}
tidx = {t: i for i, t in enumerate(tzs)}

admins = sorted({r["admin"] for r in rows if r["admin"]})
aidx = {a: i for i, a in enumerate(admins)}
def b36(n):
    d = "0123456789abcdefghijklmnopqrstuvwxyz"
    if n == 0:
        return "0"
    out = ""
    while n:
        out = d[n % 36] + out
        n //= 36
    return out
lines = []
lines.append("#C\t" + ";".join(
    "%s|%s|%s|%s" % ((c,) + country_names(c)) for c in countries))
lines.append("#T\t" + ";".join(tzs))
lines.append("#A\t" + ";".join(admins))
for r in rows:
    key = norm(r["ar"]) + " " + norm(r["en"])
    ar = "" if r["ar"] == r["en"] else r["ar"]
    lines.append("\t".join([
        key, ar, r["en"],
        str(aidx[r["admin"]]) if r["admin"] else "",
        b36(round((r["lat"] + 90) * 10000)),
        b36(round((r["lon"] + 180) * 10000)),
        str(tidx[r["tz"]]), str(cidx[r["cc"]]),
        str(min(9, len(str(r["pop"])) - 1)) if r["pop"] else "0"]))

raw = ("\n".join(lines) + "\n").encode("utf-8")
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with gzip.open(OUT, "wb", compresslevel=9) as f:
    f.write(raw)

print("worldwide tier: %d" % world_count)
print("after Arab villages tier: %d" % arab_count)
print("total places: %d" % len(rows))
print("countries: %d  timezones: %d" % (len(countries), len(tzs)))
print("raw bytes: %d  gz bytes: %d" % (len(raw), os.path.getsize(OUT)))
for probe in ("Riyadh", "Sanaa", "Cairo", "Istanbul", "Tehran", "Karachi",
              "Jakarta", "Kuala Lumpur", "Sarajevo", "Tirana", "Lagos",
              "Dakar", "Makkah", "Al Qatif", "Qatif"):
    hits = [r for r in rows if r["en"] == probe]
    for r in hits[:2]:
        print(probe, "->", r["ar"], r["cc"], r["admin"], r["lat"], r["lon"], r["tz"])
