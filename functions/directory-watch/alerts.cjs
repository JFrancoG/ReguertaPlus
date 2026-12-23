"use strict";
function policy(channel, ok) {
  const title = "Regüerta · Producción · " + (ok ? "Directorio sincronizado" : "Revisar sincronización del directorio");
  const content = ok ?
    "Tras un cambio real de socio, la ficha de memberDirectory coincide con el perfil esperado en producción. Si era una baja, se verificó la ausencia de la ficha." :
    "No se pudo confirmar la sincronización de memberDirectory en producción. Revisa la función de sincronización y compara la ficha con su origen en solo lectura. El socio pudo cambiar de nuevo durante la comprobación.";
  const filter = [
    'resource.type="cloud_run_revision"',
    'resource.labels.location="europe-west1"',
    'resource.labels.service_name="verifynextmemberdirectoryproduction"',
    'jsonPayload.directoryResult="' + (ok ? "OK" : "REVIEW") + '"',
  ].join(" AND ");
  return {displayName:title, enabled:true, combiner:"OR", ...(ok?{}:{severity:"WARNING"}),
    documentation:{mimeType:"text/markdown",content,subject:title},
    conditions:[{displayName:title,conditionMatchedLog:{filter}}],
    alertStrategy:{notificationRateLimit:{period:"3600s"},autoClose:"1800s"},
    notificationChannels:[channel]};
}
module.exports = {policy};
