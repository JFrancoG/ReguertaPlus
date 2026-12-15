# ADR-0031: Conciliar una aceptación ya aplicada en Develop

## Estado

Preparación local aprobada el 24 de noviembre de 2026. El despliegue y la ejecución en Develop requieren una decisión operativa posterior. Esta decisión acota un caso del [ADR-0019](0019-coordinar-proyecciones-y-notificaciones-de-coberturas.md).

## Contexto

El socio aceptó el reparto desde la notificación en Android. Firestore registró en una transacción la aceptación y la asignación pública. Una lectura independiente verificó el marcador de la operación original, las filas previstas y la versión avanzada y estable de Drive. El servicio ya había reservado el lote para conciliación y los avisos seguían pendientes. Cerrar y reabrir todos los turnos cambia la época de escritura. El caso, el turno y los avisos dependen de la autorización vigente al aceptar.

## Decisión

Permitir que el operador concilie una aceptación congelada en Develop mientras conserve su autorización original. La operación queda ligada a su recibo, al caso y su revisión, a las asignaciones de los turnos, a la reserva del libro y a los destinatarios originales. El operador solo puede leer Sheets. Con los escritores del libro bajo control, vuelve a verificar el marcador único, las celdas y la versión estable de Drive. La lectura que identificó el incidente sirve para localizar el lote. La ejecución requiere una lectura nueva dentro del intervalo protegido.

Un controlador independiente identifica los escritores del libro, mantiene las restricciones y comprueba las operaciones en curso. El [ADR-0021](0021-usar-mantenimiento-acordado-con-el-propietario-en-hojas-de-turnos.md) define el acuerdo temporal con la persona propietaria. Las automatizaciones que usen esa identidad necesitan controles técnicos propios. El controlador invalida la protección en Firestore antes de devolver el acceso a cualquier escritor. La transacción que libera los avisos lee ese mismo registro y vuelve a verificar la autorización y los datos de negocio. Cualquier incertidumbre mantiene el lote reservado.

Una sola transacción de Firestore registra la comprobación del libro, cierra su reserva y crea las entradas originales en las bandejas privadas. Un reintento de la misma recuperación devuelve su recibo. El servicio de bandejas se encarga de los envíos a dispositivos. El caso y los turnos conservan su autorización para que administración confirme después el servicio en la app.

## Consecuencias

El procedimiento se limita a una aceptación revisada con lote registrado y asignación vigente. Para los demás efectos congelados sigue en vigor el ADR-0019. La ejecución real requiere que un controlador independiente acredite la protección del libro y que el operador reciba una autorización vinculada a la operación exacta. El emulador permite comprobar la transacción. El funcionamiento de los controles externos y los recibos de entrega se verifican en Develop.

El tratamiento de las dos incógnitas históricas del reparto del 25 de noviembre se documenta en [ADR-0032](0032-acotar-la-excepcion-historica-al-reparto-aceptado-en-develop.md).
