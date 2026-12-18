"""Genera subtitulos SRT y VTT desde cues.json (inicio, fin, texto por frase).

cues.json: lista de [inicio_segundos, fin_segundos, "texto"]. Los tiempos son los de la narracion
(narracion.mp3); el montaje les aplica el mismo desfase OFFSET que al audio.
Salida: subtitulos.srt y subtitulos.vtt en la misma carpeta.
"""
import json

OFFSET = 0.50  # mismo desfase que la narracion en montage.sh (OFFSET_MS / 1000)
MAX = 42       # caracteres por linea de subtitulo (vertical: lineas cortas)

cues = json.load(open("cues.json"))


def chunks(text):
    if len(text) <= MAX:
        return [text]
    parts, cur = [], ""
    for w in text.split(" "):
        if len(cur) + len(w) + 1 > MAX and cur:
            parts.append(cur)
            cur = w
        else:
            cur = (cur + " " + w).strip()
    parts.append(cur)
    if len(parts) > 1 and len(parts[-1]) < 12:
        parts[-2] += " " + parts[-1]
        parts.pop()
    return parts


def ts(t, sep):
    h = int(t // 3600)
    m = int(t % 3600 // 60)
    s = t % 60
    return f"{h:02d}:{m:02d}:{int(s):02d}{sep}{int(round((s - int(s)) * 1000)):03d}".replace("1000", "999")


out = []
for st, en, txt in cues:
    st += OFFSET
    en += OFFSET
    ps = chunks(txt)
    tot = sum(len(p) for p in ps)
    t = st
    for p in ps:
        d = (en - st) * len(p) / tot
        out.append((t, t + d - 0.04, p))
        t += d

srt = "".join(f"{i}\n{ts(a, ',')} --> {ts(b, ',')}\n{p}\n\n" for i, (a, b, p) in enumerate(out, 1))
vtt = "WEBVTT\n\n" + "".join(f"{ts(a, '.')} --> {ts(b, '.')}\n{p}\n\n" for a, b, p in out)
open("subtitulos.srt", "w").write(srt)
open("subtitulos.vtt", "w").write(vtt)
print(len(out), "subtitulos")
