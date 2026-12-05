# Mando Samsung (Android, Kotlin)

Mando para Samsung Smart TV (Tizen 2016+) por Wi-Fi y, opcionalmente, por infrarrojo
(si el móvil tiene emisor IR).

## Cómo generar el APK
1. Instala Android Studio (Koala o superior).
2. File > Open > selecciona la carpeta `MandoSamsung`. Espera a que sincronice Gradle.
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
4. El archivo queda en `app/build/outputs/apk/debug/app-debug.apk`.
   Para instalarlo, copia el APK al móvil y permite "instalar apps desconocidas".

## Uso
- Móvil y TV en la misma red Wi-Fi.
- En la TV: Ajustes > General > Administrador de dispositivos externos > Administrador de
  conexión de dispositivo > Notificación de acceso: activar (o "Permitir").
- Pulsa "Buscar TV" (o escribe la IP) y "Conectar". Acepta el aviso en la pantalla de la TV.
  El token se guarda para no volver a pedirlo.
