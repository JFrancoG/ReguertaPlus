"use strict";
const {project,slots}=require("./backup.cjs");
function policy(channel,test=false) {
  if(!/^projects\/reguerta-9f27f\/notificationChannels\/\d+$/.test(channel)) throw Error("Unexpected channel");
  const title=(test?"PRUEBA":"URGENTE")+" · Develop · Recordatorio de las 10:00 sin confirmar";
  const service='resource.type="cloud_run_revision" AND resource.labels.service_name="watchw53reviewsdevelop"';
  const scheduler='resource.type="cloud_scheduler_job" AND resource.labels.job_id="firebase-schedule-watchW53ReviewsDevelop-europe-west1"';
  const dates=slots.map(({from})=>'('+'timestamp>="'+new Date(from+300000).toISOString()+
    '" AND timestamp<"'+new Date(from+300000+43200000).toISOString()+'")').join(" OR ");
  const signal='(jsonPayload.reviewBackup="MISSING" OR jsonPayload.reviewBackup="UNKNOWN")';
  const scope='resource.labels.project_id="'+project+'" AND resource.labels.location="europe-west1"';
  const filter=scope+" AND "+(test?'('+service+' AND jsonPayload.reviewBackup="TEST_MISSING")':
    '('+dates+') AND (('+service+' AND '+signal+') OR (severity>=ERROR AND (('+service+') OR ('+scheduler+'))))');
  const content=test?"Ensayo de respaldo de las 10:05 de Madrid. Ausencia simulada del recordatorio de Develop. No requiere intervención.":
    "No se ha podido confirmar el resultado del recordatorio de las 10:00 de Madrid en Develop. Revisa las ejecuciones y registros de remindW53ReviewsDevelop y watchW53ReviewsDevelop. Comprueba Sin aclarar de la semana y Existencias de todas las semanas antes del reparto.\n\n[Abrir el informe privado](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/?mode=live&view=review)";
  return {displayName:title,enabled:true,combiner:"OR",severity:test?"WARNING":"CRITICAL",
    notificationChannels:[channel],documentation:{subject:title,mimeType:"text/markdown",content},
    conditions:[{displayName:title,conditionMatchedLog:{filter}}],
    alertStrategy:{notificationRateLimit:{period:"3600s"},autoClose:"1800s"}};
}
module.exports={policy};
