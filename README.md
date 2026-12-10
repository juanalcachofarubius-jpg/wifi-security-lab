# WiFi Security Lab

Aplicación Android de propósito académico con dos módulos:

1. **Escáner WiFi:** muestra redes cercanas, SSID, BSSID, nivel de señal, frecuencia y capacidades de seguridad que Android permita consultar.
2. **Laboratorio local:** demuestra el algoritmo de búsqueda exhaustiva únicamente contra una contraseña de prueba escrita por el usuario dentro de la app. No se conecta a redes ni intenta autenticar contra puntos de acceso.

## Compilar

El workflow de GitHub Actions compila `app-debug.apk` al subir cambios a `main` o al ejecutarlo manualmente desde la pestaña Actions.

## Requisitos y límites

- Android 6.0 o superior.
- Para escanear, concede los permisos de ubicación/dispositivos cercanos que solicite Android y activa los servicios de ubicación si el sistema lo exige.
- Android limita la frecuencia de escaneo; una lista vacía no significa que no existan redes.
- El laboratorio local está limitado a conjuntos pequeños (hasta 4 caracteres; el conjunto con símbolos, hasta 3) para que la demostración sea manejable en un teléfono.
- No contiene funciones para probar claves contra redes WiFi reales.
