"use strict";
// Only for the existing localhost Debug binaries with synthetic sessions. Never publish.
const {beforeClose} = require("./freeze.cjs");
console.log(`rules_version = '2';
service cloud.firestore {
 match /databases/{database}/documents {
  function open() { return ${beforeClose(true)}; }
  match /develop/collections/{col}/{id} {
    allow read: if col in ['users','orders','orderLines','products','measures','containers','config'];
    allow create: if open() && col in ['orders','orderLines'] && request.resource.data.userId in ['buyerios','buyerandroid'];
    allow update: if (open() && col=='products' && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['stock'])) || (col=='config' && id=='global' && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['lastTimestamps']));
  }
 }
}`);
