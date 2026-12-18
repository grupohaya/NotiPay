// NotiPay: endpoint de ejemplo en Go 1.22+ (solo librería estándar).
//
// Una sola URL para la app (por ejemplo https://tu-backend.com/notipay):
//   GET  -> valida el token (200 si es válido, 401 si no)
//   POST -> recibe un pago y lo guarda (200 también si ya existía)
//
// Correr:  NOTIPAY_TOKEN=tu-token go run main.go

package main

import (
	"crypto/sha256"
	"crypto/subtle"
	"encoding/json"
	"log"
	"net/http"
	"os"
	"strings"
	"sync"
)

type Pago struct {
	IDEnvio         string `json:"id_envio"`
	Monto           string `json:"monto"`
	Persona         string `json:"persona"`
	Tipo            string `json:"tipo"`
	CodigoSeguridad string `json:"codigo_seguridad"`
	Fecha           string `json:"fecha"`
	Timestamp       int64  `json:"timestamp"`
	MensajeCompleto string `json:"mensaje_completo"`
	DispositivoID   string `json:"dispositivo_id"`
	AppSource       string `json:"app_source"`
}

var (
	token  = os.Getenv("NOTIPAY_TOKEN")
	nombre = valorO(os.Getenv("NOTIPAY_NAME"), "Mi negocio")

	// Ejemplo mínimo: guarda en memoria. En producción usa tu base de datos con id_envio como clave única.
	mu    sync.Mutex
	pagos = map[string]Pago{}
)

func valorO(valor, porDefecto string) string {
	if valor == "" {
		return porDefecto
	}
	return valor
}

func responder(w http.ResponseWriter, codigo int, cuerpo any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(codigo)
	json.NewEncoder(w).Encode(cuerpo)
}

func tokenValido(r *http.Request) bool {
	auth := r.Header.Get("Authorization")
	if !strings.HasPrefix(auth, "Bearer ") {
		return false
	}
	recibido := strings.TrimSpace(strings.TrimPrefix(auth, "Bearer "))
	// Comparación en tiempo constante (se comparan los hash para que tengan el mismo largo)
	a := sha256.Sum256([]byte(recibido))
	b := sha256.Sum256([]byte(token))
	return recibido != "" && subtle.ConstantTimeCompare(a[:], b[:]) == 1
}

func main() {
	if token == "" {
		log.Fatal("Define la variable de entorno NOTIPAY_TOKEN")
	}

	http.HandleFunc("GET /notipay", func(w http.ResponseWriter, r *http.Request) {
		if !tokenValido(r) {
			responder(w, http.StatusUnauthorized, map[string]string{"error": "Token inválido"})
			return
		}
		responder(w, http.StatusOK, map[string]any{"valid": true, "name": nombre})
	})

	http.HandleFunc("POST /notipay", func(w http.ResponseWriter, r *http.Request) {
		if !tokenValido(r) {
			responder(w, http.StatusUnauthorized, map[string]string{"error": "Token inválido"})
			return
		}
		var pago Pago
		if err := json.NewDecoder(r.Body).Decode(&pago); err != nil || pago.IDEnvio == "" || pago.Monto == "" {
			responder(w, http.StatusBadRequest, map[string]string{"error": "Faltan id_envio o monto"})
			return
		}

		mu.Lock()
		_, duplicado := pagos[pago.IDEnvio]
		if !duplicado {
			pagos[pago.IDEnvio] = pago
		}
		mu.Unlock()

		if !duplicado {
			log.Printf("Pago recibido: S/ %s de %s (%s)", pago.Monto, pago.Persona, pago.AppSource)
		}
		responder(w, http.StatusOK, map[string]any{"success": true, "duplicate": duplicado})
	})

	puerto := valorO(os.Getenv("PORT"), "8080")
	log.Printf("NotiPay escuchando en http://localhost:%s/notipay", puerto)
	log.Fatal(http.ListenAndServe(":"+puerto, nil))
}
