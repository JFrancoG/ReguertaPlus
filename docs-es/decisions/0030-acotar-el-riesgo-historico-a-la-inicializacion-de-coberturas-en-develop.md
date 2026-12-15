# ADR-0030 · Aceptar la incertidumbre histórica para una inicialización de coberturas en Develop

## Estado

Aceptada el 24 de noviembre de 2026 para preparar el paquete y ensayarlo en local. El mantenedor decidirá sobre la ejecución después de revisar el paquete probado.

## Contexto

La migración de temporada está cerrada. La propietaria verificó la imagen completa del libro en la versión 313 de Drive, incluidas las 53 celdas y los dos marcadores. Firestore confirmó la corrección de la configuración de Develop con el mantenimiento cerrado. Dos transacciones independientes de solo lectura obtuvieron el mismo plan de inicialización a partir de los 124 documentos actuales.

Develop conserva cuatro recibos de barreras anteriores. Ninguno acredita que terminaran todas las operaciones ya enviadas a Firestore, Sheets y notificaciones. El control de entrada sigue registrando trabajo histórico sin trazabilidad. La ausencia de cambios en el libro no permite reconstruirlo. ADR-0026 aceptó esa incertidumbre para la migración de temporada. La inicialización de coberturas tiene su propia fuente, finalidad, recibo y autorización. [Decisión anterior](0026-accept-bounded-develop-historical-effect-risk.md).

## Decisión

Preparar una excepción para una sola inicialización, sobre el libro actual de Develop y la base predeterminada de `reguerta-9f27f`. Vincularla a la operación, la vista previa, la decisión, la huella de los datos de origen, la identidad del archivo, la versión nativa 313 y la imagen íntegra verificada. La transacción revisada crea 48 registros iniciales de socio, dos estados de saldo a cero, un recibo inmutable y su marcador vigente. El alta inicial de un socio no otorga un crédito. El mantenimiento y el acceso a coberturas siguen cerrados.

El acuerdo acepta posibles efectos tardíos procedentes únicamente de las fuentes históricas ya revisadas. Se conservan las pruebas de cierre, los contadores desconocidos y los recibos anteriores. La nueva operación tendrá su propia autorización de ejecución, vencimiento, identidad administradora vigente y observaciones de la propietaria y de administración según el acuerdo de Develop. Siguen siendo obligatorios los controles técnicos sobre escritores actuales, permisos, cambios de origen y entrada de eventos. [Acuerdo con la propietaria](0021-usar-mantenimiento-acordado-con-el-propietario-en-hojas-de-turnos.md) · [Acuerdo con administración de Develop](0022-cooperate-with-develop-firebase-administrators.md).

Antes de escribir, comparar el libro y todas las fuentes de Firestore con lo revisado y volver a validar la identidad de administración. Admitir una sola transacción de creación sobre los destinos acordados. Después, releer el recibo, los destinos, las fuentes y la imagen del libro. Una diferencia, actividad inesperada, permiso caducado o resultado incierto detienen la operación para inspección. Una lectura posterior puede acreditar el resultado ya guardado. No habilita un segundo envío, reversión, repetición de avisos antiguos ni apertura de la función. [Garantías de la inicialización](0020-inicializar-coberturas-desde-fuentes-canonicas-revisadas.md).

## Consecuencias

El paquete puede ejecutarse sin cambiar las celdas, el acceso al libro, los despliegues, los dispositivos ni la configuración de avisos. Una operación anterior todavía podría modificar datos o enviar un aviso después de la comprobación. El resultado debe conservar esa incertidumbre y cualquier diferencia que requiera investigación. Producción y las demás operaciones de Develop conservan sus condiciones de acceso. Los dos recorridos con las apps normales requieren que funcionen el inicio de sesión, el escritor de la hoja y el registro de dispositivos.
