// NotiPay: endpoint de ejemplo en NestJS.
//
// Una sola URL para la app (por ejemplo https://tu-backend.com/notipay):
//   GET  -> valida el token (200 si es válido, 401 si no)
//   POST -> recibe un pago y lo guarda (200 también si ya existía)
//
// Guarda este archivo como notipay.controller.ts y regístralo en tu módulo: controllers: [NotipayController].
// El token sale de la variable de entorno NOTIPAY_TOKEN. Si tu app tiene un guard global de autenticación
// (JWT, sesión), marca estas rutas como públicas: aquí la protección es solo el token.

import {
  BadRequestException,
  Body,
  Controller,
  Get,
  Headers,
  HttpCode,
  Post,
  UnauthorizedException,
} from "@nestjs/common";
import { createHash, timingSafeEqual } from "node:crypto";

export interface PagoNotiPay {
  id_envio: string;
  monto: string;
  persona?: string;
  tipo?: string;
  codigo_seguridad?: string;
  fecha?: string;
  timestamp?: number;
  mensaje_completo?: string;
  dispositivo_id?: string;
  app_source?: string;
}

@Controller("notipay")
export class NotipayController {
  // Ejemplo mínimo: guarda en memoria. En producción inyecta tu repositorio (TypeORM, Prisma, Mongoose...)
  // y usa id_envio como clave única.
  private readonly pagos = new Map<string, PagoNotiPay>();

  @Get()
  validar(@Headers("authorization") authorization?: string) {
    this.verificarToken(authorization);
    return { valid: true, name: process.env.NOTIPAY_NAME ?? "Mi negocio" };
  }

  @Post()
  @HttpCode(200)
  recibir(@Headers("authorization") authorization: string | undefined, @Body() pago: PagoNotiPay) {
    this.verificarToken(authorization);

    if (!pago?.id_envio || pago.monto === undefined) {
      throw new BadRequestException("Faltan id_envio o monto");
    }
    if (this.pagos.has(pago.id_envio)) {
      return { success: true, duplicate: true };
    }
    this.pagos.set(pago.id_envio, pago);
    return { success: true };
  }

  private verificarToken(authorization?: string): void {
    const esperado = process.env.NOTIPAY_TOKEN ?? "";
    const token = authorization?.startsWith("Bearer ") ? authorization.slice(7).trim() : "";
    // Comparación en tiempo constante (se comparan los hash para que tengan el mismo largo)
    const iguales = timingSafeEqual(
      createHash("sha256").update(token).digest(),
      createHash("sha256").update(esperado).digest(),
    );
    if (!esperado || !token || !iguales) {
      throw new UnauthorizedException("Token inválido");
    }
  }
}
