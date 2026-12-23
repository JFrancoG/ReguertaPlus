"use strict";
const services = {ESCALATED:"notifyw53escalationdevelop",UNRESOLVED:"remindw53reviewsdevelop"};
function policy(kind,channels,test=false) {
  if (!Object.hasOwn(services,kind) || !channels.length ||
      channels.some(c=>!/^projects\/reguerta-9f27f\/notificationChannels\/\d+$/.test(c))) throw Error("Scope");
  const title = (test ? "PRUEBA · ":"")+"Regüerta · Develop · "+
    (kind==="ESCALATED" ? "Incidencia escalada" : "Revisión pendiente antes del reparto");
  const message = kind==="ESCALATED" ?
    "Se ha escalado una incidencia. Consulta el filtro Escalada y comprueba el historial y el responsable." :
    "Quedan fichas sin aclarar. Consulta el filtro Sin aclarar de la semana del reparto y revisa Existencias con todas las semanas.";
  const link = "https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/?mode="+(test?"demo":"live")+"&view=review";
  const filter = [
    'resource.type="cloud_run_revision"',
    'resource.labels.project_id="reguerta-9f27f"',
    'resource.labels.location="europe-west1"',
    'resource.labels.service_name="'+services[kind]+'"',
    'jsonPayload.reviewNotice="'+(test?"TEST_":"")+kind+'"',
  ].join(" AND ");
  return {displayName:title,enabled:true,combiner:"OR",severity:"WARNING",
    notificationChannels:channels,documentation:{subject:title,mimeType:"text/markdown",
      content:(test?"Ensayo ficticio. No requiere intervención.\n\n":"")+message+
        "\n\n[Abrir revisión de Develop]("+link+")"},
    conditions:[{displayName:title,conditionMatchedLog:{filter}}],
    alertStrategy:{notificationRateLimit:{period:"300s"},autoClose:"1800s"}};
}
module.exports={policy,services};
