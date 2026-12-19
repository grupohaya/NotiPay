// NotiPay: endpoint de ejemplo en Java con Spring Boot 3.
//
// Una sola URL para la app (por ejemplo https://tu-backend.com/notipay):
//   GET  -> valida el token (200 si es válido, 401 si no)
//   POST -> recibe un pago y lo guarda (200 también si ya existía)
//
// Proyecto Spring Boot 3 con la dependencia spring-boot-starter-web (start.spring.io).
// Correr:  NOTIPAY_TOKEN=tu-token ./mvnw spring-boot:run   (puerto 8080)
// Si tu proyecto usa Spring Security, permite /notipay sin login: aquí la protección es solo el token.

package com.ejemplo.notipay;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class NotipayApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotipayApplication.class, args);
    }
}

record PagoNotiPay(
        String id_envio,
        String monto,
        String persona,
        String tipo,
        String codigo_seguridad,
        String fecha,
        Long timestamp,
        String mensaje_completo,
        String dispositivo_id,
        String app_source) {
}

@RestController
@RequestMapping("/notipay")
class NotipayController {
    private final String token = System.getenv().getOrDefault("NOTIPAY_TOKEN", "");
    private final String nombre = System.getenv().getOrDefault("NOTIPAY_NAME", "Mi negocio");

    // Ejemplo mínimo: guarda en memoria. En producción usa tu base de datos (JPA, JDBC...)
    // con id_envio como clave única.
    private final Map<String, PagoNotiPay> pagos = new ConcurrentHashMap<>();

    private boolean tokenValido(String authorization) {
        if (token.isEmpty() || authorization == null || !authorization.startsWith("Bearer ")) {
            return false;
        }
        byte[] recibido = authorization.substring(7).trim().getBytes(StandardCharsets.UTF_8);
        // Comparación en tiempo constante
        return MessageDigest.isEqual(recibido, token.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping
    ResponseEntity<Map<String, Object>> validar(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        if (!tokenValido(authorization)) {
            return ResponseEntity.status(401).body(Map.of("error", "Token inválido"));
        }
        return ResponseEntity.ok(Map.of("valid", true, "name", nombre));
    }

    @PostMapping
    ResponseEntity<Map<String, Object>> recibir(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody PagoNotiPay pago) {
        if (!tokenValido(authorization)) {
            return ResponseEntity.status(401).body(Map.of("error", "Token inválido"));
        }
        if (pago.id_envio() == null || pago.id_envio().isBlank() || pago.monto() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Faltan id_envio o monto"));
        }
        boolean duplicado = pagos.putIfAbsent(pago.id_envio(), pago) != null;
        return ResponseEntity.ok(Map.of("success", true, "duplicate", duplicado));
    }
}
