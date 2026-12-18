<?php
/**
 * NotiPay: endpoint de ejemplo en Laravel 10 u 11. Son tres pasos.
 *
 * 1) Token. En .env:
 *        NOTIPAY_TOKEN=un-secreto-largo-y-aleatorio
 *        NOTIPAY_NAME="Mi negocio"
 *    y en config/services.php, dentro del arreglo:
 *        'notipay' => ['token' => env('NOTIPAY_TOKEN'), 'name' => env('NOTIPAY_NAME', 'Mi negocio')],
 *
 * 2) Tabla. php artisan make:migration create_notipay_pagos_table, y en su up():
 *        Schema::create('notipay_pagos', function (Blueprint $table) {
 *            $table->id();
 *            $table->string('id_envio', 100)->unique();   // evita duplicados por reintentos
 *            $table->decimal('monto', 12, 2);
 *            $table->string('persona')->nullable();
 *            $table->string('tipo', 20)->nullable();
 *            $table->string('codigo_seguridad', 20)->nullable();
 *            $table->string('fecha', 25)->nullable();
 *            $table->unsignedBigInteger('timestamp')->nullable();
 *            $table->text('mensaje_completo')->nullable();
 *            $table->string('dispositivo_id', 100)->nullable();
 *            $table->string('app_source', 30)->nullable();
 *            $table->timestamps();
 *        });
 *    Luego: php artisan migrate
 *
 * 3) Ruta. Pega lo de abajo en routes/api.php (en Laravel 11: php artisan install:api si aún no existe).
 *    La URL para la app queda https://tu-backend.com/api/notipay
 */

use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Route;

Route::match(['get', 'post'], '/notipay', function (Request $request) {
    $esperado = (string) config('services.notipay.token');
    $token = (string) $request->bearerToken();

    if ($esperado === '' || $token === '' || !hash_equals($esperado, $token)) {
        return response()->json(['error' => 'Token inválido'], 401);
    }

    // GET: solo valida el token
    if ($request->isMethod('get')) {
        return response()->json(['valid' => true, 'name' => config('services.notipay.name', 'Mi negocio')]);
    }

    // POST: un pago capturado
    $pago = $request->validate([
        'id_envio' => 'required|string|max:100',
        'monto' => 'required|numeric',
        'persona' => 'nullable|string|max:255',
        'tipo' => 'nullable|string|max:20',
        'codigo_seguridad' => 'nullable|string|max:20',
        'fecha' => 'nullable|string|max:25',
        'timestamp' => 'nullable|integer',
        'mensaje_completo' => 'nullable|string',
        'dispositivo_id' => 'nullable|string|max:100',
        'app_source' => 'nullable|string|max:30',
    ]);

    // insertOrIgnore: si el id_envio ya existe (un reintento de la app) no se duplica
    $insertados = DB::table('notipay_pagos')->insertOrIgnore($pago + [
        'created_at' => now(),
        'updated_at' => now(),
    ]);

    return response()->json(['success' => true, 'duplicate' => $insertados === 0]);
});
