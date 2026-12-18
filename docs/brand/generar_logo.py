"""Genera el logo de NotiPay (SVG para docs y VectorDrawable para Android) desde una sola geometria.

Diseno en la grilla de icono adaptativo de Android (108x108; zona visible 18..90).
Campana blanca (notificacion) + moneda verde con check (pago confirmado) sobre degradado morado.
"""
import os
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "../..")
RES = os.path.join(ROOT, "app/src/main/res")
BRAND = os.path.join(ROOT, "docs/brand")

PURPLE = "#6C63FF"
PURPLE_DARK = "#5048E5"
RING = "#5E56F2"  # color del degradado en la posicion de la moneda: hace de "recorte" alrededor
GREEN = "#13DEB9"
WHITE = "#FFFFFF"
INK = "#2A3547"

KNOB = "M47,32.4 a3.5,3.5 0 1,0 7,0 a3.5,3.5 0 1,0 -7,0 Z"
BODY = ("M50.5,35 C41.2,35 35,42 35,51 L35,59.5 C35,63.6 33.2,66.3 30.5,68.3 L30.5,69.3 Q30.5,70.5 31.7,70.5 "
        "L69.3,70.5 Q70.5,70.5 70.5,69.3 L70.5,68.3 C67.8,66.3 66,63.6 66,59.5 L66,51 C66,42 59.8,35 50.5,35 Z")
CLAPPER = "M44.5,73.5 L56.5,73.5 A6,6 0 0,1 44.5,73.5 Z"
COIN = "M57.5,38.5 a10,10 0 1,0 20,0 a10,10 0 1,0 -20,0 Z"
CHECK = "M63,38.8 L66.2,42 L72,35.6"
SQUARE = "M34,18 H74 A16,16 0 0,1 90,34 V74 A16,16 0 0,1 74,90 H34 A16,16 0 0,1 18,74 V34 A16,16 0 0,1 34,18 Z"
FULL = "M0,0 H108 V108 H0 Z"


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        f.write(text)
    print("escrito", os.path.relpath(path, ROOT))


# ---------- Android VectorDrawable ----------

def v_path(d, fill=None, stroke=None, width=None, extra=""):
    attrs = [f'android:pathData="{d}"']
    if fill:
        attrs.append(f'android:fillColor="{fill}"')
    if stroke:
        attrs += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{width}"']
    return "<path " + " ".join(attrs) + extra + " />"


def v_gradient_path(d):
    return f"""<path android:pathData="{d}">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="0"
                android:endX="108"
                android:endY="108"
                android:startColor="{PURPLE}"
                android:endColor="{PURPLE_DARK}" />
        </aapt:attr>
    </path>"""


def v_mark(ring):
    round_caps = ' android:strokeLineCap="round" android:strokeLineJoin="round"'
    return "\n    ".join([
        v_path(KNOB, WHITE),
        v_path(BODY, WHITE),
        v_path(CLAPPER, WHITE),
        v_path(COIN, GREEN, ring, 3),
        v_path(CHECK, None, WHITE, 2.6, round_caps),
    ])


def vector(size_dp, vw, vh, body, translate=None, aapt=False):
    ns = ' xmlns:aapt="http://schemas.android.com/aapt"' if aapt else ""
    inner = body
    if translate:
        inner = (f'<group android:translateX="{translate[0]}" android:translateY="{translate[1]}">\n        '
                 + body.replace("\n    ", "\n        ") + "\n    </group>")
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Logo de NotiPay. Generado desde docs/brand (misma geometria que notipay-icono.svg). -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"{ns}
    android:width="{size_dp[0]}dp"
    android:height="{size_dp[1]}dp"
    android:viewportWidth="{vw}"
    android:viewportHeight="{vh}">
    {inner}
</vector>
"""


write(f"{RES}/drawable/ic_launcher_background.xml", vector((108, 108), 108, 108, v_gradient_path(FULL), aapt=True))
write(f"{RES}/drawable/ic_launcher_foreground.xml", vector((108, 108), 108, 108, v_mark(RING)))
# Icono tematico (Android 13+): solo la campana, en un color que pone el sistema
write(f"{RES}/drawable/ic_launcher_monochrome.xml", vector((108, 108), 108, 108, "\n    ".join(
    [v_path(KNOB, WHITE), v_path(BODY, WHITE), v_path(CLAPPER, WHITE)])))
# Logo completo (cuadrado redondeado) para pantallas claras, p. ej. el login
write(f"{RES}/drawable/ic_notipay_logo.xml", vector(
    (72, 72), 72, 72, v_gradient_path(SQUARE) + "\n    " + v_mark(RING), translate=(-18, -18), aapt=True))
# Solo la marca (campana + moneda) para fondos morados, p. ej. el splash (#6C63FF)
write(f"{RES}/drawable/ic_notipay_mark.xml", vector((60, 60), 60, 60, v_mark(PURPLE), translate=(-24.5, -23.5)))

adaptive = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""
write(f"{RES}/mipmap-anydpi-v26/ic_launcher.xml", adaptive)

# ---------- SVG ----------

GRAD = f"""<defs>
    <linearGradient id="np-bg" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="108" y2="108">
      <stop offset="0" stop-color="{PURPLE}"/>
      <stop offset="1" stop-color="{PURPLE_DARK}"/>
    </linearGradient>
  </defs>"""


def s_mark(ring):
    return f"""<path d="{KNOB}" fill="{WHITE}"/>
    <path d="{BODY}" fill="{WHITE}"/>
    <path d="{CLAPPER}" fill="{WHITE}"/>
    <path d="{COIN}" fill="{GREEN}" stroke="{ring}" stroke-width="3"/>
    <path d="{CHECK}" fill="none" stroke="{WHITE}" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>"""


ICON_GROUP = f"""<path d="{SQUARE}" fill="url(#np-bg)"/>
    {s_mark(RING)}"""

write(f"{BRAND}/notipay-icono.svg", f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="512" height="512">
  <title>NotiPay</title>
  {GRAD}
  <g>
    {ICON_GROUP}
  </g>
</svg>
""")

FONT = "'Ubuntu Sans', 'Noto Sans', 'Liberation Sans', Arial, sans-serif"
write(f"{BRAND}/notipay-logo.svg", f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 252 72" width="504" height="144">
  <title>NotiPay</title>
  {GRAD}
  <g transform="translate(-18,-18)">
    {ICON_GROUP}
  </g>
  <text x="86" y="50" font-family="{FONT}" font-size="38" font-weight="700" letter-spacing="-0.5"
        fill="{INK}">Noti<tspan fill="{PURPLE}">Pay</tspan></text>
</svg>
""")
