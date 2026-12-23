"use strict";
const {onDocumentCreated} = require("firebase-functions/v2/firestore");
const {Firestore} = require("@google-cloud/firestore");
const {fulfill} = require("./last-unit.cjs");
let db;
module.exports = {...require("./ledger.cjs"),
  atomicCheckout:onDocumentCreated("w01Requests/{id}",event=>{
    db ??= new Firestore({projectId:"demo-w53-lab"});
    return fulfill(db,event.params.id);
  }),
};
