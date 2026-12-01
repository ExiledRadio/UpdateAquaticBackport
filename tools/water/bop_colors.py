"""Biomes O' Plenty's own water and underwater fog colors, from modern BoP, for BoP 1.12's biome ids.

Reads BoP's GitHub source archives (codeload zips, downloaded into --zips when missing), newest first, and takes
each biome's colors from the newest version that still has it:

  * 1.19.3 and later: the generated worldgen/biome/<name>.json (effects.water_color, effects.water_fog_color, or 26.x's
    attributes "minecraft:visual/water_fog_color"),
  * 1.18.1 and 1.19.2: BOPOverworldBiomes / BOPNetherBiomes methods, resolved through their biome(...) overloads,
  * 1.16.5: each *Biome.java class's waterColor(...) / waterFogColor(...), named through ModBiomes.

The 1.12 ids come from the BOP-1.12.x-7.0.x ModBiomes (fields assigned from register*Biome) and are checked against
the 7.0.1.2445 jar given with --jar. A 1.12 id that has the same name in modern BoP takes it; RENAMED maps the
rest by hand. Writes src/main/java/.../water/BopWaterColors.java and prints the unmatched ids.

    python -I tools/water/bop_colors.py --zips G:/VBPTest/bop-modern-src/zips --jar <BoP 1.12 jar>
"""
import argparse
import io
import json
import os
import re
import sys
import urllib.request
import zipfile

# Newest first. Each is a branch or tag of github.com/Glitchfiend/BiomesOPlenty.
REFS = ["26.3", "1.21.11", "1.21.1", "1.20.6", "1.20.1", "BOP-1.20-18.x.x", "BOP-1.19.4-17.3.x",
        "BOP-1.19.x-17.x.x", "1.18.1-15.0.0", "BOP-1.16.4-13.x.x"]
REF_112 = "BOP-1.12.x-7.0.x"

# 1.12 id -> modern name, matched by hand (same biome, renamed or split later).
RENAMED = {
    "lavender_fields": "lavender_field",
    "mangrove": "bayou_mangrove",
    "tropical_island": "tropics",
    "tropical_rainforest": "rainforest",
    "white_beach": "tropic_beach",
    "flower_field": "flower_meadow",
    "bamboo_forest": "bamboo_grove",
    "moor": "highland_moor",
    "overgrown_cliffs": "rainforest_cliffs",
}

DEFAULT = (0x3F76E4, 0x050533)


def archive(zips, ref):
    path = os.path.join(zips, ref + ".zip")
    if not os.path.exists(path):
        url = "https://codeload.github.com/Glitchfiend/BiomesOPlenty/zip/" + ref
        print("downloading", url, file=sys.stderr)
        with urllib.request.urlopen(url) as r, open(path, "wb") as f:
            f.write(r.read())
    return zipfile.ZipFile(path)


def color(v):
    if isinstance(v, str):
        return int(v.lstrip("#"), 16)
    return int(v)


def jnum(s):
    s = s.strip()
    return int(s, 16) if s.lower().startswith("0x") else int(s)


def from_json(z):
    out = {}
    for n in z.namelist():
        m = re.search(r"data/biomesoplenty/worldgen/biome/([a-z0-9_]+)\.json$", n)
        if not m:
            continue
        d = json.loads(z.read(n))
        eff = d.get("effects", {})
        attrs = d.get("attributes", {})
        water = eff.get("water_color")
        fog = eff.get("water_fog_color", attrs.get("minecraft:visual/water_fog_color"))
        if water is None:
            continue
        out[m.group(1)] = (color(water), color(fog) if fog is not None else DEFAULT[1])
    return out


def split_args(s):
    depth, cur, out = 0, "", []
    for ch in s:
        if ch in "([{":
            depth += 1
        elif ch in ")]}":
            depth -= 1
        if ch == "," and depth == 0:
            out.append(cur.strip())
            cur = ""
        else:
            cur += ch
    if cur.strip():
        out.append(cur.strip())
    return out


def call_args(src, start):
    """The argument list of the call whose '(' is at src[start]."""
    depth = 0
    for i in range(start, len(src)):
        if src[i] == "(":
            depth += 1
        elif src[i] == ")":
            depth -= 1
            if depth == 0:
                return split_args(src[start + 1:i])
    raise ValueError("unbalanced call")


def from_118(z):
    """1.18.1: ModBiomes registers BOPBiomes.X with BOP*Biomes.method(); each method returns a biome(...) overload."""
    names = [n for n in z.namelist() if re.search(r"/common/biome/BOP(Overworld|Nether)Biomes\.java$", n)]
    reg = z.read(next(n for n in z.namelist() if n.endswith("/src/main/java/biomesoplenty/init/ModBiomes.java"))).decode()
    api = z.read(next(n for n in z.namelist() if n.endswith("/api/biome/BOPBiomes.java"))).decode()
    keys = dict(re.findall(r'ResourceKey<Biome> ([A-Z_]+) = register[A-Za-z]*\("([a-z_]+)"', api))
    out = {}
    for n in names:
        src = z.read(n).decode()
        # Overloads: name + argument count -> (water index, fog index) or None for the default colors.
        overloads = {}
        for m in re.finditer(r"private static Biome (\w+)\(([^)]*)\)", src):
            params = [p.split()[-1] for p in split_args(m.group(2))]
            idx = (params.index("waterColor"), params.index("waterFogColor")) if "waterColor" in params else None
            overloads[(m.group(1), len(params))] = idx
        cls = re.search(r"(BOP\w+Biomes)\.java$", n).group(1)
        for key, method, args in re.findall(r"registerBiome\(BOPBiomes\.([A-Z_]+), (?:\(\) -> )?" + cls + r"\.(\w+)\(([^)]*)\)\)", reg):
            body = re.search(r"public static Biome " + method + r"\([^)]*\)\s*\{(.*?)\n    \}", src, re.S).group(1)
            w = re.search(r"\.waterColor\(([0-9xA-Fa-f]+)\)", body)
            f = re.search(r"\.waterFogColor\(([0-9xA-Fa-f]+)\)", body)
            if w and f:
                # Built in place (the nether biomes).
                out[keys[key]] = (jnum(w.group(1)), jnum(f.group(1)))
                continue
            ret = re.search(r"return (\w+)\(", body)
            a = call_args(body, ret.end() - 1)
            idx = overloads[(ret.group(1), len(a))]
            if idx is None:
                out[keys[key]] = DEFAULT
                continue
            w, f = a[idx[0]], a[idx[1]]
            if "?" in w or "?" in f:
                # coniferousForest(isSnowy): pick the branch the call passes.
                flag = args.strip() == "true"
                pick = lambda e: jnum(re.search(r"\?\s*([0-9xA-Fa-f]+)\s*:\s*([0-9xA-Fa-f]+)", e).group(1 if flag else 2)) \
                    if "?" in e else jnum(e)
                out[keys[key]] = (pick(w), pick(f))
            else:
                out[keys[key]] = (jnum(w), jnum(f))
    return out


def from_116(z):
    reg = z.read(next(n for n in z.namelist() if n.endswith("/biomesoplenty/init/ModBiomes.java"))).decode()
    classes = dict(re.findall(r"register\w*Biome\(new (\w+)\(\), \"([a-z_]+)\"\)", reg))
    out = {}
    for n in z.namelist():
        m = re.search(r"/biome/(?:overworld|nether)/(\w+)\.java$", n)
        if not m or m.group(1) not in classes:
            continue
        src = z.read(n).decode()
        w = re.search(r"\.waterColor\(([0-9xA-Fa-f]+)\)", src)
        f = re.search(r"\.waterFogColor\(([0-9xA-Fa-f]+)\)", src)
        if w and f:
            out[classes[m.group(1)]] = (jnum(w.group(1)), jnum(f.group(1)))
    return out


def ids_112(zips, jar):
    z = archive(zips, REF_112)
    src = z.read(next(n for n in z.namelist() if n.endswith("/common/init/ModBiomes.java"))).decode()
    # *_extension entries are BoP's settings for vanilla biomes, not biomes of its own.
    ids = [i for i in re.findall(r"^\s+([a-z_]+) = register\w*Biome\(", src, re.M) if not i.endswith("_extension")]
    if jar:
        data = b""
        with zipfile.ZipFile(jar) as j:
            for n in j.namelist():
                if n.endswith(".class") and ("ModBiomes" in n or "BOPBiomes" in n):
                    data += j.read(n)
        missing = [i for i in ids if i.encode() not in data]
        if missing:
            sys.exit("ids not in the jar's ModBiomes/BOPBiomes: %s" % missing)
    return ids


JAVA = """package com.exiledradio.updateaquaticbackport.water;

/**
 * Biomes O' Plenty's own water and underwater fog colors, from modern BoP, for BoP 1.12's biome ids. Generated by
 * {{@code tools/water/bop_colors.py}}; do not edit by hand.
 */
final class BopWaterColors {{

    private BopWaterColors() {{
    }}

    /** {{biome path, water, fog}}: each BoP 1.12 biome with a modern counterpart, and where its colors came from. */
    static final Object[][] TABLE = {{
{rows}
    }};
}}
"""


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--zips", required=True)
    ap.add_argument("--jar")
    ap.add_argument("--out", default=os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "java", "com",
                                                  "exiledradio", "updateaquaticbackport", "water", "BopWaterColors.java"))
    a = ap.parse_args()
    os.makedirs(a.zips, exist_ok=True)

    modern, source = {}, {}
    for ref in REFS:
        z = archive(a.zips, ref)
        got = from_116(z) if ref.startswith("BOP-1.16") else from_json(z) or from_118(z)
        print("%-20s %3d biomes" % (ref, len(got)), file=sys.stderr)
        for k, v in got.items():
            if k not in modern:
                modern[k], source[k] = v, ref

    rows, unmatched, renamed = [], [], []
    for i in ids_112(a.zips, a.jar):
        name = RENAMED.get(i, i)
        if name not in modern:
            unmatched.append(i)
            continue
        if name != i:
            renamed.append("%s -> %s" % (i, name))
        w, f = modern[name]
        rows.append('            {"%s", 0x%06X, 0x%06X}, // %s %s' % (i, w, f, name, source[name]))
    with open(a.out, "w", encoding="utf-8", newline="\n") as f:
        f.write(JAVA.format(rows="\n".join(rows)))
    print("wrote %d biomes to %s" % (len(rows), os.path.normpath(a.out)))
    print("renamed (by hand): " + ", ".join(renamed))
    print("no modern counterpart: " + ", ".join(unmatched))


if __name__ == "__main__":
    main()
