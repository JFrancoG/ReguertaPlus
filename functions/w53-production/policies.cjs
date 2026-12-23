"use strict";
const {scope} = require("./notices.cjs");
const notices = {
  CLOSE_OK: [
    "verify",
    20,
    25,
    "Cierre verificado",
    "La referencia de medianoche coincide con los pedidos, las existencias y el archivo histórico. El intercambio se comprobará por separado.",
  ],
  CLOSE_REVIEW: [
    "verify",
    20,
    25,
    "Revisar el cierre",
    "A las 00:20 no se ha podido validar el cierre. Hay comprobaciones de recuperación previstas a las 00:25, 00:35 y 00:45. Mantén W01 cerrada y revisa la referencia.",
    "WARNING",
  ],
  RECOVERED: [
    "recover",
    25,
    50,
    "Referencia recuperada",
    "Se ha recuperado y verificado la referencia del cierre de medianoche. Espera la confirmación del intercambio antes de reabrir W01.",
  ],
  RECOVERY_FAILED: [
    "recover",
    45,
    50,
    "URGENTE · Recuperación sin confirmar",
    "El último intento de recuperación no ha podido confirmar el cierre. Mantén W01 cerrada y revisa la referencia y los registros antes de la 01:00. No repitas el intercambio manualmente.",
    "CRITICAL",
  ],
  ROTATION_OK: [
    "confirm",
    55,
    60,
    "Intercambio verificado",
    "Se han comprobado el cierre, el justificante, los 33 perfiles y el cambio de turno de siete consumidores y dos productores. Revisa las sesiones abiertas antes de reabrir W01.",
  ],
  ROTATION_FAILED: [
    "confirm",
    55,
    60,
    "URGENTE · Intercambio sin confirmar",
    "La verificación de las 00:55 no ha confirmado el cierre y el intercambio. Mantén W01 cerrada. Revisa la referencia, el justificante y las paridades antes de intervenir.",
    "CRITICAL",
  ],
  BACKUP_FAILED: [
    "watch",
    60,
    76,
    "URGENTE · Falta un resultado fiable de las 00:55",
    "El respaldo de la 01:00 no ha podido confirmar un resultado único del verificador. Mantén W01 cerrada y revisa la ejecución, los registros y el justificante. No repitas el intercambio.",
    "CRITICAL",
  ],
};

function policies(channel) {
  if (!channel) throw Error("CHANNEL");
  return Object.entries(notices).map(([code, [kind, from, until, label, text, severity]]) => {
    const title = "Regüerta · Producción · W53 · " + label;
    const filter = [...scope(kind, from, until), 'jsonPayload.w53Notice="' + code + '"'].join(" AND ");
    return {
      displayName: title,
      enabled: true,
      combiner: "OR",
      ...(severity ? {severity} : {}),
      documentation: {
        subject: title,
        content: "4 de enero de 2027 · Hora de Madrid\n\n" + text,
        mimeType: "text/markdown",
      },
      conditions: [{displayName: title, conditionMatchedLog: {filter}}],
      notificationChannels: [channel],
      alertStrategy: {notificationRateLimit: {period: "3600s"}, autoClose: "1800s"},
    };
  });
}
module.exports = {policies};
