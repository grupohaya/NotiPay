// NotiPay: endpoint de ejemplo en Rust con Axum.
//
// Una sola URL para la app (por ejemplo https://tu-backend.com/notipay):
//   GET  -> valida el token (200 si es válido, 401 si no)
//   POST -> recibe un pago y lo guarda (200 también si ya existía)
//
// Cargo.toml, en [dependencies]:
//   axum = "0.8"
//   tokio = { version = "1", features = ["full"] }
//   serde = { version = "1", features = ["derive"] }
//   serde_json = "1"
//
// Correr:  NOTIPAY_TOKEN=tu-token cargo run

use axum::{
    extract::State,
    http::{HeaderMap, StatusCode},
    routing::get,
    Json, Router,
};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use std::{
    collections::HashMap,
    env,
    sync::{Arc, Mutex},
};

#[derive(Clone, Deserialize, Serialize)]
struct Pago {
    id_envio: String,
    monto: String,
    persona: Option<String>,
    tipo: Option<String>,
    codigo_seguridad: Option<String>,
    fecha: Option<String>,
    timestamp: Option<i64>,
    mensaje_completo: Option<String>,
    dispositivo_id: Option<String>,
    app_source: Option<String>,
}

#[derive(Clone)]
struct Estado {
    token: String,
    nombre: String,
    // Ejemplo mínimo: guarda en memoria. En producción usa tu base de datos con id_envio como clave única.
    pagos: Arc<Mutex<HashMap<String, Pago>>>,
}

type Respuesta = (StatusCode, Json<Value>);

/// Comparación en tiempo constante (para textos del mismo largo).
fn iguales(a: &[u8], b: &[u8]) -> bool {
    a.len() == b.len() && a.iter().zip(b).fold(0u8, |acc, (x, y)| acc | (x ^ y)) == 0
}

fn token_valido(estado: &Estado, headers: &HeaderMap) -> bool {
    let recibido = headers
        .get("authorization")
        .and_then(|valor| valor.to_str().ok())
        .and_then(|valor| valor.strip_prefix("Bearer "))
        .map(str::trim)
        .unwrap_or("");
    !recibido.is_empty() && iguales(recibido.as_bytes(), estado.token.as_bytes())
}

fn no_autorizado() -> Respuesta {
    (StatusCode::UNAUTHORIZED, Json(json!({ "error": "Token inválido" })))
}

async fn validar(State(estado): State<Estado>, headers: HeaderMap) -> Respuesta {
    if !token_valido(&estado, &headers) {
        return no_autorizado();
    }
    (StatusCode::OK, Json(json!({ "valid": true, "name": estado.nombre })))
}

async fn recibir(State(estado): State<Estado>, headers: HeaderMap, Json(pago): Json<Pago>) -> Respuesta {
    if !token_valido(&estado, &headers) {
        return no_autorizado();
    }
    if pago.id_envio.is_empty() {
        return (StatusCode::BAD_REQUEST, Json(json!({ "error": "Falta id_envio" })));
    }

    let mut pagos = estado.pagos.lock().unwrap();
    let duplicado = pagos.contains_key(&pago.id_envio);
    if !duplicado {
        println!("Pago recibido: S/ {} ({:?})", pago.monto, pago.app_source);
        pagos.insert(pago.id_envio.clone(), pago);
    }
    (StatusCode::OK, Json(json!({ "success": true, "duplicate": duplicado })))
}

#[tokio::main]
async fn main() {
    let token = env::var("NOTIPAY_TOKEN").unwrap_or_default();
    if token.is_empty() {
        panic!("Define la variable de entorno NOTIPAY_TOKEN");
    }
    let estado = Estado {
        token,
        nombre: env::var("NOTIPAY_NAME").unwrap_or_else(|_| "Mi negocio".to_string()),
        pagos: Arc::new(Mutex::new(HashMap::new())),
    };

    let app = Router::new()
        .route("/notipay", get(validar).post(recibir))
        .with_state(estado);

    let puerto = env::var("PORT").unwrap_or_else(|_| "8080".to_string());
    let listener = tokio::net::TcpListener::bind(format!("0.0.0.0:{puerto}")).await.unwrap();
    println!("NotiPay escuchando en http://localhost:{puerto}/notipay");
    axum::serve(listener, app).await.unwrap();
}
