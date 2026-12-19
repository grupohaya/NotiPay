"""NotiPay: endpoint de ejemplo en Python con FastAPI.

Una sola URL para la app (por ejemplo https://tu-backend.com/notipay):
  GET  -> valida el token (200 si es válido, 401 si no)
  POST -> recibe un pago y lo guarda (200 también si ya existía)

Correr:  pip install fastapi uvicorn
         NOTIPAY_TOKEN=tu-token python python_fastapi.py
"""

import hmac
import os
from datetime import datetime, timezone
from typing import Optional

from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel

TOKEN = os.environ.get("NOTIPAY_TOKEN", "")
if not TOKEN:
    raise SystemExit("Define la variable de entorno NOTIPAY_TOKEN")
NOMBRE = os.environ.get("NOTIPAY_NAME", "Mi negocio")

app = FastAPI()

# Ejemplo mínimo: guarda en memoria. En producción usa tu base de datos (SQLAlchemy, Django ORM...)
# con id_envio como clave única.
pagos: dict[str, dict] = {}


class Pago(BaseModel):
    id_envio: str
    monto: str
    persona: Optional[str] = None
    tipo: Optional[str] = None
    codigo_seguridad: Optional[str] = None
    fecha: Optional[str] = None
    timestamp: Optional[int] = None
    mensaje_completo: Optional[str] = None
    dispositivo_id: Optional[str] = None
    app_source: Optional[str] = None


def verificar_token(authorization: Optional[str]) -> None:
    token = authorization[7:].strip() if authorization and authorization.startswith("Bearer ") else ""
    # Comparación en tiempo constante
    if not token or not hmac.compare_digest(token.encode(), TOKEN.encode()):
        raise HTTPException(status_code=401, detail="Token inválido")


@app.get("/notipay")
def validar(authorization: Optional[str] = Header(default=None)):
    verificar_token(authorization)
    return {"valid": True, "name": NOMBRE}


@app.post("/notipay")
def recibir(pago: Pago, authorization: Optional[str] = Header(default=None)):
    verificar_token(authorization)
    if not pago.id_envio:
        raise HTTPException(status_code=400, detail="Falta id_envio")
    if pago.id_envio in pagos:
        return {"success": True, "duplicate": True}
    pagos[pago.id_envio] = {**pago.model_dump(), "recibido_en": datetime.now(timezone.utc).isoformat()}
    print(f"Pago recibido: S/ {pago.monto} de {pago.persona} ({pago.app_source})")
    return {"success": True}


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="0.0.0.0", port=int(os.environ.get("PORT", "8080")))
