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

Cada versión lleva su `versionName` y un `versionCode` mayor que el anterior, en `app/build.gradle.kts`. Comprueba que los dos sean los de la versión que vas a publicar.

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

De la llave; Google pide el SHA-1 para conectar Classroom y Gemini Notebook:

```powershell
keytool -list -v -keystore "$HOME\llaves\kairos.jks" -alias kairos
```

Del APK, el SHA-256 que acompaña al release para comprobar la descarga:

```powershell
Get-FileHash app\build\outputs\apk\release\app-release.apk -Algorithm SHA256
```

## 7. Conectar Classroom y Gemini Notebook (una sola vez)

En [Google Cloud](https://console.cloud.google.com), con un proyecto propio:

1. **Biblioteca de APIs:** habilita *Google Classroom API* y *Gemini Notebook API*. Sin la primera, Kairos dice que la escuela no lo permite; sin la segunda, los cuadernos no se conectan y el código es `SERVICE_DISABLED`.
2. **Google Auth Platform → Público:** tipo *Externo*, en *Prueba*, y agrega como usuarios de prueba tu cuenta escolar, para Classroom, y la personal, para Gemini Notebook. En prueba, Google pide volver a entrar cada 7 días.
3. **Acceso a los datos:** agrega `classroom.courses.readonly`, `classroom.announcements.readonly` y `https://www.googleapis.com/auth/notebook`.
4. **Clientes:** crea uno de tipo *Android*, que sirve para los dos, con el paquete `com.luis.kairos` y el SHA-1 del paso 6.

No hay nada que copiar a la app: Google la reconoce por su paquete y su firma. No descargues ni guardes un `client_secret*.json`. La compilación de prueba lleva otra firma; para conectarla haría falta otro cliente con su SHA-1.

## 8. Antes de subirlo

1. Revisa la lista «Antes de publicar» de [SECURITY.md](SECURITY.md) y las pruebas en teléfono de [TESTING.md](TESTING.md).
2. Una app instalada con otra firma, como la de prueba, no se actualiza: hay que desinstalarla, y eso borra sus datos.

## 9. Publicar

Solo cuando el paso 8 está completo. **No vuelvas a compilar:** se sube el mismo APK que probaste. Uno nuevo tendría otro SHA-256.

Escribe qué versión publicas. Las órdenes de este paso la usan, así que córrelas todas en la misma ventana:

```powershell
$version = "1.1.0"
```

Guarda el APK con su nombre y comprueba que su SHA-256 es el del README:

```powershell
Copy-Item app\build\outputs\apk\release\app-release.apk "$HOME\Downloads\Kairos-$version.apk"
Get-FileHash "$HOME\Downloads\Kairos-$version.apk" -Algorithm SHA256
```

Une `development` en `main`:

```powershell
git switch development
git pull --ff-only
git switch main
git pull --ff-only
git merge --no-ff development -m "Publica Kairos $version"
```

Las dos ramas deben quedar iguales. Esto no debe mostrar nada:

```powershell
git diff --stat development main
```

Crea la etiqueta, sube ambas y vuelve a `development`:

```powershell
git tag -a "v$version" -m "Kairos $version"
git push origin main
git push origin "v$version"
git switch development
```

Crea el release en el navegador. Esta orden lo abre con su etiqueta:

```powershell
Start-Process "https://github.com/MrX-zeta/Kairos/releases/new?tag=v$version"
```

1. Título: `Kairos` y la versión.
2. Pega las notas de abajo y cambia `PEGA_AQUÍ` por el SHA-256.
3. Arrastra el APK que guardaste en Descargas y espera a que termine de subir.
4. **Publish release.** Después descárgalo en el teléfono y comprueba que se instala encima de la versión que ya tienes.

### Notas del release

Son las de la 1.1.0. En cada versión cambia «Lo nuevo» y el nombre del APK.

```markdown
**Lo nuevo en la 1.1.0**
- Dos materias ya no se pueden cruzar: al guardar, Kairos te dice con cuál choca y te lleva a la hora.
- El horario abre en el día de hoy, sin saltos.
- El mapa de calor incluye sábado y domingo.
- Al poner la hora de una clase, el reloj abre donde termina la anterior.
- Si preparas un repaso sin apuntes, te avisa y te deja agregar uno.
- En el estilo Terminal, los nombres de tus materias, profesores y archivos se ven como los escribiste.

Se instala encima de la 1.0.0 y conserva tus datos. Si ya tenías dos materias cruzadas, siguen igual hasta que cambies sus horas.

---

Kairos es una app de Android para estudiar con Pomodoro. Funciona sin cuenta y sin internet. No tiene servidor: tus datos se quedan en tu teléfono y, si la usas, en la copia de seguridad de Android.

**Qué hace**
- Cronómetro de concentración y descanso que sigue con la app cerrada.
- Materias, horario y exámenes, con avisos 7 días y 1 día antes.
- Estadísticas de lo que estudias, por día y por materia.
- Apuntes por clase: fotos, PDF y PPTX.
- Preparar repaso: en tres pasos eliges los apuntes, dices qué sabes y qué te confunde, y cuándo es tu examen. Kairos arma la guía y el plan.
- Cuatro estilos con doce colores: Kairos, Cesio, Terminal y Linterna, en modo claro u oscuro.
- Español, inglés, francés, alemán y chino.

**Con una cuenta de Google (opcional)**
- Classroom: encuentra exámenes en los anuncios y te propone agregarlos.
- Gemini Notebook: sube tus apuntes a un cuaderno por parcial, para repasar y preparar exámenes.

Por ahora, estas dos funciones solo sirven con las cuentas agregadas al proyecto de Google de Kairos. Lo demás funciona completo sin ellas.

**Cómo instalarla**
1. Necesitas Android 9 o posterior.
2. Descarga `Kairos-1.1.0.apk` en el teléfono y ábrelo.
3. Si Android lo pide, permite instalar apps desde tu navegador.

**Para comprobar la descarga**
SHA-256: `PEGA_AQUÍ`
```
