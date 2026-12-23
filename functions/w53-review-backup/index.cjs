"use strict";
const {onSchedule}=require("firebase-functions/v2/scheduler");
const logger=require("firebase-functions/logger");
const {GoogleAuth}=require("google-auth-library");
const {project,schedule,check}=require("./backup.cjs");

exports.watchW53ReviewsDevelop=onSchedule({
  schedule,timeZone:"Europe/Madrid",region:"europe-west1",
  retryCount:0,timeoutSeconds:90,maxInstances:1,concurrency:1,
},async event=>{
  if(process.env.GCLOUD_PROJECT!==project) throw Error("Unexpected project");
  const auth=new GoogleAuth({scopes:["https://www.googleapis.com/auth/logging.read"]});
  const result=await check(async data=>(await auth.request({
    url:"https://logging.googleapis.com/v2/entries:list",method:"POST",
    data,timeout:12000,retry:false,
  })).data,Date.now(),event.scheduleTime);
  if(!result) return;
  if(["MISSING","UNKNOWN"].includes(result.reviewBackup)) {
    logger.error("Develop review reminder unconfirmed",result);
  } else {
    logger.info("Develop review reminder backup",result);
  }
});
