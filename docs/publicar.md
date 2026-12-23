# Publicar Kairos

La llave se crea una sola vez y firma todas las versiones. **Si se pierde, la app instalada no se puede actualizar.**

Las órdenes son para PowerShell, desde la carpeta del proyecto. `keytool` viene con Java; `apksigner`, con Android Studio.

## 1. Crear la llave (una sola vez)

```powershell
New-Item -ItemType Directory -Force "$HOME\llaves"
keytool -genkeypair -v -keystore "$HOME\llaves\kairos.jks" -alias kairos -keyalg RSA -keysize 4096 -validity 10000
```

Pide una contraseña y tus datos. La contraseña se escribe solo ahí: nunca en la orden, en un chat ni en un commit.

## 2. Respaldarla

Guarda `kairos.jks` y su contraseña en dos lugares fuera de esta computadora, por ejemplo un gestor de contraseñas y una memoria USB. Comprueba que la copia abre:

```powershell
keytool -list -keystore "E:\respaldo\kairos.jks"
```

## 3. Decirle a Gradle dónde está

Crea `keystore.properties` en la raíz del proyecto. Git ya lo ignora.

```properties
storeFile=C:/Users/TU_USUARIO/llaves/kairos.jks
storePassword=
keyAlias=kairos
keyPassword=
```

- La ruta lleva `/`, no `\`.
- `keyPassword` es la misma contraseña que `storePassword`.
- Sin este archivo todo compila igual, pero el *release* sale sin firmar.

## 4. Compilar

Antes de cada versión nueva, en `app/build.gradle.kts` sube `versionCode` en 1 y cambia `versionName`. La primera es 1 y 1.0.0.

```powershell
.\gradlew.bat assembleRelease
```

El APK queda en `app\build\outputs\apk\release\app-release.apk`. Si se llama `app-release-unsigned.apk`, Gradle no encontró `keystore.properties`.

## 5. Verificar la firma

```powershell
$tools = (Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\build-tools" | Sort-Object { [version]$_.Name } | Select-Object -Last 1).FullName
& "$tools\apksigner.bat" verify --verbose --print-certs app\build\outputs\apk\release\app-release.apk
```

Debe decir `Verifies` y mostrar tu nombre, no `CN=Android Debug`.

## 6. Sacar el SHA-1 y el SHA-256

De la llave, los que pide Google para conectar Classroom:

```powershell
keytool -list -v -keystore "$HOME\llaves\kairos.jks" -alias kairos
```

Del APK, el SHA-256 que acompaña al release para comprobar la descarga:

```powershell
Get-FileHash app\build\outputs\apk\release\app-release.apk -Algorithm SHA256
```

## 7. Antes de subirlo

1. Revisa la lista «Antes de publicar» de [SECURITY.md](../SECURITY.md) y las pruebas en teléfono de [TESTING.md](../TESTING.md).
2. Una app instalada con otra firma, como la de prueba, no se actualiza: hay que desinstalarla, y eso borra sus datos.
