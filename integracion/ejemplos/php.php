<?php
/**
 * NotiPay: endpoint de ejemplo en PHP 8, sin framework.
 *
 * Una sola URL para la app (por ejemplo https://tu-backend.com/notipay):
 *   GET  -> valida el token (200 si es válido, 401 si no)
 *   POST -> recibe un pago y lo guarda (200 también si ya existía)
 *
 * El token sale de la variable de entorno NOTIPAY_TOKEN: el mismo que escribes en la app.
 * Guarda los pagos en SQLite (pagos.sqlite, junto a este archivo); cámbialo por tu base de datos.
 *
 * Prueba local:  NOTIPAY_TOKEN=tu-token php -S 0.0.0.0:8080 php.php
 * Con Apache + PHP-FPM, si no llega el header Authorization, agrega al .htaccess:  CGIPassAuth On
 */

declare(strict_types=1);

header('Content-Type: application/json; charset=utf-8');

function responder(int $codigo, array $cuerpo): never
{
    http_response_code($codigo);
    echo json_encode($cuerpo, JSON_UNESCAPED_UNICODE);
    exit;
}

function tokenRecibido(): string
{
    $auth = $_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '';
    if ($auth === '' && function_exists('getallheaders')) {
        $auth = array_change_key_case(getallheaders())['authorization'] ?? '';
    }
    return str_starts_with($auth, 'Bearer ') ? trim(substr($auth, 7)) : '';
}

$tokenEsperado = getenv('NOTIPAY_TOKEN') ?: '';
if ($tokenEsperado === '') {
    responder(500, ['error' => 'Configura la variable de entorno NOTIPAY_TOKEN']);
}

$token = tokenRecibido();
if ($token === '' || !hash_equals($tokenEsperado, $token)) {
    responder(401, ['error' => 'Token inválido']);
}

$metodo = $_SERVER['REQUEST_METHOD'];

if ($metodo === 'GET') {
    responder(200, ['valid' => true, 'name' => getenv('NOTIPAY_NAME') ?: 'Mi negocio']);
}

if ($metodo !== 'POST') {
    responder(405, ['error' => 'Método no permitido']);
}

$pago = json_decode(file_get_contents('php://input') ?: '', true);
if (!is_array($pago) || empty($pago['id_envio']) || !isset($pago['monto'])) {
    responder(400, ['error' => 'Faltan id_envio o monto']);
}

$db = new PDO('sqlite:' . __DIR__ . '/pagos.sqlite');
$db->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
$db->exec('CREATE TABLE IF NOT EXISTS notipay_pagos (
    id_envio TEXT PRIMARY KEY,
    monto TEXT NOT NULL,
    persona TEXT,
    tipo TEXT,
    codigo_seguridad TEXT,
    fecha TEXT,
    timestamp INTEGER,
    mensaje_completo TEXT,
    dispositivo_id TEXT,
    app_source TEXT,
    recibido_en TEXT DEFAULT CURRENT_TIMESTAMP
)');

// INSERT OR IGNORE: si el id_envio ya existe (un reintento de la app) no se duplica.
$insertar = $db->prepare('INSERT OR IGNORE INTO notipay_pagos
    (id_envio, monto, persona, tipo, codigo_seguridad, fecha, timestamp, mensaje_completo, dispositivo_id, app_source)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)');
$insertar->execute([
    (string) $pago['id_envio'],
    (string) $pago['monto'],
    $pago['persona'] ?? null,
    $pago['tipo'] ?? null,
    $pago['codigo_seguridad'] ?? null,
    $pago['fecha'] ?? null,
    isset($pago['timestamp']) ? (int) $pago['timestamp'] : null,
    $pago['mensaje_completo'] ?? null,
    $pago['dispositivo_id'] ?? null,
    $pago['app_source'] ?? null,
]);

responder(200, ['success' => true, 'duplicate' => $insertar->rowCount() === 0]);
