"use strict";

const LEGACY_CANDIDATES = new Map([
  ["3LdNWBheI22Zqzv7wumo", "WbxQuHm6JBqrHrqptVvm"],
  ["o5P60R7CosF0AeVHT7qN", "p3MPemhBg7RFw4agiVSJ"],
  ["EKQjFK85fdOO6DiTi3Q6", "ubUXadoEObgIISb5gjhn"],
  ["HuvESiXUi3aNPSSsoi8k", "RHmXwL0MJSK8nRybcHvu"],
  ["QFGYnmnG47sNzMdTT1N6", "yUK7Y4fGGFW5XNZwZ1xu"],
  ["kvVu8sphw0HkaScmlTce", "PPkQR8HFmP3wzNdDbsKr"],
  ["CxcFaM8uZCEryFzq9by8", "yFU0gueyKoIUTTTEwin7"],
  ["ufww1khWd5MTALUR8kTZ", "ZdiNtdOJ1IA2y1df2YqC"],
  ["N8Ae91tGEVWMOOeaf60g", "iy298eZ7KMDJwffxeFnH"],
  ["KpgexzH9Svt1MdFWChZE", "aQZfIffCKdtyCnNLB65a"],
]);

// Reviewed exceptions take precedence over legacy IDs. A former half-kilo
// reference now denotes whole figs and its old target denotes persimmon.
const reviewed = new Map([
  ["patata peq. guarnición", {half: 0.5, kilo: 1, unit: "kg"}],
]);
const text = value => typeof value === "string" ?
  value.normalize("NFC").trim().toLowerCase().replace(/\s+/gu, " ") : "";
const name = p => text(p?.name);
const yemaya = p => text(p?.companyName) === "yemaya";
const bulk = p => p.pricingMode === "weight" && text(p.packContainerName) === "a granel";
const unit = (p, qty, abbreviation) =>
  p.unitQty === qty && text(p.unitAbbreviation) === abbreviation;

// Boxes are sold by count. Approximate kilograms are sold by weight.
// Neither presentation is a conversion source, even if an old ID says so.
function figFormat(p) {
  if (!yemaya(p) || name(p) !== "higos") return null;
  if (p.vendorId && p.pricingMode === "fixed" && text(p.packContainerName) === "caja" &&
      unit(p, 500, "g") && p.price === 2) return "box";
  if (p.vendorId && bulk(p) && unit(p, 1, "kg aprox.") && p.price === 4) return "bulk";
  throw Error("invalid-weight-pair");
}

// A resolver belongs to one catalog snapshot. Never infer identity by price
// alone or chain a converted target through the old aliases.
function weightResolver(products) {
  return id => {
    const source = products.get(id);
    if (figFormat(source)) return undefined;
    const rule = reviewed.get(name(source));
    if (yemaya(source) && rule) {
      if (unit(source, 1, rule.unit)) return undefined;
      if (!source.vendorId || !bulk(source) || !unit(source, 500, "g") ||
          source.price !== rule.half) throw Error("invalid-weight-pair");
      const targets = [...products].filter(([, p]) => p.vendorId === source.vendorId &&
        yemaya(p) && name(p) === name(source) && bulk(p) && unit(p, 1, rule.unit));
      if (targets.length !== 1 || targets[0][1].price !== rule.kilo) {
        throw Error("invalid-weight-pair");
      }
      return targets[0][0];
    }
    const candidate = LEGACY_CANDIDATES.get(id);
    if (!candidate) return undefined;
    const target = products.get(candidate);
    if (name(target) === "kaki persimon" || name(source) === "higos" ||
        (source && (!unit(source, 500, "g") || source.vendorId !== target?.vendorId)) ||
        (target && !unit(target, 1, "kg"))) {
      throw Error("invalid-weight-pair");
    }
    return candidate;
  };
}

module.exports = {figFormat, weightResolver};
