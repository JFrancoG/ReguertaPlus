"use strict";

// Called only from the trusted transaction that adjudicates the whole cart.
// No client-supplied outcome or stock projection can issue a receipt.
function recordShortage(tx,ref,header,buyer) {
  if (!header.exists || !buyer || header.get("userId") !== buyer ||
      header.get("week") !== 1 || (header.get("weekKey") ?? "2027-W01") !== "2027-W01" ||
      ![header.get("year"),header.get("isoYear")].every(y=>y==null || y===2027 || y==="2027") ||
      ref.id !== header.id || !header.updateTime) throw Error("Invalid W01 rejection");
  tx.create(ref,{schema:1,cycle:"2027-W01",scope:"whole-order",orderId:header.id,
    buyer,headerVersion:header.updateTime,outcome:"sold-out",line:null});
}
module.exports={recordShortage};
