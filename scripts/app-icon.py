#!/usr/bin/env python3
# thought up by human, coded by ai
"""
Generates the adaptive app icon (variant B1 scooter on background H2) as
Android VectorDrawables. Shapes are designed on a 48-unit grid that maps to the
visible 72-unit centre of the 108-unit adaptive-icon viewport; gradients use absolute coordinates because
VectorDrawable has no objectBoundingBox units.

Usage: python3 scripts/app-icon.py
Output: app/src/main/res/drawable/ic_launcher_{hintergrund,vordergrund,monochrom}.xml
"""
from pathlib import Path

WURZEL = Path(__file__).resolve().parent.parent
RES = WURZEL / "app/src/main/res/drawable"

# --- helpers ---------------------------------------------------------------

def kreis(cx, cy, r):
    return f"M{cx - r},{cy} a{r},{r} 0 1,0 {2 * r},0 a{r},{r} 0 1,0 {-2 * r},0 Z"


def ellipse(cx, cy, rx, ry):
    return f"M{cx - rx},{cy} a{rx},{ry} 0 1,0 {2 * rx},0 a{rx},{ry} 0 1,0 {-2 * rx},0 Z"


def farbe(hexwert, alpha=1.0):
    """#RRGGBB + alpha -> Android #AARRGGBB."""
    return f"#{round(alpha * 255):02X}{hexwert.lstrip('#').upper()}"


def linear(x1, y1, x2, y2, stops):
    return ("linear", (x1, y1, x2, y2), stops)


def radial(cx, cy, r, stops):
    return ("radial", (cx, cy, r), stops)


def senkrecht(y1, y2, stops, x=24):
    return linear(x, y1, x, y2, stops)


def waagrecht(x1, x2, stops, y=24):
    return linear(x1, y, x2, y, stops)


# Colour stops (offset, colour, alpha)
LACK = [(0, "#5FD0D8", 1), (0.45, "#1AA3AD", 1), (0.8, "#0F7A84", 1), (1, "#0A555D", 1)]
SAEULE = [(0, "#0C6870", 1), (0.35, "#6FD6DD", 1), (1, "#138C96", 1)]
GLANZ = [(0, "#FFFFFF", 0.9), (1, "#FFFFFF", 0)]
LEDER = [(0, "#6B4A3A", 1), (0.3, "#4A2F24", 1), (1, "#241510", 1)]
REIFEN = [(0.6, "#1A1F21", 1), (0.85, "#2E3538", 1), (1, "#0A0D0E", 1)]
FELGE = [(0, "#FFFFFF", 1), (0.45, "#C9D3D6", 1), (1, "#5E6B70", 1)]
CHROM = [(0, "#FFFFFF", 1), (0.5, "#8E9DA2", 1), (1, "#E3EAEC", 1)]
LICHT = [(0, "#FFFFFF", 1), (0.5, "#FFF1C2", 1), (1, "#D9B45C", 1)]
SCHILD_IN = [(0, "#FFFFFF", 1), (1, "#E1E7E9", 1)]
SCHILD_RING = [(0, "#EE5F82", 1), (1, "#B23453", 1)]
BODEN = [(0, "#011417", 0.45), (1, "#011417", 0)]
HELL = [(0, "#FFFFFF", 1), (1, "#EEF5F6", 1)]
ZIFFER = "#0B3B4A"

# --- motif (48-unit coordinates) ------------------------------------------
# Each element: dict(d=path, fill=colour|gradient, stroke=..., width=..)

ROLLER = [
    # ground shadow: a circle squashed vertically by its own group
    dict(gruppe=dict(pivotX=24.5, pivotY=41.5, scaleY=3 / 21),
         d=kreis(24.5, 41.5, 21), fill=radial(24.5, 41.5, 21, BODEN)),
    dict(d=kreis(12, 36, 5.6), fill=radial(12, 36, 5.6, REIFEN)),
    dict(d=kreis(12, 36, 3), fill=radial(11.1, 34.8, 4.8, FELGE)),
    dict(d=kreis(12, 36, 0.9), fill="#4A565A"),
    dict(d=kreis(37, 36, 5.6), fill=radial(37, 36, 5.6, REIFEN)),
    dict(d=kreis(37, 36, 3), fill=radial(36.1, 34.8, 4.8, FELGE)),
    dict(d=kreis(37, 36, 0.9), fill="#4A565A"),
    dict(d="M14,32.6 H31 V34.2 H14 Z", fill="#1E2628"),
    dict(d="M29.4,32.5 L33.5,15.2 H37 L34.5,32.5 Z", fill=waagrecht(29.4, 37, SAEULE)),
    dict(d="M30.2,36.5 C30.2,31.8 33.2,29.6 37,29.6 C40.8,29.6 43.8,31.8 43.8,36.5 H42 "
           "C42,33 39.9,31.4 37,31.4 C34.1,31.4 32,33 32,36.5 Z", fill=senkrecht(29.6, 36.5, LACK)),
    dict(d="M4.6,32.4 C4.6,25.4 9.4,21.6 16,21.6 H24.6 C25.6,26.4 27.7,29.6 31.3,31.6 "
           "L31.3,33.4 H4.6 Z", fill=senkrecht(21.6, 33.4, LACK)),
    dict(d="M7,28.6 C8.6,25.2 11.8,23.3 16.2,23.2 H23.4 C23.7,24.2 24,25 24.4,25.8 "
           "C20,25.4 13,25.6 7,28.6 Z", fill=senkrecht(23.2, 28.6, GLANZ)),
    dict(d="M8.8,21.6 C8.8,19 10.6,17.6 13.4,17.6 H23.4 C25.6,17.6 25.8,21.6 23.4,21.6 Z",
         fill=senkrecht(17.6, 21.6, LEDER)),
    dict(nur_farbig=True, d="M33.6,14.6 L32.8,11.4", stroke=senkrecht(11.4, 14.6, CHROM), width=1.1),
    dict(nur_farbig=True, d=ellipse(32.6, 10.8, 1.5, 1.1), fill=senkrecht(9.7, 11.9, CHROM)),
    dict(nur_farbig=True, d="M31.4,13.4 H40", stroke=senkrecht(12.3, 14.5, CHROM), width=2.2),
    dict(nur_farbig=True, d="M38.6,13.4 H40.4", stroke="#1A1F21", width=2.4),
    dict(d=kreis(37.9, 17, 1.9), fill=radial(37.52, 16.62, 2.28, LICHT)),
]

# "45" drawn as strokes (VectorDrawable cannot render text)
ZIFFERN = [
    "M35.7,15 V9.6 L33.6,13.3 H36.6",
    "M40.3,9.6 H38.1 L37.8,12.1 C38.2,11.85 38.7,11.7 39.1,11.7 C40,11.7 40.6,12.4 40.6,13.3 "
    "C40.6,14.3 39.9,15 38.9,15 C38.3,15 37.8,14.75 37.5,14.3",
]
SCHILD = [
    dict(d=kreis(37, 12, 7.9), fill=senkrecht(4.1, 19.9, SCHILD_RING, x=37)),
    dict(d=kreis(37, 12, 5.7), fill=radial(35.632, 9.948, 9.12, SCHILD_IN)),
] + [dict(d=z, stroke=ZIFFER, width=0.95) for z in ZIFFERN]

ROLLER_LAGE = dict(translateX=6.6, translateY=7.8, scaleX=0.72, scaleY=0.72)
SCHILD_LAGE = dict(translateX=7.6, translateY=6.6, scaleX=0.7, scaleY=0.7)
# The 48-unit design grid is the visible icon, i.e. the central 72 of 108 units
SKALA = 72 / 48
VERSATZ = 18

# --- VectorDrawable output -------------------------------------------------

def zahl(v):
    return f"{v:.4f}".rstrip("0").rstrip(".")


def verlauf_xml(attr, g, einzug):
    art, k, stops = g
    e = " " * einzug
    if art == "linear":
        kopf = (f'android:type="linear" android:startX="{zahl(k[0])}" android:startY="{zahl(k[1])}" '
                f'android:endX="{zahl(k[2])}" android:endY="{zahl(k[3])}"')
    else:
        kopf = (f'android:type="radial" android:centerX="{zahl(k[0])}" android:centerY="{zahl(k[1])}" '
                f'android:gradientRadius="{zahl(k[2])}"')
    items = "\n".join(f'{e}        <item android:offset="{zahl(o)}" android:color="{farbe(c, a)}" />' for o, c, a in stops)
    return (f'{e}<aapt:attr name="android:{attr}">\n{e}    <gradient {kopf}>\n{items}\n'
            f'{e}    </gradient>\n{e}</aapt:attr>')


def pfad_xml(el, einzug, mono=False):
    e = " " * einzug
    attrs = [f'android:pathData="{el["d"]}"']
    kinder = []
    fill, stroke = el.get("fill"), el.get("stroke")
    if mono:
        fill = "#FFFFFF" if fill is not None else None
        stroke = "#FFFFFF" if stroke is not None else None
        if el.get("mono_evenodd"):
            attrs.append('android:fillType="evenOdd"')
    if fill is not None:
        if isinstance(fill, str):
            attrs.append(f'android:fillColor="{farbe(fill)}"')
        else:
            kinder.append(verlauf_xml("fillColor", fill, einzug + 4))
    if stroke is not None:
        attrs += [f'android:strokeWidth="{zahl(el["width"])}"', 'android:strokeLineCap="round"',
                  'android:strokeLineJoin="round"']
        if isinstance(stroke, str):
            attrs.append(f'android:strokeColor="{farbe(stroke)}"')
        else:
            kinder.append(verlauf_xml("strokeColor", stroke, einzug + 4))
    attr_text = f"\n{e}    ".join(attrs)
    if not kinder:
        return f"{e}<path\n{e}    {attr_text} />"
    return f"{e}<path\n{e}    {attr_text}>\n" + "\n".join(kinder) + f"\n{e}</path>"


def gruppe_xml(lage, inhalt, einzug):
    e = " " * einzug
    a = " ".join(f'android:{k}="{zahl(v)}"' for k, v in lage.items())
    return f"{e}<group {a}>\n{inhalt}\n{e}</group>"


def elemente_xml(liste, einzug, mono=False):
    teile = []
    for el in liste:
        if "gruppe" in el:
            teile.append(gruppe_xml(el["gruppe"], pfad_xml(el, einzug + 4, mono), einzug))
        else:
            teile.append(pfad_xml(el, einzug, mono))
    return "\n".join(teile)


def vektor(kommentar, inhalt):
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- {kommentar} Generated by scripts/app-icon.py, do not edit by hand. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
{inhalt}
</vector>
'''


def motiv_xml(mono=False):
    # monochrome: no shadow, and no handlebar/mirror that would show through the sign
    roller = [el for el in ROLLER if not (mono and ("gruppe" in el or el.get("nur_farbig")))]
    schild = SCHILD
    if mono:
        # ring with a hole so the digits stay visible in the themed icon
        schild = [dict(d=kreis(37, 12, 7.9) + " " + kreis(37, 12, 5.7), fill="#FFFFFF", mono_evenodd=True)] + SCHILD[2:]
    innen = (gruppe_xml(ROLLER_LAGE, elemente_xml(roller, 12, mono), 8) + "\n" +
             gruppe_xml(SCHILD_LAGE, elemente_xml(schild, 12, mono), 8))
    return gruppe_xml(dict(translateX=VERSATZ, translateY=VERSATZ, scaleX=SKALA, scaleY=SKALA), innen, 4)


def main():
    hintergrund = vektor(
        "App icon background H2: near-white vertical gradient.",
        f'    <path android:pathData="M0,0 H108 V108 H0 Z">\n{verlauf_xml("fillColor", senkrecht(0, 108, HELL, x=54), 8)}\n    </path>',
    )
    (RES / "ic_launcher_hintergrund.xml").write_text(hintergrund)
    (RES / "ic_launcher_vordergrund.xml").write_text(
        vektor("App icon foreground: teal scooter (B1) with 45 sign inside the safe zone.", motiv_xml()))
    (RES / "ic_launcher_monochrom.xml").write_text(
        vektor("Themed (monochrome) app icon layer.", motiv_xml(mono=True)))
    print("geschrieben:", *(p.name for p in sorted(RES.glob("ic_launcher_*.xml"))))


if __name__ == "__main__":
    main()
