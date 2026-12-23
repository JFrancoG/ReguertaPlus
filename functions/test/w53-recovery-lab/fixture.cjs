"use strict";
const {buildMemberDirectoryDocument: member} = require("../../lib/member-directory.js");
const {fingerprint} = require("../../w53-develop/audit.cjs");

function fixture() {
  const maps = [new Map(), new Map(), new Map()];
  for (let i = 0; i < 43; i++) {
    const id = "u" + i;
    const manager = [6, 7].includes(i), producer = [8, 9].includes(i);
    const parity = i < 3 || i === 8 ? "par" : "impar";
    const a = {typeConsumer: i < 8 ? parity : producer ? "sin" : "normal",
      typeProducer: producer ? parity : manager ? "compras" : "", isProducer: manager || producer};
    const b = {isActive: true, roles: a.isProducer ? ["member", "producer"] : ["member"],
      displayName: "Member " + i, isCommonPurchaseManager: manager,
      producerParity: producer ? i === 8 ? "even" : "odd" : null,
      ecoCommitment: {mode: i < 8 ? "biweekly" : "weekly", parity: i < 8 ? parity : "", other: 3}};
    maps[0].set(id, a);
    maps[1].set(id, b);
    maps[2].set(id, member(id, b));
  }
  maps[1].set("inactive", {isActive: false, ecoCommitment: {mode: "biweekly", parity: "impar"}});
  const data = {users: maps[0], orders: new Map(), lines: new Map(), products: new Map([["p", {stock: 20}]])};
  return {maps, data, expected: fingerprint(maps[0])};
}

module.exports = {fixture};
