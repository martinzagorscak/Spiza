import { assertFails, assertSucceeds, type RulesTestEnvironment } from "@firebase/rules-unit-testing";
import {
  arrayRemove,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  setDoc,
  updateDoc,
  where,
  writeBatch,
  type Firestore,
} from "firebase/firestore";
import { afterAll, beforeAll, beforeEach, describe, it } from "vitest";
import {
  asSignedOut,
  asUser,
  createTestEnvironment,
  household,
  HOUSEHOLD_ID,
  item,
  ITEM_ID,
  MEAL_PLAN_ENTRY_ID,
  mealPlanEntry,
  MEMBER,
  OWNER,
  recipe,
  RECIPE_ID,
  seed,
  STRANGER,
} from "./setup";

let env: RulesTestEnvironment;

beforeAll(async () => {
  env = await createTestEnvironment();
});

afterAll(async () => {
  await env.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
  await seed(env, async (db) => {
    await setDoc(doc(db, "households", HOUSEHOLD_ID), household());
    await setDoc(doc(db, "households", HOUSEHOLD_ID, "items", ITEM_ID), item());
    await setDoc(doc(db, "households", HOUSEHOLD_ID, "recipes", RECIPE_ID), recipe());
    await setDoc(doc(db, "households", HOUSEHOLD_ID, "mealPlan", MEAL_PLAN_ENTRY_ID), mealPlanEntry());
    // A past entry (before the visible weeks) and another recipe's entry, for the cleanup and recipe deletion batches.
    await setDoc(doc(db, "households", HOUSEHOLD_ID, "mealPlan", "entry-past"), mealPlanEntry({ date: "2026-12-07" }));
    await setDoc(doc(db, "households", HOUSEHOLD_ID, "recipes", "recipe-2"), recipe({ name: "Gulaš" }));
    await setDoc(
      doc(db, "households", HOUSEHOLD_ID, "mealPlan", "entry-other"),
      mealPlanEntry({ recipeId: "recipe-2", date: "2026-12-22" }),
    );
  });
});

const mealPlanRef = (db: Firestore) => collection(db, "households", HOUSEHOLD_ID, "mealPlan");
const entryRef = (db: Firestore, id = MEAL_PLAN_ENTRY_ID) => doc(db, "households", HOUSEHOLD_ID, "mealPlan", id);

/** Same listener query as observeEntries: the current and the next week, `from <= date < until`. */
const visibleWeeks = (db: Firestore) =>
  query(mealPlanRef(db), where("date", ">=", "2026-12-21"), where("date", "<", "2027-01-04"));

/** Same write as addEntry: `set` on a new auto-id document with all three fields. */
const addEntry = (db: Firestore, data: Record<string, unknown>) => setDoc(doc(mealPlanRef(db)), data);

/** Same write as moveEntry: `update` of date and position. */
const moveEntry = (db: Firestore, data: Record<string, unknown>) => updateDoc(entryRef(db), data);

/** Same as deleteEntriesBefore: query the entries before the kept past week (a week before the first shown day), delete them in one batch. */
async function deletePastEntries(db: Firestore): Promise<void> {
  const past = await getDocs(query(mealPlanRef(db), where("date", "<", "2026-12-14")));
  const batch = writeBatch(db);
  past.docs.forEach((it) => batch.delete(it.ref));
  await batch.commit();
}

/** Same as deleteRecipe: query the recipe's entries, delete them and the recipe in one batch. */
async function deleteRecipeWithEntries(db: Firestore, recipeId = RECIPE_ID): Promise<void> {
  const entries = await getDocs(query(mealPlanRef(db), where("recipeId", "==", recipeId)));
  const batch = writeBatch(db);
  entries.docs.forEach((it) => batch.delete(it.ref));
  batch.delete(doc(db, "households", HOUSEHOLD_ID, "recipes", recipeId));
  await batch.commit();
}

describe("meal plan: members", () => {
  it("allows the owner and members to listen to the visible weeks with the app's query", async () => {
    await assertSucceeds(getDocs(visibleWeeks(asUser(env, OWNER))));
    await assertSucceeds(getDocs(visibleWeeks(asUser(env, MEMBER))));
  });

  it("allows a member to read a single entry", async () => {
    await assertSucceeds(getDoc(entryRef(asUser(env, MEMBER))));
  });

  it("allows a member to plan a recipe", async () => {
    await assertSucceeds(addEntry(asUser(env, MEMBER), mealPlanEntry({ date: "2026-12-24", position: 2 })));
  });

  it("allows a member to move an entry someone else planned", async () => {
    await assertSucceeds(moveEntry(asUser(env, MEMBER), { date: "2026-12-23", position: 3 }));
  });

  it("allows a member to remove an entry", async () => {
    await assertSucceeds(deleteDoc(entryRef(asUser(env, MEMBER))));
  });

  it("allows a member to delete the past entries in one batch", async () => {
    await assertSucceeds(deletePastEntries(asUser(env, MEMBER)));
  });

  it("allows a member to delete a recipe together with its entries in one batch", async () => {
    await assertSucceeds(deleteRecipeWithEntries(asUser(env, MEMBER)));
  });

  // The app deletes the subcollections and the household in one batch; the entry rule reads the parent before the batch.
  it("allows the owner to delete the household together with its items, recipes and meal plan in one batch", async () => {
    const db = asUser(env, OWNER);
    const entries = await assertSucceeds(getDocs(mealPlanRef(db)));
    const batch = writeBatch(db);
    batch.delete(doc(db, "households", HOUSEHOLD_ID, "items", ITEM_ID));
    batch.delete(doc(db, "households", HOUSEHOLD_ID, "recipes", RECIPE_ID));
    batch.delete(doc(db, "households", HOUSEHOLD_ID, "recipes", "recipe-2"));
    entries.docs.forEach((it) => batch.delete(it.ref));
    batch.delete(doc(db, "households", HOUSEHOLD_ID));

    await assertSucceeds(batch.commit());
  });

  // region Error handling

  it("rejects a member who left the household", async () => {
    await assertSucceeds(
      updateDoc(doc(asUser(env, MEMBER), "households", HOUSEHOLD_ID), { joinedMembers: arrayRemove(MEMBER) }),
    );
    const db = asUser(env, MEMBER);

    await assertFails(getDocs(visibleWeeks(db)));
    await assertFails(getDoc(entryRef(db)));
    await assertFails(addEntry(db, mealPlanEntry()));
    await assertFails(moveEntry(db, { date: "2026-12-23", position: 3 }));
    await assertFails(deleteDoc(entryRef(db)));
  });

  // endregion
});

describe("meal plan: document shape", () => {
  it("accepts integer and fractional positions", async () => {
    const db = asUser(env, MEMBER);

    await assertSucceeds(addEntry(db, mealPlanEntry({ position: 4 })));
    await assertSucceeds(addEntry(db, mealPlanEntry({ position: 2.5 })));
  });

  it("accepts a recipe id at the maximum length", async () => {
    await assertSucceeds(addEntry(asUser(env, MEMBER), mealPlanEntry({ recipeId: "r".repeat(128) })));
  });

  // region Error handling

  it("rejects unknown fields", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addEntry(db, mealPlanEntry({ note: "dinner" })));
    await assertFails(moveEntry(db, { date: "2026-12-23", position: 3, slot: "lunch" }));
  });

  it("rejects an entry with a missing field", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addEntry(db, { date: "2026-12-21", position: 1 }));
    await assertFails(addEntry(db, { recipeId: RECIPE_ID, position: 1 }));
    await assertFails(addEntry(db, { recipeId: RECIPE_ID, date: "2026-12-21" }));
  });

  it("rejects fields of the wrong type", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addEntry(db, mealPlanEntry({ recipeId: 42 })));
    await assertFails(addEntry(db, mealPlanEntry({ date: 20261221 })));
    await assertFails(addEntry(db, mealPlanEntry({ position: "1" })));
    await assertFails(addEntry(db, mealPlanEntry({ position: null })));
    await assertFails(moveEntry(db, { date: "2026-12-23", position: "3" }));
  });

  it("rejects an empty or too long recipe id", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addEntry(db, mealPlanEntry({ recipeId: "" })));
    await assertFails(addEntry(db, mealPlanEntry({ recipeId: "r".repeat(129) })));
  });

  it("rejects dates that are not YYYY-MM-DD", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addEntry(db, mealPlanEntry({ date: "2026-12-1" })));
    await assertFails(addEntry(db, mealPlanEntry({ date: "21.12.2026" })));
    await assertFails(addEntry(db, mealPlanEntry({ date: "2026-12-21T00:00" })));
    await assertFails(addEntry(db, mealPlanEntry({ date: " 2026-12-21" })));
    await assertFails(addEntry(db, mealPlanEntry({ date: "" })));
    await assertFails(moveEntry(db, { date: "next monday", position: 3 }));
  });

  // endregion
});

describe("meal plan: non-members", () => {
  // region Error handling

  it("rejects listing, reading, planning, moving and removing entries of a household the user is not in", async () => {
    const db = asUser(env, STRANGER);

    await assertFails(getDocs(visibleWeeks(db)));
    await assertFails(getDoc(entryRef(db)));
    await assertFails(addEntry(db, mealPlanEntry()));
    await assertFails(moveEntry(db, { date: "2026-12-23", position: 3 }));
    await assertFails(deleteDoc(entryRef(db)));
  });

  it("rejects signed-out users", async () => {
    const db = asSignedOut(env);

    await assertFails(getDocs(visibleWeeks(db)));
    await assertFails(getDoc(entryRef(db)));
    await assertFails(addEntry(db, mealPlanEntry()));
    await assertFails(moveEntry(db, { date: "2026-12-23", position: 3 }));
    await assertFails(deleteDoc(entryRef(db)));
  });

  it("rejects deleting a recipe of another household together with its entries", async () => {
    await assertFails(deleteRecipeWithEntries(asUser(env, STRANGER)));
  });

  // endregion
});
