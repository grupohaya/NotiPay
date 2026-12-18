// NotiPay: endpoint de ejemplo en Node.js con Express.
//
// Una sola URL para la app (por ejemplo https://tu-backend.com/notipay):
//   GET  -> valida el token (200 si es válido, 401 si no)
//   POST -> recibe un pago y lo guarda (200 también si ya existía)
//
// Correr:  npm install express
//          NOTIPAY_TOKEN=tu-token node node-express.js

const express = require("express");
const crypto = require("node:crypto");

const TOKEN = process.env.NOTIPAY_TOKEN;
if (!TOKEN) {
  console.error("Define la variable de entorno NOTIPAY_TOKEN");
  process.exit(1);
}
const NOMBRE = process.env.NOTIPAY_NAME || "Mi negocio";
const PUERTO = Number(process.env.PORT) || 8080;

// Ejemplo mínimo: guarda en memoria. En producción usa tu base de datos con id_envio como clave única.
const pagos = new Map();

function tokenValido(req) {
  const auth = req.get("authorization") || "";
  const token = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
  // Comparación en tiempo constante (se comparan los hash para que tengan el mismo largo)
  const recibido = crypto.createHash("sha256").update(token).digest();
  const esperado = crypto.createHash("sha256").update(TOKEN).digest();
  return token !== "" && crypto.timingSafeEqual(recibido, esperado);
}

const app = express();
app.use(express.json());

app.use("/notipay", (req, res, next) =>
  tokenValido(req) ? next() : res.status(401).json({ error: "Token inválido" }),
);

app.get("/notipay", (req, res) => {
  res.json({ valid: true, name: NOMBRE });
});

app.post("/notipay", (req, res) => {
  const pago = req.body || {};
  if (typeof pago.id_envio !== "string" || pago.id_envio === "" || pago.monto === undefined) {
    return res.status(400).json({ error: "Faltan id_envio o monto" });
  }
  if (pagos.has(pago.id_envio)) {
    return res.json({ success: true, duplicate: true });
  }
  pagos.set(pago.id_envio, { ...pago, recibido_en: new Date().toISOString() });
  console.log(`Pago recibido: S/ ${pago.monto} de ${pago.persona} (${pago.app_source})`);
  res.json({ success: true });
});

app.listen(PUERTO, () => {
  console.log(`NotiPay escuchando en http://localhost:${PUERTO}/notipay`);
});
