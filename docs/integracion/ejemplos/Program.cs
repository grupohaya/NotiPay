// NotiPay: endpoint de ejemplo en C# con ASP.NET Core (.NET 8, minimal API).
//
// Una sola URL para la app (por ejemplo https://tu-backend.com/notipay):
//   GET  -> valida el token (200 si es válido, 401 si no)
//   POST -> recibe un pago y lo guarda (200 también si ya existía)
//
// Correr:  dotnet new web -n NotiPayDemo   y reemplaza Program.cs por este archivo
//          NOTIPAY_TOKEN=tu-token dotnet run --urls http://0.0.0.0:8080

using System.Collections.Concurrent;
using System.Security.Cryptography;
using System.Text;

var tokenEsperado = Environment.GetEnvironmentVariable("NOTIPAY_TOKEN");
if (string.IsNullOrEmpty(tokenEsperado))
{
    throw new InvalidOperationException("Define la variable de entorno NOTIPAY_TOKEN");
}
var nombre = Environment.GetEnvironmentVariable("NOTIPAY_NAME") ?? "Mi negocio";

// Ejemplo mínimo: guarda en memoria. En producción usa tu base de datos (EF Core, Dapper...)
// con id_envio como clave única.
var pagos = new ConcurrentDictionary<string, PagoNotiPay>();

var app = WebApplication.CreateBuilder(args).Build();

bool TokenValido(HttpRequest request)
{
    var auth = request.Headers.Authorization.ToString();
    var token = auth.StartsWith("Bearer ") ? auth[7..].Trim() : "";
    // Comparación en tiempo constante (se comparan los hash para que tengan el mismo largo)
    return token.Length > 0 && CryptographicOperations.FixedTimeEquals(
        SHA256.HashData(Encoding.UTF8.GetBytes(token)),
        SHA256.HashData(Encoding.UTF8.GetBytes(tokenEsperado)));
}

app.MapGet("/notipay", (HttpRequest request) =>
    TokenValido(request)
        ? Results.Ok(new { valid = true, name = nombre })
        : Results.Json(new { error = "Token inválido" }, statusCode: 401));

app.MapPost("/notipay", (HttpRequest request, PagoNotiPay pago) =>
{
    if (!TokenValido(request))
    {
        return Results.Json(new { error = "Token inválido" }, statusCode: 401);
    }
    if (string.IsNullOrWhiteSpace(pago.id_envio) || pago.monto is null)
    {
        return Results.BadRequest(new { error = "Faltan id_envio o monto" });
    }
    var nuevo = pagos.TryAdd(pago.id_envio, pago);
    return Results.Ok(new { success = true, duplicate = !nuevo });
});

app.Run();

record PagoNotiPay(
    string? id_envio,
    string? monto,
    string? persona,
    string? tipo,
    string? codigo_seguridad,
    string? fecha,
    long? timestamp,
    string? mensaje_completo,
    string? dispositivo_id,
    string? app_source);
