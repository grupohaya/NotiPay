"""Arma el filtro de video del montaje: difuminados, laminas y subtitulos quemados.

Lee efectos.json (opcional) e imprime el filtergraph para `ffmpeg -filter_complex`. Sin efectos.json solo quema
los subtitulos, igual que antes. Los tiempos van en el tiempo de la narracion (los mismos de cues.json); aqui se les
suma el mismo desfase OFFSET que al audio. Las coordenadas son del cuadro final de 1080x1920.

efectos.json:
{
  "difuminar": [
    {"desde": "fin 23", "hasta": "fin 25 +0.5", "x": 24, "y": 60, "ancho": 1032, "alto": 260,
     "texto": "Notificación de pago (simulada)"}
  ],
  "laminas": [
    {"desde": 80.0, "hasta": 95.0, "imagen": "lamina-recorrido.png"}
  ]
}
- desde/hasta: segundos de la narracion (80.0) o un cue de cues.json: "inicio N" o "fin N" (N cuenta desde 1, como
  la tabla del guion), con un ajuste opcional en segundos ("fin 25 +0.5"). Con cues, los efectos siguen a la
  narracion cuando tiempos_a_cues.py cambia los tiempos.
- difuminar: tapa una zona (p. ej. una notificacion) con un desenfoque; "texto" es opcional y va centrado encima.
- laminas: una imagen PNG de 1080x1920 a pantalla completa (deja libre la franja de abajo para los subtitulos).
Para medir x/y/ancho/alto: CUADRO=<segundo de la narracion> ./montage.sh guarda ese cuadro en cuadro.png.
"""
import json
import os

OFFSET = float(os.environ.get("OFFSET", "0.5"))
SUBS = (
    "subtitles=subtitulos.srt:force_style='FontName=DejaVu Sans,FontSize=10,Bold=0,PrimaryColour=&HFFFFFF&,"
    "BorderStyle=3,BackColour=&HB0000000&,Outline=1.5,Shadow=0,Alignment=2,MarginV=60'"
)


def segundo(valor):
    """Un tiempo de efectos.json: segundos, o "inicio N" / "fin N" de cues.json con un ajuste opcional."""
    if isinstance(valor, (int, float)):
        return float(valor)
    partes = valor.split()
    cue = CUES[int(partes[1]) - 1]
    return (cue[0] if partes[0] == "inicio" else cue[1]) + (float(partes[2]) if len(partes) > 2 else 0.0)


def ventana(e):
    return f"enable='between(t,{segundo(e['desde']) + OFFSET:.3f},{segundo(e['hasta']) + OFFSET:.3f})'"


CUES = json.load(open("cues.json", encoding="utf-8"))
efectos = json.load(open("efectos.json", encoding="utf-8")) if os.path.exists("efectos.json") else {}
partes, actual, n = [], "0:v", 0

for i, d in enumerate(efectos.get("difuminar", [])):
    x, y, w, h = (int(d[k]) for k in ("x", "y", "ancho", "alto"))
    radio = max(1, min(30, min(w, h) // 2 - 1))
    partes.append(f"[{actual}]split[base{i}][recorte{i}]")
    partes.append(f"[recorte{i}]crop={w}:{h}:{x}:{y},boxblur={radio}:3[borroso{i}]")
    n += 1
    partes.append(f"[base{i}][borroso{i}]overlay={x}:{y}:{ventana(d)}[v{n}]")
    actual = f"v{n}"
    if d.get("texto"):
        # El texto va en un archivo: asi no hay que escapar tildes, dos puntos ni comillas en el filtergraph
        os.makedirs("work", exist_ok=True)
        archivo = f"work/texto{i}.txt"
        with open(archivo, "w", encoding="utf-8") as f:
            f.write(d["texto"])
        n += 1
        partes.append(
            f"[{actual}]drawtext=font='DejaVu Sans':textfile={archivo}:expansion=none:fontsize=40:fontcolor=white:"
            f"box=1:boxcolor=black@0.55:boxborderw=18:x={x}+({w}-text_w)/2:y={y}+({h}-text_h)/2:{ventana(d)}[v{n}]"
        )
        actual = f"v{n}"

for i, lam in enumerate(efectos.get("laminas", [])):
    partes.append(f"movie={lam['imagen']},scale=1080:1920,format=rgba[lamina{i}]")
    n += 1
    partes.append(f"[{actual}][lamina{i}]overlay=0:0:{ventana(lam)}[v{n}]")
    actual = f"v{n}"

partes.append(f"[{actual}]{SUBS},format=yuv420p[v]")
print(";".join(partes))
