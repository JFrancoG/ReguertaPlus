"use strict";
const project = "reguerta-9f27f";
const service = "remindw53reviewsdevelop";
const schedule = "5 10 4,11,18 1 *";
const minute = 60000;
const slots = [4,11,18].map((day,i)=>({
  from:Date.UTC(2027,0,day,9), week:[53,1,2][i],
}));
const iso = ms=>new Date(ms).toISOString();
function terminal(entry,slot,label) {
  const t = Date.parse(entry.timestamp);
  const payload = entry.jsonPayload;
  if (!(t>=slot.from && t<slot.from+5*minute) || payload?.week!==slot.week) return false;
  if (payload.message===label+" review clear") return payload.reviewNotice===undefined;
  return payload.message===label+" review reminder" && payload.reviewNotice==="UNRESOLVED" &&
    [payload.pending,payload.escalated].every(n=>Number.isSafeInteger(n) && n>=0) &&
    payload.pending+payload.escalated>0;
}
async function lookup(request,slot,source=service,label="Develop") {
  const filter = [
    'resource.type="cloud_run_revision"',
    'resource.labels.location="europe-west1"',
    'resource.labels.service_name="'+source+'"',
    'timestamp>="'+iso(slot.from)+'"',
    'timestamp<"'+iso(slot.from+5*minute)+'"',
    'jsonPayload.week='+slot.week,
    '(jsonPayload.message="'+label+' review clear" OR jsonPayload.message="'+label+' review reminder")',
  ].join(" AND ");
  let pageToken;
  for(let page=0;page<5;page++) {
    const data = await request({resourceNames:["projects/"+project], filter,
      pageSize:20,orderBy:"timestamp desc",pageToken});
    if ((data.entries||[]).some(row=>terminal(row,slot,label))) return "SEEN";
    if (!data.nextPageToken) return "MISSING";
    pageToken=data.nextPageToken;
  }
  return "UNKNOWN";
}
async function check(request,now,scheduled,production=false) {
  const time=Math.floor(Date.parse(scheduled)/minute)*minute;
  const slot=slots.find(s=>time===s.from+5*minute);
  if(slot && now>=time && now<time+12*3600000) {
    try {return {week:slot.week,reviewBackup:await lookup(request,slot,...(production ? ["remindw53reviewsproduction","Production"] : []))};}
    catch {return {week:slot.week,reviewBackup:"UNKNOWN"};}
  }
  // Manual Scheduler rehearsal before the first close. Never emit a live signal.
  if(!production && now<slots[0].from-24*3600000) {
    const test={week:53,from:now-5*minute};
    const result=await lookup(request,test);
    if(result!=="MISSING") throw Error("Unexpected rehearsal result");
    return {week:53,reviewBackup:"TEST_MISSING"};
  }
}
module.exports={project,service,schedule,slots,check};
