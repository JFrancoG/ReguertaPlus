import type {Firestore, Transaction} from "@google-cloud/firestore";
import type {Auth} from "firebase-admin/auth";
import type {drive_v3 as DriveV3, sheets_v4 as SheetsV4} from "googleapis";
import {HttpRequestError, verifyBearerIdentity} from "./backend-security.js";
import {readShiftCoverageActor} from "./shift-coverage-access.js";
import {createDevelopCoverageAdmission, readShiftCoverageActivation} from
  "./shift-coverage-activation.js";
import {createDevelopCoverageAcceptanceReconciliation} from
  "./shift-coverage-acceptance-reconciliation.js";
import {requireCoverageParticipants} from "./shift-coverage-store-context.js";
import {createCoverageWorkbookFence} from "./shift-coverage-workbook-fence.js";
import {createShiftSheetsWorkbookVersionReader} from
  "./shift-planning-sheets-consumer.js";
import {readShiftSheetsWorkerConfig} from "./shift-sheets-config.js";

import {assertPacket, createDevelopDeliveryExceptionFence} from
  "./shift-coverage-delivery-historical-exception.js";
import type {DeliveryHistoricalException} from
  "./shift-coverage-delivery-historical-exception.js";

type Controller = Pick<Parameters<typeof createCoverageWorkbookFence>[0],
  "controllerPublicKey" | "observe">;
type OperatorDependencies = {
  firestore: Firestore;
  auth: Pick<Auth, "verifyIdToken">;
  sheets: Pick<SheetsV4.Resource$Spreadsheets, "get">;
  files: Pick<DriveV3.Resource$Files, "get">;
  settings: NodeJS.ProcessEnv;
  controller?: Controller;
  historicalException?: DeliveryHistoricalException;
};
type Command = {
  mode: "prepare" | "reconcile";
  operationId: string;
  recoveryId: string;
};
const forbidden = (code: string): never => {
  throw new HttpRequestError(403, code, "Develop recovery is unavailable.");
};

/**
 * Private operator entry point. Deployment settings and the pinned controller
 * come from the installation. The authenticated admin and their live role are
 * resolved independently of the command. Preparation only reads Firestore.
 * @param {object} input Server-owned clients, configuration and controller.
 * @param {string} authorization Current Firebase bearer authorization.
 * @param {object} command Original acceptance and audited recovery IDs.
 * @return {Promise<object>} Exact plan or the idempotent recovery result.
 */
export const runDevelopCoverageAcceptanceOperator = async (
  input: OperatorDependencies, authorization: string, command: Command,
) => {
  if (!["prepare", "reconcile"].includes(command.mode)) {
    return forbidden("coverage_reconciliation_invalid_command");
  }
  const exception = input.historicalException;
  if (exception) {
    if (input.controller) {
      return forbidden("coverage_reconciliation_installation_conflict");
    }
    const pin = assertPacket(exception.packet);
    if (command.operationId !== pin.operationId ||
        command.recoveryId !== pin.recoveryId) {
      return forbidden("coverage_reconciliation_exception_scope_changed");
    }
  }
  const {firestore: db} = input;
  const project: unknown = Reflect.get(db, "projectId");
  const local = project === "demo-reguerta-hu084-coverage" &&
    process.env.GCLOUD_PROJECT === project &&
    process.env.FIRESTORE_EMULATOR_HOST === "127.0.0.1:8798";
  if (db.databaseId !== "(default)" || !(local || (project ===
    "reguerta-9f27f" && !process.env.FIREBASE_AUTH_EMULATOR_HOST &&
    !process.env.FIRESTORE_EMULATOR_HOST))) {
    return forbidden("coverage_reconciliation_develop_required");
  }
  const admission = createDevelopCoverageAdmission(input.settings);
  if (!admission.allows("develop")) return forbidden("coverage_unavailable");
  const config = readShiftSheetsWorkerConfig("develop", input.settings);
  const identity = await verifyBearerIdentity(authorization,
    async (token, checkRevoked) => {
      const decoded = await input.auth.verifyIdToken(token, checkRevoked);
      if (decoded.aud !== project) return forbidden("invalid_token_audience");
      return decoded;
    });
  if (!identity.emailVerified) return forbidden("coverage_admin_required");

  const readAccess = async (tx: Transaction) => {
    const admin = await readShiftCoverageActor(db, tx, identity, "develop");
    if (!admin.active || !admin.admin) {
      return forbidden("coverage_admin_required");
    }
    requireCoverageParticipants(admission.participants, [admin.memberId]);
    const activation = await readShiftCoverageActivation(db, tx, "develop");
    if (!activation) return forbidden("coverage_unavailable");
    return {memberId: admin.memberId, activation: activation.digest};
  };
  const captured = await db.runTransaction(readAccess, {readOnly: true});
  if (exception && exception.packet.actorId !== captured.memberId) {
    return forbidden("coverage_reconciliation_exception_scope_changed");
  }
  const operator = createDevelopCoverageAcceptanceReconciliation({
    firestore: db, config, participants: admission.participants,
    nowMillis: Date.now, sheets: input.sheets,
    readWorkbookVersion: createShiftSheetsWorkbookVersionReader({
      workbookId: config.workbookId, files: input.files,
    }),
    async requireReady(tx) {
      const fresh = await readAccess(tx);
      if (fresh.memberId !== captured.memberId ||
          fresh.activation !== captured.activation) {
        return forbidden("coverage_session_changed");
      }
    },
    workbookFence: {withFence(scope, action) {
      if (exception) {
        return createDevelopDeliveryExceptionFence({
          ...exception,
          firestore: db, nowMillis: Date.now}).withFence(scope, action);
      }
      if (!input.controller) {
        return forbidden("coverage_workbook_fence_unavailable");
      }
      return createCoverageWorkbookFence({
        firestore: db, ...input.controller, nowMillis: Date.now,
      }).withFence(scope, action);
    }},
  });
  const execute = command.mode === "prepare" ?
    operator.prepare : operator.reconcile;
  return execute(command.operationId, captured.memberId, command.recoveryId);
};
