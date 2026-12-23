"use strict";
// Lab only. Read short-lived proofs from private USB transfers outside the repo.
// No mobile session, password, token or personal data is logged or sent to Firestore.
const {createRequire}=require("node:module");
const {readFileSync,writeFileSync,unlinkSync,statSync}=require("node:fs");
const {join,isAbsolute}=require("node:path");
const assert=require("node:assert/strict");
const {authenticate,fixture,newTrial}=require("./mobile-admission.cjs");
const sdk=createRequire(require.resolve("../../w53-develop/reserve.cjs"));
const {Firestore}=sdk("@google-cloud/firestore");
const {initializeApp,deleteApp}=sdk("firebase-admin/app");
const {getAuth}=sdk("firebase-admin/auth");
const projectId="reguerta-9f27f";
const wait=ms=>new Promise(r=>setTimeout(r,ms));

async function relay(mode,dir){
  assert(["submit","clean"].includes(mode) && isAbsolute(dir) && !(statSync(dir).mode&0o077));
  assert(process.env.W01_PRIVATE_TRIAL===projectId && !process.env.FIRESTORE_EMULATOR_HOST &&
    !process.env.FIREBASE_AUTH_EMULATOR_HOST);
  const local=new Firestore({projectId:"demo-w53-lab",host:"127.0.0.1:52936",ssl:false});
  const cloud=new Firestore({projectId});
  const app=initializeApp({projectId},"w01-mobile");
  const file=join(dir,"trial.json");
  let run;
  try{
    if(mode==="clean"){
      const {trial,people}=JSON.parse(readFileSync(file));
      run=fixture(cloud,trial,people);
      return;
    }
    const requests=await local.collection("w01Requests").limit(3).get();
    assert.equal(requests.size,2);
    const people=[];
    for(const device of ["ios","android"]){
      const account=JSON.parse(readFileSync(join(dir,device+".json")));
      assert.equal(account.device,device);
      const path=join(dir,device+".proof");
      const proof=JSON.parse(readFileSync(path));
      unlinkSync(path);
      const request=requests.docs.find(d=>d.get("buyer")==="buyer"+device);
      assert(request);
      const header=await local.doc("develop/collections/orders/"+request.id).get();
      people.push(await authenticate(getAuth(app),account,proof,request,header));
      console.log(device,"session and ownership verified");
    }
    const trial=newTrial();
    writeFileSync(file,JSON.stringify({trial,people}),{flag:"wx",mode:0o600});
    run=fixture(cloud,trial,people);
    await run.submit(process.env.W01_FIRST);
    for(let i=0;i<50;i++){
      await wait(500);
      const answers=await run.read();
      if(!answers)continue;
      const batch=local.batch();
      for(const {orderId,device,...answer} of answers){
        batch.create(local.doc("w01Results/"+orderId),{...answer,orderId,cycle:"2027-W01"});
        console.log(device,answer.outcome);
      }
      await batch.commit();
      return;
    }
    throw Error("No verdict");
  }finally{
    try{
      if(run){
        await run.clean();
        unlinkSync(file);
        console.log("Trial cleanup verified");
      }
    }finally{await Promise.all([cloud.terminate(),local.terminate(),deleteApp(app)]);}
  }
}
if(require.main===module)relay(process.argv[2],process.argv[3]).catch(e=>{
  console.error("Admission failed",e.code??e.name,e.stack?.match(/mobile-[\w-]+\.cjs:\d+/g));process.exitCode=1;
});
