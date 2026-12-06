#!/usr/bin/env python3
# thought up by human, coded by ai
"""
Builds the app's own dark map style from the OpenFreeMap "liberty" style.

Colours are assigned per layer role (night-navigation look in the design-system
teal family) instead of inverting, so roads stay readable while riding.

Usage: python3 scripts/dunkler-kartenstil.py [liberty.json]
Without an argument the current liberty style is downloaded.
Output: app/src/main/assets/karte_dunkel.json
"""
import json
import sys
import urllib.request
from pathlib import Path

QUELLE = "https://tiles.openfreemap.org/styles/liberty"
ZIEL = Path(__file__).resolve().parent.parent / "app/src/main/assets/karte_dunkel.json"

# Palette (dark surfaces from the design system, muted road colours)
HINTERGRUND = "#0B1518"
WASSER = "#0A3440"
GRUEN = "#10291F"
WALD = "#0F2A20"
WOHNEN = "#111D21"
FLAECHE = "#142226"
GEBAEUDE = "#1B2B30"
GEBAEUDE_RAND = "#22363C"
STRASSE_KLEIN = "#2B3D43"
STRASSE_MITTEL = "#3B5057"
STRASSE_GROSS = "#56656A"
AUTOBAHN = "#7A6236"
RAND = "#081013"
WEG = "#33474D"
BAHN = "#3E4B50"
GRENZE = "#4F646B"
TEXT = "#C7D2D5"
TEXT_LEISE = "#8FA2A8"
TEXT_WASSER = "#6FB7C9"
HALO = "#0B1518"


def farbe_fuer(layer_id: str, eigenschaft: str):
    """Returns the new colour for a paint property, or None to keep it."""
    i = layer_id
    if eigenschaft == "text-halo-color":
        return HALO
    if eigenschaft == "text-color":
        if i.startswith("water") or "waterway" in i:
            return TEXT_WASSER
        if i.startswith(("poi", "highway-name", "road_shield", "highway-shield")):
            return TEXT_LEISE
        return TEXT
    if i == "background":
        return HINTERGRUND
    if i in ("water",) or i.startswith("waterway"):
        return WASSER
    if i.startswith("park"):
        return GRUEN
    if i.startswith("landcover_wood"):
        return WALD
    if i.startswith(("landcover_grass", "landcover_wetland", "landuse_pitch", "landuse_cemetery")):
        return GRUEN
    if i.startswith(("landcover_ice", "landcover_sand")):
        return FLAECHE
    if i.startswith("landuse_residential"):
        return WOHNEN
    if i.startswith(("landuse", "aeroway")):
        return FLAECHE
    if i.startswith("building"):
        return GEBAEUDE_RAND if eigenschaft == "fill-outline-color" else GEBAEUDE
    if i.startswith("boundary"):
        return GRENZE
    if i == "road_area_pattern":
        return None
    if "rail" in i:
        return BAHN
    if i.endswith("_casing"):
        return RAND
    if "path_pedestrian" in i:
        return WEG
    if "motorway" in i:
        return AUTOBAHN
    if "trunk_primary" in i:
        return STRASSE_GROSS
    if "secondary_tertiary" in i:
        return STRASSE_MITTEL
    if any(k in i for k in ("minor", "street", "service", "link", "track")):
        return STRASSE_KLEIN
    return None


def umfaerben(stil: dict) -> dict:
    for layer in stil["layers"]:
        paint = layer.setdefault("paint", {})
        if layer["type"] == "raster":
            paint["raster-brightness-max"] = 0.35
            paint["raster-saturation"] = -0.6
            continue
        for eigenschaft in list(paint):
            if not eigenschaft.endswith("color"):
                continue
            neu = farbe_fuer(layer["id"], eigenschaft)
            if neu is not None:
                paint[eigenschaft] = neu
        if layer["type"] == "symbol" and layer.get("layout", {}).get("icon-image"):
            paint["icon-opacity"] = 0.8
    stil["name"] = "Roller-Navi dunkel"
    return stil


def main():
    if len(sys.argv) > 1:
        stil = json.loads(Path(sys.argv[1]).read_text())
    else:
        with urllib.request.urlopen(QUELLE, timeout=30) as antwort:
            stil = json.load(antwort)
    ZIEL.parent.mkdir(parents=True, exist_ok=True)
    ZIEL.write_text(json.dumps(umfaerben(stil), ensure_ascii=False, separators=(",", ":")))
    print(f"geschrieben: {ZIEL}")


if __name__ == "__main__":
    main()
