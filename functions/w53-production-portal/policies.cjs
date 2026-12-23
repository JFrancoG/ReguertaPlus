"use strict";
const {project, slots} = require("../w53-review-backup/backup.cjs");

function policies(channels, url) {
  if (
    !Array.isArray(channels) ||
    !channels.length ||
    !channels.every((c) => /^projects\/reguerta-9f27f\/notificationChannels\/\d+$/.test(c)) ||
    !/^https:\/\/w53reportproduction-[a-z0-9-]+\.a\.run\.app\/$/.test(url)
  )
    throw Error("CONFIG");
  const scope = 'resource.labels.project_id="' + project + '" AND resource.labels.location="europe-west1"';
  const run = (name) => 'resource.type="cloud_run_revision" AND resource.labels.service_name="' + name + '"';
  const during = (delay, duration) =>
    "(" +
    slots
      .map(({from}) => {
        const iso = (m) => new Date(from + m * 60000).toISOString();
        return '(timestamp>="' + iso(delay) + '" AND timestamp<"' + iso(delay + duration) + '")';
      })
      .join(" OR ") +
    ")";
  const backup = run("watchw53reviewsproduction");
  const scheduler =
    'resource.type="cloud_scheduler_job" AND resource.labels.job_id="firebase-schedule-watchW53ReviewsProduction-europe-west1"';
  function rule(title, body, filter, critical = false) {
    const subject = "Regüerta · Producción · " + title;
    return {
      displayName: subject,
      enabled: true,
      severity: critical ? "CRITICAL" : "WARNING",
      combiner: "OR",
      notificationChannels: channels,
      documentation: {
        subject,
        mimeType: "text/markdown",
        content: body + "\n\n[Abrir el informe privado](" + url + "?mode=live&view=review)",
      },
      conditions: [{displayName: subject, conditionMatchedLog: {filter: scope + " AND (" + filter + ")"}}],
      alertStrategy: {notificationRateLimit: {period: "300s"}, autoClose: "1800s"},
    };
  }
  return [
    rule(
      "Incidencia escalada",
      "Revisa todas las fichas escaladas y asigna responsable antes del reparto.",
      run("notifyw53escalationproduction") + ' AND jsonPayload.reviewNotice="ESCALATED"',
    ),
    rule(
      "Incidencias sin aclarar",
      "Revisa las fichas de la semana cerrada y las existencias de las tres semanas.",
      during(0, 5) +
        " AND " +
        run("remindw53reviewsproduction") +
        ' AND jsonPayload.reviewNotice="UNRESOLVED"',
    ),
    rule(
      "URGENTE · Recordatorio sin confirmar",
      "Comprueba los registros de las 10:00 y revisa manualmente las fichas sin aclarar antes del reparto.",
      during(5, 720) +
        " AND ((" +
        backup +
        ' AND (jsonPayload.reviewBackup="MISSING" OR jsonPayload.reviewBackup="UNKNOWN")) OR (severity>=ERROR AND ((' +
        backup +
        ") OR (" +
        scheduler +
        "))))",
      true,
    ),
  ];
}
module.exports = {policies};
