import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { after, before, beforeEach, describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  limit,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  startAfter,
  Timestamp,
  updateDoc,
} from "firebase/firestore";

const PROJECT_ID = "demo-fieldops-lite";
const RULES_PATH = resolve("../../firestore.rules");

let testEnv;

function validTaskPayload(ownerId, taskId, overrides = {}) {
  const now = Timestamp.fromDate(new Date("2026-12-21T10:00:00Z"));
  return {
    id: taskId,
    ownerId,
    title: "Inspect valve",
    description: "Verify pressure gauge",
    priority: "MEDIUM",
    status: "TODO",
    dueDate: "2026-12-30",
    createdAt: now,
    updatedAt: now,
    deletedAt: null,
    revision: 1,
    serverUpdatedAt: serverTimestamp(),
    lastOperationId: "op-1",
    ...overrides,
  };
}

describe("FieldOps Lite Firestore Security Rules (FR-008, FR-010, FR-012, US3)", () => {
  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        rules: readFileSync(RULES_PATH, "utf8"),
      },
    });
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    await testEnv.cleanup();
  });

  it("SC-003 denies unauthenticated reads and writes", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    const ref = doc(anonDb, "users/user-a/tasks/task-1");

    await assertFails(getDoc(ref));
    await assertFails(setDoc(ref, validTaskPayload("user-a", "task-1")));
  });

  it("SC-003 enforces owner-only access and denies cross-user reads and writes", async () => {
    const userADb = testEnv.authenticatedContext("user-a").firestore();
    const userBDb = testEnv.authenticatedContext("user-b").firestore();

    await assertSucceeds(
      setDoc(doc(userADb, "users/user-a/tasks/task-1"), validTaskPayload("user-a", "task-1")),
    );

    await assertFails(getDoc(doc(userBDb, "users/user-a/tasks/task-1")));
    await assertFails(
      updateDoc(doc(userBDb, "users/user-a/tasks/task-1"), {
        title: "Hijacked",
        revision: 2,
        serverUpdatedAt: serverTimestamp(),
        lastOperationId: "op-evil",
      }),
    );
    await assertFails(
      setDoc(doc(userBDb, "users/user-a/tasks/task-2"), validTaskPayload("user-a", "task-2")),
    );
  });

  it("FR-008 prevents ownerId, id, or createdAt mutation and rejects invalid field values", async () => {
    const userADb = testEnv.authenticatedContext("user-a").firestore();
    const ref = doc(userADb, "users/user-a/tasks/task-1");

    await assertSucceeds(setDoc(ref, validTaskPayload("user-a", "task-1")));

    // Mutating ownerId fails
    await assertFails(
      updateDoc(ref, {
        ownerId: "user-b",
        revision: 2,
        serverUpdatedAt: serverTimestamp(),
        lastOperationId: "op-2",
      }),
    );

    // Mutating createdAt fails
    await assertFails(
      updateDoc(ref, {
        createdAt: Timestamp.fromDate(new Date("2026-12-22T00:00:00Z")),
        revision: 2,
        serverUpdatedAt: serverTimestamp(),
        lastOperationId: "op-2",
      }),
    );

    // Invalid enum / blank title fails
    await assertFails(
      setDoc(
        doc(userADb, "users/user-a/tasks/task-bad"),
        validTaskPayload("user-a", "task-bad", { status: "INVALID_STATUS" }),
      ),
    );
    await assertFails(
      setDoc(
        doc(userADb, "users/user-a/tasks/task-blank"),
        validTaskPayload("user-a", "task-blank", { title: "   " }),
      ),
    );
  });

  it("FR-004 FR-006 FR-008 FR-012 enforces monotonic revision increments, tombstone writes, and denies hard deletes", async () => {
    const userADb = testEnv.authenticatedContext("user-a").firestore();
    const ref = doc(userADb, "users/user-a/tasks/task-1");

    // Create must start at revision 1
    await assertFails(
      setDoc(
        doc(userADb, "users/user-a/tasks/task-rev2"),
        validTaskPayload("user-a", "task-rev2", { revision: 2 }),
      ),
    );
    await assertSucceeds(setDoc(ref, validTaskPayload("user-a", "task-1")));

    // Skipping or repeating revision fails
    await assertFails(
      updateDoc(ref, {
        title: "Skip rev",
        revision: 3,
        serverUpdatedAt: serverTimestamp(),
        lastOperationId: "op-skip",
      }),
    );
    await assertFails(
      updateDoc(ref, {
        title: "Same rev",
        revision: 1,
        serverUpdatedAt: serverTimestamp(),
        lastOperationId: "op-same",
      }),
    );

    // Monotonic update succeeds
    await assertSucceeds(
      updateDoc(ref, {
        title: "Updated title",
        revision: 2,
        updatedAt: Timestamp.fromDate(new Date("2026-12-21T10:05:00Z")),
        serverUpdatedAt: serverTimestamp(),
        lastOperationId: "op-2",
      }),
    );

    // Tombstone delete succeeds
    const delTime = Timestamp.fromDate(new Date("2026-12-21T10:10:00Z"));
    await assertSucceeds(
      updateDoc(ref, {
        deletedAt: delTime,
        updatedAt: delTime,
        revision: 3,
        serverUpdatedAt: serverTimestamp(),
        lastOperationId: "op-3",
      }),
    );

    // Hard delete is always forbidden
    await assertFails(deleteDoc(ref));
  });

  it("FR-013 supports composite (serverUpdatedAt, id) paginated change queries for the owner", async () => {
    const userADb = testEnv.authenticatedContext("user-a").firestore();
    await assertSucceeds(
      setDoc(doc(userADb, "users/user-a/tasks/task-a"), validTaskPayload("user-a", "task-a")),
    );
    await assertSucceeds(
      setDoc(doc(userADb, "users/user-a/tasks/task-b"), validTaskPayload("user-a", "task-b")),
    );

    const firstPageQuery = query(
      collection(userADb, "users/user-a/tasks"),
      orderBy("serverUpdatedAt", "asc"),
      orderBy("id", "asc"),
      limit(1),
    );
    const firstSnap = await assertSucceeds(getDocs(firstPageQuery));
    assert.equal(firstSnap.docs.length, 1);

    const lastDoc = firstSnap.docs[0];
    const secondPageQuery = query(
      collection(userADb, "users/user-a/tasks"),
      orderBy("serverUpdatedAt", "asc"),
      orderBy("id", "asc"),
      startAfter(lastDoc.get("serverUpdatedAt"), lastDoc.get("id")),
      limit(1),
    );
    const secondSnap = await assertSucceeds(getDocs(secondPageQuery));
    assert.equal(secondSnap.docs.length, 1);
  });

  it("Feature 012 FR-003 FR-005 permits task deletion only when owner has accountDeletionPending marker", async () => {
    const userADb = testEnv.authenticatedContext("user-a").firestore();
    const userBDb = testEnv.authenticatedContext("user-b").firestore();
    const taskRef = doc(userADb, "users/user-a/tasks/task-del");
    const markerRef = doc(userADb, "users/user-a");

    await assertSucceeds(setDoc(taskRef, validTaskPayload("user-a", "task-del")));

    // Normal hard-delete without pending account deletion marker remains denied
    await assertFails(deleteDoc(taskRef));

    // Cross-user cannot create or delete user-a's account deletion marker
    await assertFails(
      setDoc(doc(userBDb, "users/user-a"), {
        ownerId: "user-a",
        accountDeletionPending: true,
        requestedAt: serverTimestamp(),
      }),
    );

    // Owner writes valid accountDeletionPending marker, deletes task, then removes marker
    await assertSucceeds(
      setDoc(markerRef, {
        ownerId: "user-a",
        accountDeletionPending: true,
        requestedAt: serverTimestamp(),
      }),
    );
    await assertFails(deleteDoc(doc(userBDb, "users/user-a/tasks/task-del")));
    await assertSucceeds(deleteDoc(taskRef));
    await assertSucceeds(deleteDoc(markerRef));
  });
});
