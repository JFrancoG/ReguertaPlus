import {DocumentSnapshot, FieldPath, Firestore, Timestamp} from
  "firebase-admin/firestore";
import {
  AppEnvironment,
  HttpRequestError,
  isAdminMember,
  resolveLinkedMember,
} from "./backend-security.js";
import {isoWeekStartUtc, startOfMadridDay} from
  "./delivery-calendar-command.js";
import {shiftSheetsISOWeekKey} from "./shift-sheets-human-layout.js";

type PriceSchedule = {
  schemaVersion: 1;
  baselinePriceCents?: number;
  changes: Record<string, number>;
};

type PriceScheduleCommand = {environment: AppEnvironment} & (
  {action: "context"} |
  {action: "schedule"; weekKey: string; priceCents: number}
);

const millisecondsPerDay = 86_400_000;
const weeksToDisplay = 52;
const deliveryWeekdays = ["MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"];
const madridDate = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Europe/Madrid",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
});

const readRecord = (value: unknown): Record<string, unknown> | null =>
  value !== null && typeof value === "object" && !Array.isArray(value) ?
    value as Record<string, unknown> : null;

const isPriceCents = (value: unknown): value is number =>
  typeof value === "number" && Number.isSafeInteger(value) &&
  value >= 1 && value <= 99_999_999;

export const parseEcocestaPriceScheduleCommand = (
  body: unknown,
): PriceScheduleCommand => {
  const command = readRecord(body);
  if (command) {
    const {environment, action, weekKey, priceCents} = command;
    if (environment === "develop" || environment === "production") {
      if (action === "context" && Object.keys(command).length === 2) {
        return {environment, action};
      }
      if (action === "schedule" && Object.keys(command).length === 4 &&
        typeof weekKey === "string" && isoWeekStartUtc(weekKey) &&
        isPriceCents(priceCents)) {
        return {environment, action, weekKey, priceCents};
      }
    }
  }
  throw new HttpRequestError(400, "invalid_ecocesta_price_schedule",
    "A valid environment, ISO week and price in cents are required");
};

const invalidSchedule = (): never => {
  throw new HttpRequestError(409, "invalid_ecocesta_price_schedule",
    "The stored Ecocesta price schedule or order calendar is invalid");
};

const decodeSchedule = (value: unknown): PriceSchedule => {
  const schedule = readRecord(value);
  const changes = readRecord(schedule?.changes);
  const baseline = schedule?.baselinePriceCents;
  if (schedule?.schemaVersion !== 1 || !changes ||
    (baseline !== undefined && !isPriceCents(baseline))) {
    return invalidSchedule();
  }
  const entries = Object.entries(changes);
  if (entries.some(([weekKey, cents]) =>
    !isoWeekStartUtc(weekKey) || !isPriceCents(cents))) {
    return invalidSchedule();
  }
  return {
    schemaVersion: 1,
    ...(baseline === undefined ? {} : {baselinePriceCents: baseline}),
    changes: Object.fromEntries(entries) as Record<string, number>,
  };
};

export const effectiveEcocestaPrice = (
  schedule: PriceSchedule,
  weekKey: string,
): number | null => {
  const effectiveWeek = Object.keys(schedule.changes)
    .filter((key) => key <= weekKey).sort().at(-1);
  return effectiveWeek === undefined ? schedule.baselinePriceCents ?? null :
    schedule.changes[effectiveWeek];
};

export const ecocestaLegacyBaseline = (
  products: readonly Record<string, unknown>[],
): number | undefined => {
  let baseline: number | undefined;
  for (const product of products) {
    if (product.archived === true) continue;
    const cents = typeof product.price === "number" ? product.price * 100 : NaN;
    const rounded = Math.round(cents);
    if (!isPriceCents(rounded) || Math.abs(cents - rounded) > 0.000001 ||
      (baseline !== undefined && baseline !== rounded)) {
      throw new HttpRequestError(409, "ecocesta_legacy_price_conflict",
        "Active Ecocesta prices must agree before the first change");
    }
    baseline = rounded;
  }
  return baseline;
};

const isoWeekKeyForDay = (day: Date): string =>
  shiftSheetsISOWeekKey(day.toISOString().slice(0, 10));

const currentMadridWeek = (now: Timestamp): string => {
  const parts = madridDate.formatToParts(now.toDate());
  const part = (type: string) =>
    parts.find((value) => value.type === type)?.value;
  const date = `${part("year")}-${part("month")}-${part("day")}`;
  return shiftSheetsISOWeekKey(date);
};

const weekDaysAfter = (start: Date, days: number): Date =>
  new Date(start.getTime() + days * millisecondsPerDay);

export const ecocestaOrdersOpenAt = (
  weekKey: string,
  defaultDeliveryDay: string,
  override?: DocumentSnapshot,
): number => {
  const weekStart = isoWeekStartUtc(weekKey);
  if (!weekStart) return invalidSchedule();
  if (override?.exists) {
    const openAt = override.get("ordersOpenAt");
    if (override.get("weekKey") !== weekKey || !(openAt instanceof Timestamp)) {
      return invalidSchedule();
    }
    return openAt.toMillis();
  }
  const deliveryOffset = deliveryWeekdays.indexOf(defaultDeliveryDay);
  if (deliveryOffset < 0) return invalidSchedule();
  return startOfMadridDay(weekDaysAfter(weekStart, deliveryOffset + 2));
};

export const createEcocestaPriceScheduleRepository = (
  firestore: Firestore,
  resolveDefaultDeliveryDay: (config: unknown) => string,
  now: () => Timestamp = Timestamp.now,
) => async (
  command: PriceScheduleCommand,
  actor: {uid: string; memberId: string},
) => {
  const root = `${command.environment}/plus-collections`;
  const scheduleRef = firestore.doc(`${root}/ecocestaPricing/schedule`);
  const calendar = firestore.collection(`${root}/deliveryCalendar`);
  const orders = firestore.collection(`${root}/orders`);
  return firestore.runTransaction(async (transaction) => {
    const [link, member, config, storedSchedule] = await transaction.getAll(
      firestore.doc(`${root}/authLinks/${actor.uid}`),
      firestore.doc(`${root}/users/${actor.memberId}`),
      firestore.doc(`${root}/config/global`),
      scheduleRef,
    );
    const linked = resolveLinkedMember(actor.uid, link.data(), member.data());
    if (linked.memberId !== actor.memberId || !isAdminMember(linked)) {
      throw new HttpRequestError(403, "admin_required",
        "An active admin is required");
    }

    const initialWeek = currentMadridWeek(now());
    const weekStart = isoWeekStartUtc(initialWeek);
    if (!weekStart) return invalidSchedule();
    const weekKeys = Array.from({length: weeksToDisplay + 1}, (_, offset) =>
      isoWeekKeyForDay(weekDaysAfter(weekStart, offset * 7)));
    const [calendarRange, futureOrders] = await Promise.all([
      transaction.get(calendar.orderBy(FieldPath.documentId())
        .startAt(initialWeek)),
      transaction.get(orders.where("weekKey", ">=", initialWeek)
        .select("weekKey")),
    ]);
    const overrides = new Map(calendarRange.docs.flatMap((doc) =>
      isoWeekStartUtc(doc.id) ? [[doc.id, doc] as const] : []));
    const weeksWithOrders = new Set(futureOrders.docs.flatMap((doc) => {
      const weekKey: unknown = doc.get("weekKey");
      return typeof weekKey === "string" && isoWeekStartUtc(weekKey) ?
        [weekKey] : [];
    }));
    const defaultDay = resolveDefaultDeliveryDay(config.data());
    const opensAt = (weekKey: string) =>
      ecocestaOrdersOpenAt(weekKey, defaultDay, overrides.get(weekKey));
    const products = firestore.collection(`${root}/products`);
    const baseline = storedSchedule.exists ? undefined : ecocestaLegacyBaseline(
      (await transaction.get(products.where("isEcoBasket", "==", true)))
        .docs.map((doc) => doc.data()),
    );
    const schedule: PriceSchedule = storedSchedule.exists ?
      decodeSchedule(storedSchedule.data()) :
      {schemaVersion: 1, baselinePriceCents: baseline, changes: {}};

    const hasAffectedOpenedWeek = (weekKey: string, checkedAt: number) => {
      const nextChange = Object.keys(schedule.changes)
        .filter((key) => key > weekKey).sort()[0];
      const isAffected = (key: string) =>
        key >= weekKey && (nextChange === undefined || key < nextChange);
      return Array.from(weeksWithOrders).some(isAffected) ||
        Array.from(overrides.keys()).some((key) =>
          isAffected(key) && opensAt(key) <= checkedAt);
    };

    if (command.action === "schedule" &&
      schedule.changes[command.weekKey] !== command.priceCents) {
      const {weekKey} = command;
      const checkedAt = now();
      if (weekKey < currentMadridWeek(checkedAt) ||
        checkedAt.toMillis() >= opensAt(weekKey) ||
        hasAffectedOpenedWeek(weekKey, checkedAt.toMillis())) {
        throw new HttpRequestError(409, "ecocesta_week_open",
          "Orders have already opened for an affected week");
      }
      schedule.changes[weekKey] = command.priceCents;
      transaction.set(scheduleRef, {
        schemaVersion: schedule.schemaVersion,
        changes: schedule.changes,
        ...(schedule.baselinePriceCents === undefined ? {} :
          {baselinePriceCents: schedule.baselinePriceCents}),
      });
    }

    const responseTime = now();
    const responseWeek = currentMadridWeek(responseTime);
    return {weeks: weekKeys.flatMap((weekKey) => {
      const ordersOpenAtMillis = opensAt(weekKey);
      if (weekKey < responseWeek ||
        ordersOpenAtMillis <= responseTime.toMillis() ||
        hasAffectedOpenedWeek(weekKey, responseTime.toMillis())) return [];
      return [{
        weekKey,
        ordersOpenAtMillis,
        priceCents: effectiveEcocestaPrice(schedule, weekKey),
        scheduledPriceCents: schedule.changes[weekKey] ?? null,
      }];
    })};
  }, command.action === "context" ? {readOnly: true} : undefined);
};
