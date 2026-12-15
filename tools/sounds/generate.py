"""New recordings of vanilla's own sounds that 1.12.2 does not have (Core's sound.ModernSounds plays the rest from
the game's files).

    python tools/sounds/generate.py

The files are 26.4's, by their hash in Mojang's object store: the same recordings as in the release that brought
them, about half the size.
"""
import hashlib
import os
import sys
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import assets  # noqa: E402

# Our path under sounds/ -> hash.
FILES = {
    # 1.13's close5 and close6, called close2 and close3 since 1.19.3.
    "block/wooden_door/close5": "7ec17a07c70a32a80c280f37e340bea8b53eb46a",
    "block/wooden_door/close6": "9ea710fe8e53c52667375c842145e1654c7c51ea",
    # entity.player.swim is liquid/swim5 to 18; the ones missing here are copied by the mobs' generators.
    "ambient/cave/cave19": "6277de504c0994f6a6b8deee42c03188fd8facc9",
    "liquid/heavy_splash": "c8c992df46642c5c27a8c713c6078a08da1693e2",
    "liquid/swim6": "11e7c4b42ab89941ee148bc84f10dfeee42c0925",
    "liquid/swim7": "fa138f9ab5a15dd9507b033c5948b1de357ed1f8",
    "liquid/swim8": "5fbcb419f46e58e1f5079abfa6099646a6f035e6",
    "liquid/swim13": "ef6e9421377a64e4b25d8f60da356a60a39c16a4",
    "liquid/swim18": "b511c74ca73f54d9e698f560fdf7762f9af92f16",
}

# Events of ours, by 26.4's names; "name" without a namespace is a file above.
EVENTS = {
    "entity.player.splash.high_speed": ("entity.generic.splash", [
        {"name": "liquid/heavy_splash"},
    ]),
}


def fetch(sha1):
    data = urllib.request.urlopen("https://resources.download.minecraft.net/%s/%s" % (sha1[:2], sha1)).read()
    if hashlib.sha1(data).hexdigest() != sha1:
        raise IOError("hash mismatch for " + sha1)
    return data


for path, sha1 in FILES.items():
    assets.write("sounds/%s.ogg" % path, fetch(sha1))

events = {}
for name, (subtitle, sounds) in EVENTS.items():
    events[name] = {"sounds": [dict(s, name="%s:%s" % (assets.MODID, s["name"])) for s in sounds],
                    "subtitle": "subtitles.%s.%s" % (assets.MODID, subtitle)}
if events:
    assets.merge_sounds("sounds", events)
    assets.merge_lang("sounds", sorted({"subtitles.%s.%s=%s" % (assets.MODID, sub, assets.VANILLA_LANG["subtitles." + sub])
                                        for sub, _ in EVENTS.values()}))
print("sounds: %d files, %d events" % (len(FILES), len(events)))
