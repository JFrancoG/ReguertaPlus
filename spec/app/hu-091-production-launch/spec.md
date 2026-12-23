# HU-091 — Production launch and order handover

- issue_id: [#285](https://github.com/JFrancoG/ReguertaPlus/issues/285)
- priority: P1
- platform: Android, iOS and backend
- status: draft

## User story and scope

As a member or producer I want my commitments, accepted orders and preparation lists to survive the year boundary and the app upgrade, with one authoritative record per order.

The proposed release includes Shifts. The [issue mirror](../../issues/hu-091-production-launch-issue.md) records the release dependencies and deferred work. The [plan](plan.md) owns sequencing and the [checklist](tasks.md) owns evidence. The target window is provisional. No live access, data changes, deployment, store submission or parity change is approved by this story.

## Acceptance criteria

1. **Calendar.** Orders run every week without exception. Verify the purchase windows, delivery dates and uninterrupted fortnightly rotation before the first affected opening. Preserve ISO week-year identifiers and historical orders. A member can tell when to order and which producer applies. Legacy operations, Android, iOS, checkout and scheduled jobs agree through W03 and beyond.
2. **Data.** Every legacy order and line through the final accepted write is accounted for in the intended environment. Compare normalized identities, parent links, statuses, quantities, basket choices, unit prices and totals per week. No unresolved conflicts, orphans, missing or duplicated projections. An independent rerun produces zero pending changes. Preserve unrelated native records and all source data.
3. **Access and ownership.** Demonstrate role-based allow and deny cases, correct environment routing, stale-data handling, compatible versions and server enforcement of one writer per cycle. A delayed or offline client cannot reopen the old path. A member who has already ordered can retrieve that order after upgrading.
4. **Distribution.** Identify the exact builds, backend revision, rules and configuration. Pass the agreed suites and pilot on both platforms. Verify store availability, upgrade, alerts and support coverage before switching. Both base shifts and coverage require their own acceptance.
5. **Recovery and closure.** Rehearse recovery within the available time, prove no loss of acknowledgements and get an explicit release decision. Reconcile the first full live cycle and next cohort change before closure.

## Existing contracts

Use [HU-043](../../orders/hu-043-seasonal-commitments-and-weekly-parity-producer-filter/spec.md), [HU-086](../../orders/hu-086-controlled-weekly-order-migration/plan.md), [ADR-0007](../../../docs/decisions/0007-firebase-role-based-authorization.md) and the [ordering window](../../../docs-es/requirements/requisitos-mvp-reguerta-v1.md). Record any approved contract change in its owning spec and bilingual decision documents where applicable. This draft leaves those decisions open.
