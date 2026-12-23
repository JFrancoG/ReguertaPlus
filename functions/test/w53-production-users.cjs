"use strict";
function fixture() {
  const a = new Map(), b = new Map();
  function add(n, typeConsumer, typeProducer = "") {
    for (let i = 0; i < n; i++) {
      const id = "u" + a.size;
      const isProducer = !!typeProducer;
      a.set(id, {typeConsumer, typeProducer, isProducer});
      b.set(id, {roles: isProducer ? ["producer"] : ["member"], isActive: true,
        isCommonPurchaseManager: typeProducer === "compras",
        producerParity: ({par: "even", impar: "odd"})[typeProducer] ?? null,
        ecoCommitment: ["par", "impar"].includes(typeConsumer) ?
          {mode: "biweekly", parity: typeConsumer} : {mode: "weekly", parity: ""}});
    }
  }
  add(3, "par");
  add(2, "impar");
  add(2, "impar", "compras");
  add(1, "sin", "par");
  add(1, "sin", "impar");
  add(17, "normal");
  add(3, "normal", "compras");
  add(4, "sin", "normal");
  for (let i = 0; i < 4; i++) a.set("extra" + i, {});
  b.set("inactive", {isActive: false, producerParity: null,
    ecoCommitment: {mode: "biweekly", parity: "impar"}});
  return [a, b];
}
module.exports = {fixture};
