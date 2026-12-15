# Ensayo nativo local de HU-084

La ruta exclusiva de Debug usa credenciales en memoria de Auth Emulator y la API
provisional de coberturas. La política, el proveedor de entropía y la activación en
producción siguen siendo decisiones independientes.

Desde `functions`, con dependencias y una versión compatible de Java:

```sh
npm run build
firebase emulators:exec --config ../firebase.coverage-emulator.json \
  --project demo-reguerta-hu084-coverage --only firestore,auth \
  'GCLOUD_PROJECT=demo-reguerta-hu084-coverage METADATA_SERVER_DETECTION=none node test/shift-coverage-native-rehearsal.cjs'
```

El escenario reinicia únicamente `develop/plus-collections` y las cuentas Auth de
los emuladores del proyecto demo fijo: Firestore 8798, Auth 9098 y API 127.0.0.1:8799.
La hora virtual es 02/09/2027 a las 10:00 UTC. Detener el comando cierra los servicios;
reiniciarlo reconstruye los datos. No ejecutarlo simultáneamente con otras suites.

Arrancar iOS Debug con `-coverageRehearsal`. En un emulador Android:

```sh
adb -s EMULATOR_ID shell am start \
  -n com.reguerta.user.debug/com.reguerta.user.CoverageRehearsalActivity
```

Android usa el proceso separado `:coverage_rehearsal`, sin FirebaseInitProvider del
proceso principal ni composición de MainActivity. Solo 127.0.0.1 y 10.0.2.2 admiten
HTTP sin TLS. iOS emplea la composición de pruebas existente sin registro push remoto.
Estas rutas no se registran en Release.

Contraseña común del escenario: `local-fixture-password`.

- `d@example.test`: abrir el aviso genérico, consultar mercado, aceptar y comprobar la lectura posterior.
- `admin@example.test`: abrir reparto y confirmar la cobertura realizada.
- `e@example.test`: comprobar el crédito pendiente de reparto generado.
- `a@example.test`: socio asignado originalmente, disponible para formularios de ausencia.

La interfaz también representa voluntariado, reservas, sorteo y gestión manual
cuando la API devuelve esos estados. Este escenario no configura proveedor de
entropía. iOS permite editar fecha/hora de respuesta; Android, minutos desde la hora
de referencia del formulario. Ambos validan la política y vuelven a comprobar la
caducidad antes de enviar. Las fechas de los turnos no muestran una hora de servicio.

Solo se admiten credenciales sin firma del proyecto fijo y UID capturado. El servidor
verifica de nuevo identidad y vínculo canónico. Los tokens no se guardan ni registran;
la caducidad o revocación obliga a entrar de nuevo. Una respuesta incierta conserva
la operación exacta para reintentar y bloquea nuevas mutaciones. Elegibilidad,
conflictos y créditos siguen siendo responsabilidad del backend.

La lectura aporta puestos futuros asignados (máximo 500), nombres mínimos e
indicadores de elegibilidad para administración (máximo 500 socios), incluyendo al
propietario inactivo que conserva un turno futuro. No expone las listas privadas del
sorteo, exclusiones, UID de Auth, correos ni créditos ajenos.

El test de aceptación iOS es optativo y necesita esos servicios preparados. Desde
`ios/Reguerta`:

```sh
TEST_RUNNER_COVERAGE_REHEARSAL=1 xcodebuild test \
  -project Reguerta.xcodeproj -scheme Reguerta -testPlan release-gate-v1 \
  -destination 'platform=iOS Simulator,name=iPhone 17,OS=26.5' \
  -only-testing:ReguertaUITests/CoverageRehearsalUITests \
  -parallel-testing-enabled NO
```

Reconstruir el escenario antes de repetir la aceptación. El test se omite en las
validaciones habituales. Los efectos se comprueban contra el libro simulado y la
bandeja local; el despliegue real sigue fuera de este ensayo. La matriz manual
acotada de dispositivos, tamaños y accesibilidad está completada a 2026-10-04;
sus resultados y límites figuran en [review.md](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md).

Después de confirmar el reparto como admin, ejecutar la lectura del crédito en AX5
con `TEST_RUNNER_COVERAGE_CREDIT_REHEARSAL=1` y
`-only-testing:ReguertaUITests/CoverageRehearsalUITests/testLocalEarnedCreditAtAccessibilitySize`.
Requiere el reparto realizado y se omite sin esa variable explícita. Conserva una
captura en el resultado de pruebas.

## Ensayo de efectos de cobertura

`npm run test:shift-coverage:emulator` incluye ahora la integración de comando,
Sheets y bandeja de avisos. Solo utiliza el proyecto demo fijo de Firestore y la
simulación existente de la API de Sheets (`coverage-rehearsal-book`). La fixture
nativa también procesa automáticamente cada efecto nuevo mediante ese consumidor,
tras preparar el libro legible. No conecta con un libro compartido.

Cada comando nuevo correcto crea un registro privado `shiftCoverageEffects` en la
misma transacción que su recibo, asignación y eventual crédito ganado. El recibo
vincula su resumen criptográfico. El consumidor del demo reutiliza el importador,
el resolvedor de identidades, el adaptador de celdas y el marcador de lectura de
HU-083, además del texto genérico y el constructor de avisos existentes. Conserva
los titulares de rotación y los marcadores históricos del backend. Solo los cambios
de asignación o ayuda requieren escribir la hoja; completar una cobertura por sí
solo no reescribe Sheets ni concede otro crédito.

La aceptación proyecta el responsable efectivo y la ayuda futura del turno anterior
entre pestañas de temporada, o sustituye una persona en el bloque de cuatro filas
de mercado. Conserva notas, fórmulas y formato; una edición manual incompatible del
responsable o ayudante, o un nombre ambiguo, bloquea el envío. La reimportación
legible conserva las mismas personas efectivas. No se añaden motivos de ausencia,
evidencias de candidatos ni campos de crédito a la hoja.

Una reserva privada del libro serializa operaciones de proyección distintas. Antes
de escribir externamente y liberar avisos se comprueban la autorización de escritura,
la revisión exacta del caso y la captura completa y acotada de fuentes (hasta 500
documentos por colección: shifts, users y deliveryCalendar). El envío persistido
vincula las versiones de los documentos y las celdas anteriores y posteriores. Una
respuesta incierta conserva ese envío y su reserva: la lectura verificada permite
continuar sin otra escritura. Si cambian las fuentes se detiene la recuperación y
no se sustituye el envío pendiente. Un conflicto anterior al envío libera la reserva;
una operación enviada con resultado incierto requiere reconciliación explícita antes
de que otra operación use el libro.

Los avisos genéricos de cada destinatario se crean atómicamente con la finalización
del efecto, tras verificar la proyección; se omiten destinatarios inactivos. Se
comprueba la caducidad o sustitución de ofertas. Los reintentos y consumidores
simultáneos no duplican avisos. No se crean eventos `notificationEvents` ni envíos
FCM. El efecto privado conserva referencias al caso y su revisión; quedan pendientes
el envío real y la recuperación y activación gobernadas sobre libros compartidos. La reserva del ensayo no es un bloqueo de
producción distribuido entre todos los escritores.

## Abrir un aviso autenticado

Ambas apps muestran los avisos de la bandeja local del socio identificado. La
consulta autenticada añade `offerExpiresAtMillis` al aviso de la oferta pendiente
vigente del socio. Ambas apps muestran **Ver oferta** mientras el plazo siga
abierto y **Consultar cobertura actualizada** para los demás avisos o respuestas antiguas.
Abrir uno envía únicamente su identificador opaco. El backend comprueba destinatario,
efecto completado y recibo vinculado, y devuelve la proyección mínima actual del caso.
Un ayudante de reparto o compañero de mercado afectado puede consultarla sin obtener
motivos administrativos, evidencias de crédito ni nuevos permisos de modificación.
Copiar el identificador no concede acceso a otro socio; una sesión inactiva se rechaza.

Un aviso de oferta antiguo abre su estado actual y nunca repite aquella acción.
Actualizar conserva el ámbito autorizado del aviso. Volver atrás recarga el listado
completo, incluso con una petición pendiente; una operación incierta conserva su
reintento explícito y la navegación nunca la repite. Un cambio de sesión descarta
las respuestas tardías y la intención de navegación.

La fixture incluye otra ausencia de reparto el 08/09/2027 para comprobar que volver
atrás restaura más casos. La aceptación iOS comprueba la vuelta antes y después de
aceptar mercado. Los avisos de reparto se pueden consultar con `e@example.test`.
El escenario registra identificadores de efectos completados y lotes del libro simulado,
sin tokens ni datos personales. Esta navegación local no constituye envío push del sistema.

## Aceptación por roles y texto ampliado

Mantener activo el escenario demo fijo. Estos recorridos abren y cancelan formularios
sin aceptar ni completar casos; pueden compartir la misma fixture sin modificarla.
Comprueban las diferencias entre socio y administrador, la vuelta al listado y una
lectura nueva del servidor tras cancelar. No certifican la interacción con VoiceOver
ni TalkBack.

Android usa Auth/HTTP local real y las pantallas Compose con texto al 200 %. Seleccionar
expresamente un emulador evita que Gradle incluya un teléfono conectado:

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.reguerta.user.presentation.shiftcoverage.CoverageRehearsalAcceptanceTest \
  -Pandroid.testInstrumentationRunnerArguments.hu084Acceptance=true
```

Ejecutar desde `android/Reguerta`, sustituyendo el serial por el mostrado en `adb devices`.
Sin el argumento optativo se omiten los dos tests. La suite completa puede incluirlos
con el mismo argumento; el test independiente de HU-083 necesita su fixture o exclusión.

Desde `ios/Reguerta`, ejecutar el recorrido de roles en español y AX5 en teléfono o iPad:

```sh
TEST_RUNNER_COVERAGE_LAYOUT_REHEARSAL=1 xcodebuild test \
  -project Reguerta.xcodeproj -scheme Reguerta -testPlan release-gate-v1 \
  -destination 'platform=iOS Simulator,name=iPhone SE (3rd generation),OS=26.5' \
  -only-testing:ReguertaUITests/CoverageRehearsalLayoutUITests \
  -parallel-testing-enabled NO
```

Para iPad horizontal añadir `TEST_RUNNER_COVERAGE_LANDSCAPE=1` y seleccionar su destino
exacto. El test restaura la orientación anterior y conserva tres capturas en xcresult:
confirmación administrativa, detalle del sustituto y oferta al socio. El gate habitual
omite este recorrido optativo. Reconstruir la fixture antes de la aceptación de mercado
que sí modifica datos y se describe más arriba.

### Matriz local registrada — 2026-09-13

| Entorno | Resultado |
| --- | --- |
| Android unitarios / lint | 501 tests pasan; 137 avisos previos ajenos, ninguno en shiftcoverage |
| Pixel 8 Pro + Small Phone / API 35 | 25 tests conectados pasan en cada uno, incluidos los dos recorridos al 200 % |
| iPhone 17 / iOS 26.5 | Gate completo: 917 pasan, cinco omisiones previstas; Debug/Release y SwiftLint correctos |
| iPhone SE (3rd generation) / iOS 26.5 | Pasa el recorrido de roles y cancelación en español y AX5 |
| iPad mini (A17 Pro), horizontal / iOS 26.5 | Pasa el recorrido de roles y cancelación en español y AX5 |

La suite Android excluye el test con fixture independiente de HU-083. Las omisiones
iOS son tres recorridos optativos HU-084, uno HU-083 y el test condicional de
arranque/rendimiento. Los títulos de navegación se abrevian en el SE y en la hoja administrativa del iPad con AX5;
el contenido y las acciones siguen siendo alcanzables mediante desplazamiento.
Esta evidencia corresponde a simuladores/emuladores locales. Siguen pendientes
VoiceOver/TalkBack físicos, API 29, la entrega push real del sistema y la activación
con escritores/libros compartidos.

## Envío push simulado y apertura desde el sistema

El escenario nativo ejecuta ahora el despachador de coberturas mediante la interfaz
de transporte Messaging existente, con destinos falsos y respuesta SDK aceptada.
Registra `Local push payload` con solo `eventId`, `type` y `target`. No consulta
destinos reales ni llama a FCM/APNs. Los seis envíos iniciales guardan recibos por
destinatario en `shiftCoverageEffects/{operationId}/pushes/{memberId}`. Repetir el
procesamiento devuelve el recibo original incluso si cambian el caso o los destinos.
Un resultado submitting/unknown requiere conciliación gobernada y nunca se reenvía
automáticamente. No se persisten tokens. El texto genérico no contiene casos,
socios ni motivos administrativos. La clave de colapso APNs tiene 64 bytes y el
identificador opaco completo se conserva en los datos.

En iOS, arrancar Debug con `-coverageRehearsal` y `-coveragePushRehearsal`. Aceptar
el permiso de notificaciones en el simulador propio. El segundo flag solicita solo
la autorización local; siguen desactivados Firebase y el registro remoto. Mantener
el proceso abierto: un arranque en frío desde el sistema no conserva estos flags.
Copiar el payload vigente de la oferta de mercado para `d` del escenario fijo y
añadir el sobre de alerta APNs:

```json
{
  "eventId": "COPIAR_EVENT_ID_VIGENTE_DE_COBERTURA",
  "type": "shift_updated",
  "target": "users",
  "aps": {
    "alert": {"title": "Turnos actualizados", "body": "Consulta la aplicación para ver la información actualizada."},
    "sound": "default"
  }
}
```

Guardarlo en un archivo temporal `.apns` y ejecutar:

```sh
xcrun simctl push SIMULATOR_UDID com.plusprojects.Reguerta.debug /tmp/coverage.apns
```

Abrir el aviso real del Centro de notificaciones e iniciar sesión como
`d@example.test`. Debe aparecer la oferta sin elegir una fila del buzón. Repetir
con el detalle abierto: debe conservar el mismo caso. No aceptar/rechazar en este
recorrido de lectura. El callback copia una referencia tipada y finaliza en
MainActor, también para payloads rechazados: UIKit restaura la escena al completarlo.
La prueba del aviso detectó y ahora verifica la corrección de ese cierre por hilo.

En Android, probar la entrada equivalente con el identificador vigente:

```sh
adb -s EMULATOR_ID shell am start \
  -n com.reguerta.user.debug/com.reguerta.user.CoverageRehearsalActivity \
  --es eventId EVENT_ID_VIGENTE --es type shift_updated --es target users
```

Ejecutar antes del login y con la actividad ya en primer plano. `singleTop` entrega
la segunda entrada a `onNewIntent`. La apertura espera a la autenticación y a resolver
formularios o comandos inciertos; cerrar sesión descarta la intención y lecturas
tardías. Las rutas activas normales no envían coberturas al detalle de planificación
estacional. Android rechazó por permisos la publicación de notificaciones desde
shell, por lo que estos Intents no acreditan pulsaciones en la bandeja.

### Evidencia del bloque push — 2026-09-13

- Functions: pasan lint/build, 45 unidades de cobertura y 108 escenarios de emulador/Rules.
- Android: pasan 502 unidades, lint y 25 pruebas conectadas en Pixel 8 Pro/API 35;
  los Intents de actividad nueva/abierta llegan a la oferta de mercado del 4 de septiembre.
- iOS: pasan 908 fast-unit/una omisión optativa existente, cuatro UI-smoke y las
  18 pruebas enfocadas finales (19 ejecuciones parametrizadas), en iPhone 17/iOS 26.5.
  Build Xcode MCP y SwiftLint finales correctos, sin warnings ni infracciones. La
  tabla anterior del gate completo corresponde a la aceptación ya commiteada (`3dcc84c`).
- iPhone SE/iOS 26.5: las pulsaciones reales del aviso simulado antes del login y
  con el detalle abierto conservan la oferta, sin cierre ni vuelta al listado.
- Lectura local recursiva: 51 documentos, seis recibos push simulados aceptados,
  tres casos con estados/revisiones intactos y cero créditos. No se envió ninguna
  acción de cobertura.

Evidencia local: `/tmp/hu084-push-ios-system-tap.json`,
`/tmp/hu084-push-ios-repeat-tap.json`, `/tmp/hu084-push-callback-focused.xcresult`,
`/tmp/hu084-push-firestore-after.json` y logs de backend/Android. No acredita hardware,
FCM/APNs reales, arranque iOS en frío ni la bandeja Android. Siguen pendientes la
admisión de destinos reales, recuperación de resultados inciertos y escritores
compartidos, proveedor de entropía, ratificación y HU-085.

## Ensayo de recuperación gobernada

El adaptador solo opera en el proyecto y libro demo fijos. No tiene endpoint HTTP
ni controlador real. `inspect(operationId, actorId)` facilita el digest de versiones
al ejecutor de confianza; no crea autoridad. Este debe tener mantenimiento cerrado
y permiso del backend para guardar la autorización exacta en:

`shiftCoverageEffects/{operationId}/recoveryAuthorizations/{recoveryId}`

Los campos exactos son `schemaVersion: 1`, `actorId`, `evidenceDigest` y `scope`.
El ámbito contiene el contrato completo de barrera cerrada HU-082; su digest
autoritativo liga esta captura de coberturas e identifica el libro fijo y la revisión,
época y linaje actuales del mantenimiento. El controlador debe bloquear y drenar
los escritores afectados, incluidos los procesos de coberturas y editores externos,
y devolver el mismo checkpoint cerrado antes y después. Un documento de mantenimiento
cerrado o esperar un timeout no sustituyen esa evidencia. No existe operación de
reapertura. Los controles reales y la emisión de autorizaciones corresponden a HU-085.

`reconcile(operationId, recoveryId, actorId)` vuelve a verificar autorización y fuentes
dentro de la transacción de commit. Solo lee Sheets y nunca envía push.

| Resultado observado | Recuperación |
| --- | --- |
| Efecto pendiente, proyección verificada y asignaciones canónicas vigentes | Completa el efecto, libera el buzón genérico y retira la reserva atómicamente |
| Aviso obsoleto o caducado sin proyección pendiente | Retira el efecto sin liberar el aviso antiguo |
| Proyección ausente/distinta o asignaciones modificadas | Mantiene efecto y reserva; registra la incidencia con la barrera cerrada |
| Envío push interrumpido | Conserva intento/evidencia de destinos y marca incierto; no reenvía |
| Push aceptado/fallido/incierto o sin intento registrado | Conserva el resultado y enumera destinatarios sin envío; no reenvía |
| Falla la comprobación final de barrera después del commit | Conserva recibo e incidencia; el reintento no afirma una finalización correcta |

El resultado inmutable queda en `shiftCoverageEffects/{operationId}/recoveries/{recoveryId}`.
Autorizaciones y resultados son privados del backend incluso para administradores
autenticados de la app. Repetir no reescribe casos, créditos o asignaciones, no reabre
escritores ni renueva la autoridad original del efecto. Liberar el buzón no autoriza
FCM/APNs bajo una época nueva. Un libro distinto exige una reparación revisada aparte;
esta recuperación no sobrescribe sus celdas.

Ejecutar `npm run test:shift-coverage:emulator` desde `functions` sin otro escenario
nativo activo. Incluye 14 escenarios de recuperación con Sheets simulado con estado
y controlador de confianza simulado. El 13/09/2026 pasan los 122 escenarios de
emulador/Rules, 86 unidades de coberturas/barreras/conciliación y lint/build Functions.
Este bloque no cambia código Android/iOS. Acredita comportamiento local, no bloqueo
real entre servicios ni entrega real. El plan mantiene la aceptación pendiente y los
límites de HU-085.

## Revisión final de la rama — 2026-09-13

La matriz vigente de criterios y evidencia está en
`spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md`. Functions pasa
lint/build, 420 pruebas de regresión, 122 de coberturas Firestore/Rules y 22 de
Auth/HTTP (51 casos de otros emuladores se omiten explícitamente en la regresión).
Android pasa 502 unitarias y 25 conectadas en Pixel 8 Pro/API 35; lint conserva
135 avisos previos y dos sugerencias, ninguno sobre líneas cambiadas. iOS pasa
el release gate canónico con 919 correctas/cinco omisiones previstas/cero fallos
en iPhone 17/iOS 26.5, SwiftLint sin infracciones en 509 archivos y el resumen
cerrado de compilación sin warnings. Xcode MCP también compila Release/iphoneos;
su log completo conserva un aviso de extracción de metadatos AppIntents, registrado
por separado de los diagnósticos del compilador.

La revisión solo corrige formato Swift nuevo y textos de estado desactualizados.
En esa fecha seguían sin verificar VoiceOver/TalkBack físicos, API29 real, bandeja Android,
notificación con proceso iOS cerrado y entrega APNs/FCM real. El AVD llamado
`Pixel_4_A12_API29` utiliza realmente API31; no había imagen API29 instalada (resuelto en el seguimiento siguiente). El
siguiente paso es esa matriz acotada de pruebas manuales y dispositivos. Esta
revisión no cierra #268, ratifica políticas ni autoriza activación. Se han retirado
las configuraciones temporales y detenido los servicios Firebase del ensayo.

## Aceptación Android 10 / API 29 — 2026-09-28

El nuevo AVD `Pixel_4_A10_API_29` se verifica en ejecución como Android 10, SDK 29.
La suite conectada pasa 25 pruebas, sin fallos, errores ni omisiones, incluidos los
dos recorridos opt-in de roles y cancelación HU-084 de socio/administrador con texto
al doble de tamaño y el ensayo local Auth/Firestore/HTTP. Se excluye el recorrido
independiente de HU-083, que necesita su propio escenario. No fue necesario cambiar
código Android. El comando y los logs quedan registrados en
`spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md`.

La aceptación local en API 29 queda completada. Siguen pendientes VoiceOver/TalkBack
físicos, bandeja Android, apertura de notificación con proceso iOS cerrado y entrega
real APNs/FCM. Se usó configuración sintética demo; la configuración temporal y los
servicios Firebase propios se retiran/detienen al finalizar. No se toca producción
ni el teléfono físico.

La actualización de dependencias `a50ec52` también se validó en API 29: pasan
502 pruebas unitarias y 25 conectadas; lint conserva 135 avisos previos y dos
sugerencias. El mantenedor autorizó commit/push de este bloque de revisión el
2026-09-28; las comprobaciones manuales restantes siguen abiertas.


## Aviso de bandeja Android desde la app — preparado 2026-09-28

`CoverageRehearsalActivity` de Debug acepta `coveragePostNotification=true` junto
al payload de cobertura validado. Publica un aviso genérico desde el UID de la app,
con PendingIntent inmutable y propio del evento. Publicarlo no selecciona el caso:
solo el toque en la bandeja entrega la referencia al modelo del ensayo. El código
y los textos traducidos viven en `src/debug`. En API 33+ requiere permiso de
notificaciones ya concedido; si están desactivadas no publica el aviso.

Con el ensayo demo activo y el evento de oferta vigente para `d@example.test`:

```sh
adb -s EMULATOR_ID shell am start \
  -n com.reguerta.user.debug/com.reguerta.user.CoverageRehearsalActivity \
  --es eventId CURRENT_COVERAGE_EVENT_ID --es type shift_updated --es target users \
  --ez coveragePostNotification true
```

Volver a Inicio, abrir la bandeja, tocar el aviso e iniciar sesión con
`d@example.test` / `local-fixture-password`. Debe abrirse la oferta de mercado del
4 de septiembre de 2027 sin seleccionar una fila del buzón. No aceptar ni rechazar.
Repetir con sesión iniciada y después con el proceso del ensayo terminado en segundo
plano (sin forzar detención, que elimina las notificaciones). Registrar cada resultado
observado antes de dar por completada la aceptación de bandeja.

La preparación pasa 502 unitarias, lint con los 135 avisos/dos sugerencias previos y
25 pruebas conectadas en API 29. El sistema confirma que existe el aviso de la app;
siguen pendientes los resultados humanos del toque y del arranque sin proceso.
Esto verifica apertura local del sistema, no entrega real FCM. El ensayo demo sigue
activo para la prueba guiada.


### Prueba guiada de bandeja: acceso con login — 2026-09-28

El mantenedor siguió los pasos de toque en notificación e inicio de sesión y aportó
`Captura de pantalla 2026-09-28 a las 15.32.46.png`: el detalle de Market muestra
4 de septiembre de 2027, Awaiting response y el socio de prueba d, con acciones de
aceptar/rechazar. Queda confirmado el primer recorrido bandeja-login-oferta.
No se pidió aceptar ni rechazar. Se prepara otro aviso con el proceso y la sesión
existentes para comprobar la reapertura; ese resultado y el arranque sin proceso
siguen pendientes. La captura no acredita entrega real FCM ni TalkBack.


### Prueba guiada de bandeja: reapertura autenticada — 2026-09-28

El mantenedor confirma que el segundo aviso mantiene la misma oferta sin pedir
login ni mostrar errores. La reapertura con sesión iniciada pasa. Se publica otro
aviso, se lleva la app a segundo plano y se ejecuta `am kill com.reguerta.user.debug`
cuando el sistema permite terminarla en segundo plano. Se verifica que el proceso
del ensayo ya no existe y el aviso sigue en la bandeja. Quedan preparados el toque
con proceso cerrado y el login posterior; pendiente la observación del usuario.


### Prueba guiada de bandeja: proceso cerrado — 2026-09-28

El mantenedor confirma que el aviso conservado tras terminar el proceso solicita
login de nuevo y abre directamente la misma oferta de mercado del 4 de septiembre
de 2027 sin errores. El PID del ensayo nuevo difiere del proceso terminado.
Pasan las tres variantes Android: acceso con login, reapertura autenticada y login
tras arranque sin proceso. TalkBack físico y entrega real FCM siguen pendientes.


## Ruta de arranque sin proceso exclusiva del simulador — 2026-09-28

Debug en simulador puede leer el booleano explícito `coverageColdLaunchRehearsal`
de las preferencias propias de la app. Selecciona la misma composición de ensayo
y autorización de notificaciones locales que los dos argumentos existentes, incluso
si iOS arranca desde un aviso sin argumentos. Release no incluye esta rama y Debug
en dispositivo físico ignora la preferencia. La app nunca la activa automáticamente.

Para la prueba guiada, instalar Debug en el simulador elegido, terminar el proceso
y activar solo esa preferencia en su contenedor antes de lanzar sin argumentos.
Una vez concedido el permiso, inyectar el payload vigente con `simctl push`, terminar
la app con `simctl terminate` y tocar el aviso. Tras el login debe abrirse la oferta
de mercado original. El transporte sigue siendo simulado, no entrega APNs.
Al acabar, eliminar solo `coverageColdLaunchRehearsal` de las preferencias de esa
app del simulador y terminarla.


### Apertura guiada iOS sin proceso: superada — 2026-09-28

Tras reabrir la ventana del iPhone 17/iOS 27.0, el mantenedor confirma que el aviso
pendiente abre el login aislado y después resuelve directamente la oferta de
mercado del 4 de septiembre de 2027 sin errores. El proceso se había terminado antes
de inyectar el aviso. Queda completada la apertura local iOS sin proceso; no acredita
transporte APNs ni VoiceOver físico. Al acabar se termina la app y se elimina solo
la preferencia temporal `coverageColdLaunchRehearsal` de su contenedor del simulador.
Siguen pendientes TalkBack/VoiceOver físicos y entrega real APNs/FCM aislada.
Los cambios siguen sin commit.


El ensayo de notificaciones completado se guarda como bloque de trabajo. Se detienen
sus servicios demo y se retira el enlace temporal de dependencias. Para VoiceOver
en iPhone físico hay que preparar antes un ensayo compatible: el transporte actual
usa loopback y apunta al propio iPhone, no al Mac. Abrir la app normal no prueba esta UI.


## Ensayo de accesibilidad en iPhone físico — preparado 2026-09-28

Abrir la app Debug con `-coverageAccessibilityRehearsal`. Reutiliza
`CoveragePreviewAccess` y las vistas/modelo reales de cobertura con datos de ejemplo
en memoria, sesión de ejemplo preasignada y aviso explícito de ensayo sin conexión.
Este modo usa la composición de pruebas de UI: sin Firebase real, registro push
remoto ni servidor HTTP local. Los comandos fallan en lugar de guardar cambios.
El argumento no existe en Release y tiene prioridad sobre los de emulador/push.

En iPhone 11, el alcance guiado es orden de lectura y etiquetas con VoiceOver,
navegación al caso, campos y cancelación de formularios, además de Dynamic Type.
Empezar en el listado, abrir el caso de mercado de ejemplo, revisar el formulario
de una acción y cancelarlo. No acredita backend, roles autenticados, persistencia
de comandos ni APNs.

El mantenedor confirma estas comprobaciones físicas de VoiceOver en iPhone 11:

- El listado se lee completo y el caso se anuncia como botón.
- El detalle se abre y puede recorrerse sin saltos ni bloqueos de foco.
- La confirmación de aceptación se lee; al pulsar Volver sin confirmar, el foco
  regresa a Aceptar cobertura.
- El formulario de ausencia permite seleccionar turno y escribir un motivo de
  prueba; al pulsar Volver sin guardar, el foco regresa a Comunicar ausencia.

Estas comprobaciones acotadas de VoiceOver quedan superadas por observación del
mantenedor. Siguen pendientes Dynamic Type físico, TalkBack y transporte real
APNs/FCM aislado.


### Hallazgo de Dynamic Type físico — 2026-09-28

Con el tamaño máximo de accesibilidad en iPhone 11, el mantenedor indica que el
resto del flujo es usable, pero aporta capturas con títulos de navegación y valor
del selector de turno truncados. Esta comprobación aún no está superada. La
corrección mueve los títulos a encabezados multilínea dentro del contenido
desplazable en tamaños de accesibilidad y muestra los turnos como opciones en
filas con texto multilínea. Falta repetir estos dos puntos en el dispositivo; las
observaciones previas de VoiceOver corresponden a la versión probada y conviene
comprobar de nuevo el foco tras el cambio.

La app Debug corregida está instalada y abierta en iPhone 11. La inspección en
ejecución con AX5 y español en iPhone 17 confirma los encabezados completos y
el turno seleccionado sin recortes. SwiftLint estricto pasa; los resultados
nativos confirman 21 comprobaciones unitarias en iPhone 11 y cuatro de UI en
simulador, tras un timeout al iniciar la automatización física. Falta la
comprobación del mantenedor sobre la versión corregida.


El mantenedor confirma que el contenido corregido se lee completo con texto
máximo en iPhone 11. Tras su observación sobre el desplegable anterior, el selector
conserva ahora el estilo automático original en tamaños normales y usa opciones
en filas multilínea solo en tamaños de accesibilidad. Ambos estilos comparten
la selección del borrador. Falta comprobar el desplegable y la vuelta con tamaño
normal. Abrir desde el icono no conserva el argumento del ensayo: hay que lanzar
de nuevo con `-coverageAccessibilityRehearsal` para retomar el flujo aislado.


El mantenedor confirma la última comprobación con tamaño normal en iPhone 11:
el desplegable de turno se abre, permite seleccionar el turno de prueba y mantiene
la selección; Volver regresa sin guardar. Quedan completadas las comprobaciones
guiadas de iPhone dentro del alcance sin conexión descrito. Siguen pendientes
TalkBack físico y entrega real APNs/FCM aislada.


## Preparación de TalkBack en Android físico — 2026-09-28

Con los servicios demo anteriores activos, conectar la app Debug por USB; los
destinos de Auth y API siguen siendo los puertos locales fijos. Configurar solo:

```sh
adb -s DEVICE_ID reverse tcp:9098 tcp:9098
adb -s DEVICE_ID reverse tcp:8799 tcp:8799
adb -s DEVICE_ID shell am force-stop com.reguerta.user.debug
adb -s DEVICE_ID shell am start \
  -n com.reguerta.user.debug/com.reguerta.user.CoverageRehearsalActivity \
  --ez coverageUsbRehearsal true
```

Terminar la app Debug antes de cambiar entre transporte de emulador y USB: el
ViewModel conserva su adaptador durante la vida de la actividad. Sin el extra se
mantiene el host del emulador. No se admite un hostname arbitrario. Al terminar,
retirar solo esos dos mapeos USB, detener los servicios demo propios y eliminar
el enlace temporal de dependencias de functions.

Xiaomi 21081111RG / Android 14 (API 34) conectado, APK Debug instalado y login
aislado visible. TalkBack está instalado; el agente no lo ha activado. El dispositivo
rechaza los toques inyectados por USB, por lo que el mantenedor introduce las
credenciales ficticias manualmente. Login por USB y TalkBack físico pendientes.
Validación local: 502 comprobaciones unitarias superadas; lint conserva 135 avisos
y dos sugerencias. La ejecución conectada en API 29 completa 23 comprobaciones y
tres salidas por condiciones opt-in (el XML las marca como fallos, pero son
`AssumptionViolatedException` por flags de ensayo desactivados). Build de Functions correcto.

Una reconexión USB elimina los mapeos adb reverse. Si falla el login de ensayo,
comprobar `adb reverse --list` y restaurar los dos mapeos antes de repetir las
credenciales. Durante la preparación se reconectó el transporte y desaparecieron
ambos mapeos. Tras restaurarlos, peticiones HTTP desde el teléfono alcanzaron Auth
(200) y el servidor API (404 en `/`, cuyo endpoint es `/coverage`). Se confirmó
aparte el login de la cuenta ficticia en Auth. Falta repetir el login desde la app.


El mantenedor confirma login por USB con el socio ofertado, lectura del caso con
el aviso de activación de TalkBack, recorrido completo del detalle y lectura de
la confirmación con recuperación del foco al cancelar. Sigue pendiente el
formulario de ausencia: la API local devuelve un turno de mercado habilitado
para `a`, pero volvieron a desaparecer los mapeos USB al reconectarse el transporte.
Se restauraron ambos puertos; falta actualizar la app y continuar la prueba.
No se modificaron datos de prueba ni reglas de negocio para habilitar el botón.


### Comprobaciones guiadas de TalkBack físico superadas — 2026-09-28

En el Xiaomi conectado / Android 14, el mantenedor confirma lectura del caso con
el aviso de activación, recorrido completo del detalle, lectura de la confirmación
y recuperación del foco al cancelar. Tras entrar como `a@example.test`, también
puede seleccionar el turno y escribir un motivo de prueba en el formulario de
ausencia; cerrarlo sin guardar devuelve el foco a Comunicar ausencia. El botón
deshabilitado anterior se observó cuando seguía `d@example.test` en el formulario
de login; no se cambió ninguna regla de negocio. Las reconexiones USB obligaron
a restaurar los dos puertos fijos durante el ensayo. Falta revisar el tamaño
máximo de texto en el dispositivo físico.

### Detalle con XXL en Android físico — 2026-09-28

El mantenedor selecciona XXL, el extremo derecho de Ajustes de fuente de Xiaomi.
La actividad de ensayo informa `fontScale=1.5`; la escala anterior era 1.33. La
captura del listado muestra tarjetas legibles y el mantenedor confirma que todo
el detalle de mercado se lee sin cortes ni solapamientos. El aumento es moderado;
esto acredita el ajuste XXL ofrecido por el dispositivo, no una escala 2.0.
Queda pendiente el formulario de ausencia con XXL. Solo se actualizan notas de
aceptación; no se repiten pruebas automáticas.

### Teclado sobre los botones en Android físico — 2026-09-28

El mantenedor puede escribir el motivo con XXL, pero el teclado tapa Volver;
una captura física confirma el problema. El diálogo pasa a gestionar sus insets
y aplica el espacio seguro fuera de la superficie desplazable, de modo que el
teclado y las barras del sistema limitan la altura disponible. La prueba de
regresión con escala 2.0 espera al teclado real, desplaza hasta Volver, lo pulsa
mediante un toque y comprueba el cierre sin cambiar el snapshot ni crear comandos.

Validación: 502 tests unitarios correctos; lint sin errores (135 avisos previos y
dos sugerencias); compilación de APK Debug y tests correcta. Pasan las tres pruebas
opt-in de cobertura en API 29, incluida la regresión de teclado (sin omisiones).
Logs: `/tmp/hu084-ime-build.log`, `/tmp/hu084-ime-connected.log`. La APK Debug con
configuración solo de demostración queda instalada en el Xiaomi; falta confirmar
la corrección física. Se elimina la configuración Google sintética tras compilar.

El mantenedor confirma después el flujo corregido en el Xiaomi físico: con XXL
y el teclado abierto puede escribir el motivo, desplazarse hasta Volver y cancelar
sin guardar. Queda completada la comprobación física guiada de texto máximo con
escala 1.5; la escala 2.0 solo se acredita en emulador. Tras validar solo cambia
documentación. Se detienen los emuladores/API de ensayo y se eliminan los dos
mapeos USB y el enlace temporal de dependencias. Se reabren Ajustes de fuente para
que el mantenedor restaure XL. Sigue pendiente la entrega real APNs/FCM aislada.

### Preparación del transporte real APNs/FCM — 2026-10-04

El mantenedor confirma que las notificaciones funcionaban antes de remodelar los
turnos. Se prepara una comprobación de regresión del payload y apertura de
coberturas con las apps Debug existentes. La preparación es local: **todavía no
se han ejecutado** los registros ni envíos descritos a continuación.

Proyecto Firebase `reguerta-9f27f`; app Android Debug
`1:195744802339:android:65308f6405a03baaadb396` (`com.reguerta.user.debug`); app iOS
Debug `1:195744802339:ios:3fa2544ff8ed478aadb396`
(`com.plusprojects.Reguerta.debug`). La configuración SDK real debe coincidir;
se rechazan archivos sintéticos de emuladores y apps Release. Comprobar firma,
credenciales APNs existentes y permiso de notificaciones antes de diagnosticar
la recepción. Obtener autorización explícita para registrar los dispositivos y
realizar hasta tres envíos FCM individuales por teléfono en este proyecto. Esa
autorización no incluye modificar configuración APNs/Firebase.

- Android: compilar `app:assembleDebug -PcoverageRemotePushRehearsal=true`. El
  launcher entra al caso en memoria; el servicio Messaging Debug seleccionado
  no sube registros de dispositivos al backend. `register()` solicita el registro
  FCM y `onRegistered` exporta el FID confirmado, también en renovaciones.
  Activity y servicio usan el proceso principal para disponer de Firebase.
- iOS: primer arranque Debug con `-coverageRemotePushRehearsal`. La preferencia
  persiste cuando el sistema arranca la app sin argumentos.
  `-disableCoverageRemotePushRehearsal` la borra; los argumentos de mock o ensayo
  local también la desactivan y tienen prioridad. Se reutilizan los delegados
  APNs/Messaging, con dependencias en memoria y token guardado solo localmente.
- Ambas apps abren el evento fijo `coverage-` seguido de `84` repetido 32 veces,
  que resuelve `preview-case`. Los comandos no guardan cambios. La prueba cubre
  transporte real y navegación nativa; no acredita acceso al backend real de
  coberturas, persistencia de dispositivos autorizados, triggers ni despliegue.

Exportar el destino a un directorio privado fuera del repositorio (permisos 0700,
archivo 0600), sin mostrar su contenido. En Android, redirigir a ese archivo
`adb exec-out run-as com.reguerta.user.debug cat no_backup/coverage-push-destination.json`.
En iOS copiar `Documents/coverage-push-destination.json` desde el contenedor de la
app Debug con Xcode/devicectl. El ensayo iOS borra el export anterior antes de iniciar Firebase y solo lo
genera tras obtener el token FCM después del registro APNs de este arranque. Un
callback temprano con token cacheado no puede marcar el dispositivo como listo.

Con dependencias de Functions y `npm run build`, desde la raíz del repositorio:

```sh
node functions/scripts/coverage-remote-push.cjs --destination /PRIVADO/destination.json
```

Por defecto solo genera un plan offline con metadatos y hash; no muestra FID/token.
Tras la autorización concreta, usar ADC autenticado para el mismo proyecto y una
ruta de recibo nueva por envío previsto:

```sh
node functions/scripts/coverage-remote-push.cjs --destination /PRIVADO/destination.json \
  --send --confirm-project reguerta-9f27f --receipt /PRIVADO/foreground-receipt.json
```

El script usa un único destino exportado, sin topics ni envíos colectivos. iOS
hace un solo POST HTTP v1 sin redirecciones ni reintentos (el SDK Admin reintenta
algunos errores internamente); Android conserva el transporte existente. El recibo
exclusivo impide reutilizar accidentalmente la ruta; un resultado desconocido exige
revisar antes de reintentar. La aceptación del proveedor no prueba recepción. Anotar dispositivo, estado, resultado, llegada y apertura.

| Estado | iPhone | Android | Resultado esperado |
| --- | --- | --- | --- |
| Primer plano | Superado: recepción real y apertura confirmada | Superado: recepción real y apertura confirmada | Aparece el aviso; tocarlo abre la cobertura de ejemplo |
| Segundo plano | Superado: recepción y apertura confirmadas | Superado: recepción y apertura confirmadas | Aviso del sistema; tocarlo abre el mismo caso |
| Proceso cerrado | Superado: proceso ausente antes del envío; apertura confirmada | Superado: proceso ausente antes del envío; apertura confirmada | El aviso inicia Debug directamente en el mismo caso |

En Android pasar a segundo plano y terminar el proceso para la prueba en frío;
no usar force-stop antes de enviar, porque bloquea la recepción normal de push.
Limpiar el aviso anterior y volver al listado entre casos.

Al terminar, desactivar la preferencia iOS y borrar su export del contenedor;
borrar el export Android en `no_backup` y reinstalar Debug normal sin la propiedad
Gradle. Eliminar los destinos del Mac y los avisos de prueba. Conservar únicamente
recibos sin credenciales; no borrar registros FCM normales como parte de la limpieza.

Validación local: pasan 503 unitarias Android; compilan Debug normal y Debug con
opt-in; lint termina sin errores y con los 135 avisos/dos hints existentes. La
batería conectada normal en API 29 ejecuta 23 comprobaciones; otras cuatro opt-in
salen por `AssumptionViolatedException` (el envoltorio XML las etiqueta como
fallos, pero no son aserciones fallidas). En iOS pasan seis casos Swift Testing y
cuatro de UI smoke en iPhone 17 / iOS 27.2, dispositivo
`0B3A9F32-B9D5-4ED5-A13F-CB66F7917E75`, compilados con Xcode 27.0. No hay runtime
iOS 26; el destino inicial iOS 27.0 tampoco puede ejecutarse porque su ruta de
runtime no está disponible. No se acredita el release gate completo. SwiftLint
pasa; permanecen dos avisos existentes de extracción de metadatos AppIntents en
las tareas de compilación de tests. Pasan lint/build de Functions y las dos
pruebas de límites del emisor. Corregidos los hallazgos de revisión independiente:
prioridad del modo local iOS y espera de registro FCM Android. No se han realizado
registros, recepción real, despliegues ni escrituras de negocio compartidas.

#### Instalación en iPhone 11 — 2026-10-04

El iPhone 11 conectado usa iOS 27.2. App Debug compilada e instalada, con identidad
de bundle/proyecto/app, `aps-environment=development`, firma de desarrollo y
provisión para el dispositivo verificadas. No se ha arrancado ni registrado el
ensayo y no se ha enviado ningún mensaje FCM. La configuración SDK se ha leído
de la app Debug Firebase existente y queda ignorada por Git.

La revisión previa detectó que un callback con token cacheado podía exportar un
destino antes de APNs. Ahora se borra al arrancar y se espera al fetch explícito
posterior a APNs; las renovaciones posteriores pueden actualizarlo. Un token nil
borra el archivo. El revisor independiente ha verificado la corrección. Pasan
cuatro casos Swift Testing en iPhone 17 / iOS 27.2, incluida la regresión del ciclo
del destino y la política AppDelegate existente, y build-for-testing físico Debug.
Persisten los avisos anteriores de metadatos AppIntents en targets de tests. Este
punto no acredita recepción APNs/FCM.

#### Primer intento autorizado en iPhone — 2026-10-04

El mantenedor autorizó registro y hasta tres avisos solo a este iPhone y confirmó
la pantalla de ejemplo abierta. El registro APNs/FCM nuevo exportó el destino
privado. Se realizó un POST HTTP v1 en primer plano, rechazado con HTTP 401,
`UNAUTHENTICATED`, `THIRD_PARTY_AUTH_ERROR`. Ningún destino aceptado y ningún callback
de recepción en primer plano observado. El error apunta a credenciales APNs
inválidas o ausentes para la app Debug, sin demostrar un fallo de navegación de
coberturas. [Referencia FCM](https://firebase.google.com/docs/cloud-messaging/error-codes).
Aún no se ha identificado qué credencial concreta falta o es inválida. Quedan dos
intentos autorizados sin usar; no hubo reintentos ni envíos en segundo plano/frío.

La revisión del emisor detectó reintentos internos del SDK Admin. El ensayo iOS
ahora hace un solo POST con fetch nativo, sin redirecciones y con timeout de 15 s.
Pasan siete tests del emisor, lint/build de Functions y revisión independiente.
El transporte Android conserva el SDK; hay que contemplar sus reintentos internos
antes de prometer un número estricto de peticiones HTTP en esa plataforma.

Se abrió Cloud Messaging en modo lectura, pero el navegador exige iniciar sesión.
No se han cambiado claves/certificados APNs, configuración Firebase, app de
producción ni registros de negocio. El destino privado y el primer recibo sin
credenciales se conservan solo para esta sesión pendiente; limpiar al completarla.

#### Diagnóstico de configuración APNs — 2026-10-04

Tras iniciar sesión el mantenedor, se revisó en lectura Cloud Messaging de
`reguerta-9f27f`, ruta `settings/cloudmessaging/ios:com.plusprojects.Reguerta.debug`.
La app seleccionada es iOS Reguerta Debug. La consola indica explícitamente que
no tiene clave APNs de desarrollo ni de producción, ni certificado APNs de
ninguno de los dos entornos. Esta configuración ausente explica el primer
`THIRD_PARTY_AUTH_ERROR`; no demuestra una regresión de navegación de turnos.

Siguiente paso: comprobar si se conserva una clave `.p8` activa del equipo Apple
correcto que permita Sandbox y el bundle Debug. No presuponer que sirve una clave
limitada a Production o a otro topic. Configurar solo la clave de desarrollo de
Debug tras autorización; la introducción de credenciales corresponde al mantenedor.
No se ha localizado, creado, subido, sustituido ni revocado ninguna clave. No hubo
más envíos; quedan dos intentos autorizados. Consola abierta en APNs de Debug.

#### Clave de desarrollo subida; recepción en primer plano — 2026-10-04

El mantenedor confirma que subió la clave APNs conservada. La revisión en lectura
de Firebase muestra una clave de autenticación de desarrollo en iOS Reguerta
Debug, con el mismo equipo Apple que la app Debug firmada. El agente no ha subido
ni modificado la clave ni ha cambiado configuración APNs de producción.

Se volvió a arrancar el ensayo Debug en el iPhone 11 conectado y se exportó un
destino nuevo tras APNs; el hash del token coincide con el del primer intento.
Intento autorizado 2: un único POST HTTP v1, aceptado para un destino. La consola
de la app registra un callback `Foreground push received` y ningún error de
registro APNs. Queda confirmada la recepción real en primer plano tras configurar
la clave de desarrollo. Pendiente la confirmación del mantenedor de tocar el aviso
y abrir el caso. Queda uno de los tres intentos autorizados; segundo plano y frío
siguen pendientes.

El mantenedor confirma que tocar el aviso recibido en primer plano abre el detalle
de la cobertura de ejemplo en el iPhone 11 físico. Recepción y apertura en primer
plano confirmadas. Siguiente: recepción/apertura en segundo plano con el último
intento autorizado. La prueba en frío queda pendiente y necesitará un intento
adicional autorizado, porque el rechazo inicial por APNs consumió el intento 1.

Tras confirmar el mantenedor la app en segundo plano y la pantalla de inicio
visible, el intento autorizado 3 hizo un POST HTTP v1 aceptado para un destino.
Recibo: `/tmp/hu084-iphone-push-0g9rul0r/03-background-receipt.json`. La llegada
y apertura físicas quedan pendientes de confirmación del mantenedor. Se han
consumido los tres intentos autorizados; no enviar la prueba en frío sin
autorización adicional.

El mantenedor confirma que el aviso en segundo plano funcionó y abrió Coberturas
de turnos; después comunica que ha cerrado la app. La inspección de procesos ya
no muestra el ejecutable Debug instalado. Segundo plano superado; arranque en frío
preparado, sin cuarto mensaje enviado. El primer intento rechazado consume parte
del límite explícito de tres, por lo que se solicita uno adicional.

El mantenedor autoriza expresamente un intento adicional para arranque en frío.
Antes del envío, la inspección de procesos confirma que el ejecutable Debug no
está activo. El intento 4 realiza un POST HTTP v1 y FCM acepta un destino. Tras el
envío aparece un proceso Debug nuevo (PID 2087), sin que el agente arranque la app.
La apertura directa del caso sigue pendiente de confirmación explícita del
mantenedor posterior a este aviso. Recibo:
`/tmp/hu084-iphone-push-0g9rul0r/04-cold-receipt.json`. El intento adicional queda
consumido; no hay más envíos autorizados.

#### Aceptación final del transporte en iPhone — 2026-10-04

Después del intento 4, el mantenedor confirma que la app abrió la cobertura de
ejemplo. Superados los tres estados de APNs/FCM real en el iPhone 11 físico:
primer plano, segundo plano y proceso cerrado. Se realizaron cuatro intentos de
un único POST cada uno: uno rechazado por falta de configuración APNs de Debug y
tres entregas aceptadas con apertura confirmada tras configurar la clave de
desarrollo. Los tres casos de entrega real en Android siguen pendientes. Esta
aceptación acredita el transporte y la apertura nativa del ejemplo en memoria;
no valida comandos autenticados del backend, escrituras de negocio ni activación
en producción.

Limpieza verificada en la misma instalación Debug: la preferencia persistida del
ensayo remoto está ausente/desactivada tras un arranque sin conexión, y el destino
exportado se sobrescribió con `{}` y se volvió a leer sin token. Se eliminaron las
dos copias privadas del destino en el Mac y la copia temporal de preferencias;
se conservan los recibos sin credenciales. Solo se detuvo el proceso Debug
verificado. La clave APNs del mantenedor sigue configurada; no se envió otro aviso.

#### Conexión Android y comprobación del APK — 2026-10-04

El Xiaomi 21081111RG (Android 14 / API 34) aparece autorizado en ADB tras mover
su cable a otro puerto directo del Mac. Antes macOS no detectaba ningún teléfono
por USB y Studio conectaba correctamente con ADB; no hay evidencia que atribuya
el problema a la actualización de Android Studio.

Se obtuvo en lectura la configuración real del SDK Debug y se comprobaron los
IDs de proyecto/app anteriores. Pasa `app:assembleDebug
-PcoverageRemotePushRehearsal=true`. El APK final contiene el paquete/firma Debug,
el servicio remoto del ensayo (sin el servicio de dispositivos de negocio) y la
actividad de ensayo en el proceso principal. Se conserva una copia privada del
APK Debug instalado previamente para restaurarlo. El permiso de notificaciones
está desactivado. No se ha instalado/abierto el APK de ensayo; el registro y los
envíos esperan autorización específica para Android. El transporte Android
existente puede reintentar internamente (hasta cinco intentos HTTP por envío
lógico): los tres estados previstos no equivalen a un límite estricto de tres POST.

El mantenedor autorizó después el registro de este Android Debug y las tres
pruebas lógicas, incluidos los reintentos normales del SDK. La instalación y la
redirección desde el launcher al ensayo aislado funcionaron. `onRegistered`
exportó el destino confirmado; su copia privada en el Mac pasa el plan sin red
del emisor para esta app Debug exacta. Todavía no hay envíos: el diálogo de
permiso de notificaciones de Android espera la respuesta del mantenedor.

#### Aceptación del transporte Android en primer plano — 2026-10-04

En el mismo Xiaomi 21081111RG / Android 14 / API 34, `POST_NOTIFICATIONS` ya está
concedido y `CoverageRehearsalActivity` estaba reanudada antes del primer envío
lógico FCM desde `reguerta-9f27f`. El destino registrado ya había pasado el plan
sin red del emisor. FCM aceptó un destino (`acceptedTargetCount=1`) y el mantenedor
confirma que recibió el aviso, lo tocó y abrió la cobertura de ejemplo. Transporte
y apertura en primer plano superados. Siguen pendientes segundo plano y proceso
cerrado; quedan dos envíos lógicos autorizados. Recibo:
`/var/folders/wt/r327qtw12_s5tbbcnx9dzqv80000gn/T/hu084-android-push-uyn4qyns/01-foreground-receipt.json`.

El segundo envío lógico fue aceptado para un destino. Antes del envío, la
inspección de actividades mostraba el launcher MIUI reanudado y el proceso Debug
PID 15319 aún activo, acreditando el estado en segundo plano. El mantenedor
confirma después la recepción y la apertura de la cobertura de ejemplo:
transporte y apertura en segundo plano superados. Solo queda pendiente la prueba
con proceso cerrado, con un envío lógico autorizado disponible. Evidencias en el
mismo directorio privado: `02-background-preflight.json` y
`02-background-receipt.json`.

El tercer envío lógico fue aceptado para un destino después de que el mantenedor
volviera a Inicio y se terminara el proceso Debug mediante `am kill`. Antes del
envío se verificaron el launcher MIUI reanudado, ausencia de procesos del paquete
Debug y de procesos secundarios, `stopped=false` y permiso de notificaciones
concedido. No se utilizó `force-stop`. El mantenedor confirma la recepción y la
apertura y aclara después que solo seguía la tarjeta en Recientes y que no abrió
la app manualmente. Junto con la ausencia del proceso verificada antes del envío,
esto confirma que el caso con proceso cerrado está superado. Los tres envíos
lógicos autorizados están consumidos; no hay más envíos autorizados. Evidencias
en el mismo directorio: `03-cold-preflight.json` y `03-cold-receipt.json`.

Resultado final Android: los tres envíos lógicos autorizados fueron aceptados
para un destino cada uno, con recepción, toque y apertura del caso de ejemplo
confirmados en primer plano, segundo plano y con proceso cerrado. La matriz de
transporte real queda superada 3/3 tanto en el Xiaomi físico como en el iPhone.
Esto verifica el transporte y la apertura nativa del ejemplo, no los comandos
autenticados del backend, las escrituras de negocio ni la activación en producción.

Limpieza Android completada: tras los envíos y las confirmaciones se detuvo Debug
y se eliminó su exportación privada del destino. Se restauró exactamente el APK
Debug instalado antes del ensayo y su SHA-256 en el móvil coincide con la copia
guardada. Se conservaron los datos de la app. Se borraron el destino del Mac y
las dos copias temporales de APK; no se revocó el registro Firebase normal. Los
recibos sin credenciales y `cleanup-verification.json` permanecen en el directorio
privado de evidencias. No hubo más envíos durante la limpieza.


## Ensayo de formularios administrativos — 2026-10-26

La preparación usa exclusivamente el proyecto demo fijo y reinicia sus datos
locales; detén antes otros ensayos de coberturas. No utiliza Firebase compartido,
Sheets ni notificaciones reales. Con Node 22 y Java compatible, desde `functions`:

```sh
npm run build
firebase emulators:exec --config ../firebase.coverage-emulator.json \
  --project demo-reguerta-hu084-coverage --only firestore,auth \
  'GCLOUD_PROJECT=demo-reguerta-hu084-coverage METADATA_SERVER_DETECTION=none node test/shift-coverage-administration-native-rehearsal.cjs membership'
```

Abre la entrada de ensayo de la app Debug actual y entra con
`admin@example.test` / `local-fixture-password`. La fecha virtual es 01/06/2026 UTC.
Abre la administración de reservas y excepciones.

1. En **Socio de ensayo: reserva**, aplica la situación actual y confirma. Deben
   activarse ambas reservas. Repite: no debe cambiar la fecha de entrada.
2. **Socio de ensayo: baja permanente** ya está inactivo y tiene una compensación
   de reparto pendiente. Aplicar su situación conserva esa compensación. Abre la
   baja permanente y vuelve sin confirmar: no cambia nada. Después escribe un
   motivo y confirma la cancelación permanente; debe conservarse en el historial
   una compensación cancelada. La app nunca desactiva la cuenta del socio.
3. Comprueba volver, escribir el motivo con teclado, texto máximo y VoiceOver o
   TalkBack. Actualizar no repite silenciosamente una operación incierta: el
   reintento es explícito y conserva la operación original. Cambiar de sesión
   elimina formularios y datos privados de la sesión anterior.
4. Detén y reinicia el mismo comando cambiando `membership` por `spacing`, y
   vuelve a entrar. En esta preparación el mantenimiento está cerrado: no se
   pueden modificar reservas o bajas, pero sí autorizar una pareja concreta.
   Revisa sus fechas y vueltas, escribe el motivo de fuerza mayor y confirma.
   Al actualizar desaparece esa pareja pendiente; no se publica ni cambia un turno.

Cada modo reinicia intencionadamente los ejemplos. Añadir `--smoke` después del
modo verifica la preparación con Auth/HTTP emulados y termina. Esto no acredita
accesibilidad física. Las nuevas comprobaciones manuales están pendientes; la
matriz anterior de coberturas y notificaciones no valida estos nuevos formularios.

En el iPhone físico se conserva la entrada `-coverageAccessibilityRehearsal`,
con ejemplos en memoria que ahora incluyen la lista y los formularios de
administración. Sirve para lector, texto, teclado, navegación y cancelación;
intencionadamente no guarda comandos y no acredita una escritura al backend.
El ensayo autenticado anterior se utiliza en Simulator (o en emulador Android/
USB reverse verificado), donde las direcciones locales resuelven correctamente.
No se añade un nuevo puente de red para el iPhone físico.


### Preparación administrativa física — 2026-10-26

App Debug actual instalada en el iPhone 11/iOS 27.2 conectado y desbloqueado.
La compilación/apertura física con Xcode 27.1 pasó sin avisos ni errores del
compilador. Tras restaurar el estado temporal de Xcode, devicectl abrió de nuevo
el ensayo de accesibilidad sin conexión. Primera comprobación nueva: en
«Reservas y excepciones», leer «Beatriz de prueba», inactividad, una compensación
de reparto pendiente y los botones «Actualizar situación» / «Registrar baja permanente».
La preparación está verificada; lectura, foco, texto y teclado aún requieren
observación del mantenedor. Abrir, escribir y cancelar; no enviar comandos offline.


### VoiceOver: ficha administrativa confirmada — 2026-10-26

El mantenedor confirma en el iPhone 11 preparado que se lee toda la ficha de
«Beatriz de prueba», incluido el estado inactivo, una compensación pendiente y
los botones «Actualizar situación» y «Registrar baja permanente». Esta lectura
queda superada. Siguen pendientes los formularios, volver y recuperar el foco,
la pareja de la excepción, texto máximo y teclado. No se ha enviado ningún comando.


### Actualizar situación: lectura y retorno corregido — 2026-10-26

La explicación completa se lee correctamente. El mantenedor detectó que, al
volver, el foco iba a «Atrás» en la parte superior. Se corrigió el retorno en la
vista que presenta el formulario con el foco accesible de SwiftUI, una sola vez
al terminar el cierre y comprobando sesión y disponibilidad del botón. La versión
corregida está compilada, instalada y abierta en el iPhone; el mantenedor confirma
que «Volver» ahora devuelve el foco a «Actualizar situación». No se envió ningún
comando. Los retornos de baja/excepción y texto/teclado siguen pendientes.


### VoiceOver: baja permanente confirmada — 2026-10-26

El mantenedor confirma la lectura completa del aviso, «Motivo», confirmación de
anulación y «Confirmar» inicialmente deshabilitado. Al pulsar «Volver», el foco
regresa a «Registrar baja permanente». No se confirmó ni guardó la operación.
Sigue la comprobación de la pareja de excepción y los casos de texto/teclado.


### VoiceOver: pareja de excepción y retorno confirmados — 2026-10-26

El mantenedor confirma la lectura completa de la propuesta de Ana de prueba,
con 06/01/2027 (vuelta 3) y 17/02/2027 (vuelta 4), y el retorno del foco al
botón de excepción tras «Volver». Quedan comprobados físicamente los tres
retornos administrativos del binario corregido. No se envió ningún comando;
siguen pendientes edición de motivo/confirmación, texto máximo y teclado.


### Motivo y casilla de baja comprobados; cierre de teclado — 2026-10-26

El mantenedor confirma que escribir «Prueba» mantiene «Confirmar» deshabilitado
hasta marcar la casilla; entonces se habilita. Volvió sin confirmar. Observa
que el teclado sigue abierto al mover el foco de lectura de VoiceOver fuera del
campo: esto no implica finalizar la edición. El formulario administrativo añade
un botón nativo «Ocultar teclado» que conserva motivo y casilla. «Volver» también
termina la edición antes de cerrar. Quedan pendientes la comprobación física de
este cierre y el tamaño máximo de texto.


### Ocultar teclado confirmado en iPhone — 2026-10-26

Tras instalar el ajuste, el mantenedor confirma que «Ocultar teclado» cierra
el teclado de software y conserva «Prueba» en la baja permanente. La compilación
física no presenta avisos ni errores. No se ha enviado la operación. Sigue la
comprobación de tamaño máximo de texto.


### Texto máximo de baja y selección táctil — 2026-10-26

Con tamaño máximo de accesibilidad, el mantenedor confirma que el título, aviso
y casilla de baja se leen completos y que Motivo/Volver son accesibles mediante
desplazamiento. Sigue la excepción y el teclado con ese tamaño. Los nuevos tests
detectan además que el toque físico de un botón de socio podía abrir la primera
acción de su fila. Se separa cada botón con estilo explícito y objetivo táctil
propio; se repiten los tests sin modificar sus expectativas. La lectura y
activación mediante VoiceOver ya comprobadas no equivalen a esta selección táctil.


Los tests de teclado originales pasan 2/2 tras separar los objetivos táctiles:
comprueban ambos formularios, teclado de software real, ocultación sin perder
el motivo y cancelación mientras se escribe. Las cuatro comprobaciones UI-smoke
previas pasaron por separado. La baja con texto máximo está confirmada; siguen
la excepción y el teclado con ese tamaño. El último ajuste táctil se instalará
y comprobará físicamente después de la revisión actual de pantalla.


### Excepción con texto máximo confirmada — 2026-10-26

El mantenedor confirma, con texto máximo de accesibilidad en iPhone 11, la
lectura completa de propuesta, fechas y vueltas, y el acceso a Motivo/Volver
mediante desplazamiento. Sigue el teclado con ese tamaño y la actualización/
comprobación táctil final. No se envió ninguna operación.


### Teclado con texto máximo confirmado — 2026-10-26

El mantenedor confirma que «Volver» sigue accesible con teclado abierto y texto
máximo, «Ocultar teclado» conserva lo escrito y se puede volver sin confirmar.
Quedan cubiertas las comprobaciones acotadas de lectura, retorno, motivo/casilla,
texto y teclado del ensayo en iPhone. Sigue la instalación y comprobación táctil
de la última separación de botones; Android físico y la validación final son
comprobaciones independientes.


### Último ajuste táctil instalado en iPhone — 2026-10-26

La app Debug con los botones independientes está instalada y abierta en iPhone
11/iOS 27.2. Compilación física sin avisos/errores; esquema, proyecto y catálogo
temporales restaurados. Falta el toque directo, con VoiceOver desactivado y texto
habitual: abrir/cancelar Actualizar situación, Baja permanente y Excepción,
verificando sus contenidos distintos sin confirmar. Los nuevos formularios
Android aún requieren su propia prueba física.


### Aceptación física acotada del bloque administrativo iOS — 2026-10-26

El mantenedor confirma en el último binario que cada uno de los tres botones abre
su formulario correspondiente mediante toque directo y que puede volver sin
confirmar. Queda completada la matriz acotada en iPhone 11/iOS 27.2: lectura
VoiceOver, retorno a cada botón, motivo/casilla, texto máximo, teclado y selección
táctil independiente. El ensayo sin conexión no envía operaciones al backend.
La prueba física de los nuevos formularios Android queda pendiente por separado;
se está renovando el gate completo de iOS con todas las correcciones.

### Administración física de pertenencia Android — 2026-10-27

El mantenedor confirma lo siguiente en el Xiaomi físico / Android 14, usando
el ensayo autenticado `membership` del proyecto demo fijo:

- TalkBack lee el formulario de situación de reserva y, al cancelar, el foco
  vuelve al botón que lo abrió. Se leen el aviso de baja permanente y Motivo;
  Confirmar está deshabilitado con el motivo vacío. Escribir `Prueba` habilita
  Confirmar, el gesto Atrás del sistema oculta el teclado conservando el motivo
  y cancelar devuelve el foco al botón de baja.
- Está seleccionado el XXL nativo de Xiaomi y la escala informada es 1.5. El
  texto se lee, el contenido se desplaza y Volver queda accesible con el teclado
  de software abierto. El intento de ajuste a 2.0 por shell fue rechazado por
  `WRITE_SETTINGS`; la escala no cambió ni se concedió ningún permiso adicional.
- Confirmar la situación activa ambas reservas, Reparto y Mercado. Repetir la
  operación mantiene sus fechas de entrada y la revisión de pertenencia, según
  la lectura posterior local. Aplicar la situación del ejemplo inactivo conserva
  su única compensación de reparto pendiente. La baja permanente explícita deja
  después cero pendientes y una compensación cancelada en el historial.

El backend usa la fecha virtual fija de la preparación, 01/06/2026 UTC. Estas
escrituras se limitan al demo local; no activan HU-084 ni afectan a Firebase
compartido, Sheets de producción o notificaciones reales. Siguen pendientes la
lectura, retorno de foco, texto grande/teclado de la excepción y la selección
independiente mediante toque directo. Las pruebas físicas anteriores de
coberturas y push constituyen evidencia separada.

### Aceptación física acotada de administración Android completada — 2026-10-27

En la preparación independiente `spacing`, el mantenedor confirma mantenimiento
cerrado y acciones de pertenencia deshabilitadas. TalkBack lee la propuesta de
Ana y la pareja exacta 03/09/2026/vuelta 1 a 15/10/2026/vuelta 2; el motivo vacío
deshabilita Confirmar, `Prueba` lo habilita y cancelar devuelve el foco al botón
de esa pareja. Con XXL nativo de Xiaomi/1.5, texto y controles se leen y desplazan
con el teclado abierto; ocultarlo conserva el motivo y Volver cancela.

Tras cancelar y desactivar TalkBack, el mantenedor abre esa misma pareja desde
su botón de la lista mediante toque directo y la autoriza. La lectura posterior
retira únicamente esa pareja, de 48 propuestas a 47. Se añaden exactamente una
excepción y una operación, vinculadas al actor `member-1`, `bundle-2026`, las
fechas/vueltas observadas y el motivo enviado. Los registros anteriores, incluidos
solicitud/configuración y vueltas, se mantienen iguales; siguen sin existir turnos
públicos ni candidatos de planificación persistidos. Tras reiniciar `membership`,
el toque directo abre correctamente los formularios de situación y baja permanente;
cancelar ambos conserva íntegra la lectura posterior local.

Junto con las observaciones de pertenencia anteriores, queda completada la matriz
acotada Android de estos formularios: lectura/foco/motivo/texto máximo nativo/
teclado/toque directo. Este resultado sustituye sus pendientes anteriores. La
escala es 1.5 y el reloj del backend sigue fijo en 01/06/2026 UTC. Todos los envíos
se limitan al demo local. Este checkpoint no cierra HU-084 ni acredita activación
compartida, cambios en producción o un gate iOS sin avisos; sus diagnósticos siguen
separados.

La limpieza restaura el APK Debug anterior sin borrar los datos de la app; la
lectura del APK instalado coincide con su SHA-256 original. TalkBack queda
desactivado y tamaño/densidad de pantalla se mantienen. La escala final del texto
es normal, 1.0, distinta del XXL/1.5 verificado al principio; se conserva ese ajuste
actual. Se detienen los servicios demo y se retiran los mapeos USB y el enlace
temporal de dependencias. La revisión de la historia enlaza las lecturas y la
evidencia de limpieza.

### Corrección de ubicación de la acción de teclado iOS validada — 2026-10-27

Los dos tests UI de teclado sin modificar reprodujeron los avisos de dimensiones
inválidas. El primer experimento con una condición inmutable del toolbar no los
eliminó y se revirtió exactamente. El log unificado, la simbolicación con `atos`
y los registros de una parada antes de la llamada identifican el emisor en el
runtime SwiftUI 26.5 probado: el `InputAccessoryBar.body` nativo entrega un ancho
fijo de infinito positivo a `FrameLayout`; ningún cálculo geométrico de la app
proporciona ese ancho.

La misma acción Ocultar teclado pasa a `topBarTrailing`, arriba del formulario
mientras Motivo tiene foco de edición, conservando texto, identificador, cierre
del foco y validaciones de motivo/casilla. Un encabezado de Form que admite varias
líneas y título de navegación vacío con tamaños de accesibilidad siguen el patrón
del otro formulario de coberturas y sustituyen el título de navegación truncado.

El resultado focalizado supera 6/6 tests UI sin modificar (dos de teclado y cuatro
smoke), con cero avisos runtime, de compilador o de analizador. Se refrescan dos
previews AX5 en el renderizador real iPhone 18 Pro Max/iOS 27.2. Cuatro capturas
runtime en iPhone 17/iOS 26.5 muestran ambos encabezados completos y los botones
Volver/Ocultar teclado legibles durante la edición. Son entornos distintos de
preview/runtime y evidencia visual, no aceptación física de VoiceOver. El manifiesto
es `/tmp/hu084-warning-final-focused-evidence.json`; el hash del código actual
`8877b7c3…` solo cambia un comentario respecto al `43ed5623…` probado que registra.

El gate completo canónico del código final `8877b7c3…` pasa en iPhone 17/iOS 26.5:
943 tests totales, 938 superados, cinco omisiones previstas y cero fallos. Los
resultados cerrados raíz/build/acción contienen cero avisos de compilador,
analizador o runtime. SwiftLint comprueba 521 archivos sin infracciones. Se
restauran exactamente cinco archivos originales, los 531 hashes de código y
configuración no cambian, se conservan las 28 claves administrativas de
localización previstas y se retiran las configuraciones demo temporales.
Evidencia: `/tmp/hu084-warning-corrected-summary.json`,
`/tmp/hu084-warning-corrected-result-object.json`,
`/tmp/hu084-warning-corrected-issue-counts.json`,
`/tmp/hu084-warning-corrected-cleanup.json` y
`/tmp/hu084-warning-corrected-release-gate.log`.

El mantenedor confirma ahora la comprobación física solicitada en iPhone 11/iOS
27.2 con el mismo código `8877b7c3…`: el ensayo sin conexión se ve con texto muy
grande, VoiceOver lee el encabezado completo de baja permanente de Beatriz y
Ocultar teclado arriba a la derecha, activarlo cierra el teclado conservando
`Prueba` y Volver devuelve el foco a Registrar baja permanente. No se pulsa
Confirmar ni se envía ningún comando al backend. Queda cerrada la comprobación
física solicitada del encabezado y control compartido mediante el formulario
de baja. La matriz física del 26/10 usaba la ubicación anterior; la excepción
posterior a esta corrección cuenta con runtime AX5 de Simulator y tests UI,
sin atribuirle otra observación física. El gate completo anterior sigue vigente
porque el código no cambia. Se registra por separado un aviso de extracción de
metadatos AppIntents de la herramienta de compilación física, distinto de los
diagnósticos de código y del resultado Simulator sin avisos. La revisión de la
historia conserva las rutas del diagnóstico y sus resultados. Este checkpoint
no acredita producción ni entrega por Git.

### Investigación del aviso de la herramienta AppIntents — 2026-10-27

El target no implementa AppIntents. En la especificación instalada de Xcode 27.1,
`LM_ENABLE_LINK_GENERATION=NO` se traduce a `-d`/`--disable`. Una prueba aislada
de la invocación física del procesador de metadatos, con salida temporal, termina
con código 0 pero sigue emitiendo un aviso: `Metadata extraction disabled by
--disable`. Sustituye el aviso anterior, sin resolverlo; las salidas originales
no cambian. Evidencia: `/tmp/hu084-appintents-disable-probe-summary.json`.

`LM_FILTER_WARNINGS` solo oculta diagnósticos y se descarta. La condición real
`LM_SKIP_METADATA_EXTRACTION` es interna de SwiftBuild; no se encontró un contrato
público y no se adopta. No cambian ajustes de compilación, imports ni código de
la app. Se reutilizan el gate corregido (938 superados, cinco omisiones previstas,
cero fallos/avisos) y las observaciones físicas acotadas anteriores porque esta
investigación/documentación no modifica código. El aviso externo de la herramienta
y los gates de activación real de la historia padre siguen abiertos; no se
atribuye entrega por Git.

## Composición autenticada de la app normal — 27/10/2026

Las rutas normales de Android/iOS usan el transporte HTTPS autenticado existente
y la sesión canónica de la cuenta. Reutilizan formularios y operaciones del ensayo,
sin otro login, credenciales de emulador ni otro motor de coberturas. La entrada
de Turnos permanece oculta hasta disponer de acceso para esa sesión exacta;
una respuesta antigua no puede habilitar otra cuenta, entorno o rol.

`resolveShiftCoverageAccess` acepta exactamente `{schemaVersion: 1, environment}`.
Su respuesta plana contiene versión de esquema, entorno, ID del socio, estado de
activación y revisión de política opcional. `shiftCoverage` acepta la consulta u
orden exacta existente y devuelve `{ok: true, data: ...}`; los errores usan el
contrato HTTP canónico normal. Ambos entornos comparten el store respaldado por
SDK. La app HTTP local conserva su restricción a develop y a tokens del emulador
fijo.

El nuevo registro privado `sourcePolicy.coverage` no concede permisos al cliente.
Una política ausente, deshabilitada o incorrecta mantiene cerrado el acceso, y la
composición exportada también permanece cerrada operativamente en el código.
Añadir ese registro no basta para activarla. Siguen pendientes el dueño de efectos,
los leases del archivo, el inventario de escritores, la entropía real, la migración
autorizada y la ratificación colectiva; se conservan las barreras provisionales
del planificador y de publicación.

Las pruebas actuales verifican aislamiento de cuenta/entorno y tokens revocados
con SDK en el backend local, además de admisión nativa, reintentos exactos y cambios
de sesión. La nueva aceptación Compose de Android usa repositorio/cliente reales
con transporte sustituido; no realiza operaciones compartidas de datos de negocio
ni notificaciones. iOS usa composiciones de sesión/repositorio deterministas y
previews renderizadas. No son recorridos desplegados ni físicos con el backend
compartido. Consultar la evidencia final fechada de `review.md` antes de elegir una
prueba de dispositivo. Este paso de preparación no necesita intervención en el
teléfono del mantenedor.
## Coordinación de Sheets y notificaciones — 2026-10-27

El siguiente bloque backend comparte el puntero del libro y el cercado de
particiones de HU-083 entre coberturas, importador y exportadores ordinarios.
Un posible lote registrado sólo se inspecciona al reintentar; los efectos ambiguos
conservan su puntero como `reconciliationRequired`. Recuperación sigue exigiendo
evidencia independiente de entrada cerrada y de invocaciones agotadas. Los avisos
usan un único propietario de bandeja/push tras verificar la proyección. El libro
local de ensayo incorpora particiones y versiones simuladas reales, conservando
los demás namespaces de la política de origen.

La conexión de las apps está subida como `be3fde49`; esta coordinación permanece
local hasta su propio checkpoint. No cambia código nativo ni la evidencia de
accesibilidad aceptada. No hace falta actuar en los móviles. ADR-0019 bilingüe y
`review.md` de HU-084 recogen los gates y límites; la activación sigue cerrada.
