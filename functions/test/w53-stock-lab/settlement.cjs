"use strict";

// Only bridge the gap from the last settled balance to the line-derived target.
// A write outside that interval may be a separate inventory adjustment.
exports.settlement = function settlement(state, available, units, status) {
  const {opening, replenished, settled, corrections} = state;
  const expected = opening + replenished - units;
  if (![opening, replenished, settled, available, units, expected, corrections].every(Number.isSafeInteger)) {
    status = "invalid";
  } else if (status === "ok") {
    if (expected < 0) status = "shortage";
    else if (available < Math.min(settled, expected) || available > Math.max(settled, expected)) {
      status = "unexplained";
    }
  }
  const fix = status === "ok" && available !== expected;
  return {fix, result: {status, units, settled: status === "ok" ? expected : settled,
    corrections: corrections + Number(fix)}};
};
