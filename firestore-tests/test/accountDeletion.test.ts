import { assertFails, assertSucceeds, type RulesTestEnvironment } from "@firebase/rules-unit-testing";
import {
  arrayRemove,
  arrayUnion,
  collection,
  doc,
  type DocumentReference,
  type Firestore,
  getDoc,
  getDocs,
  query,
  setDoc,
  where,
  writeBatch,
  type WriteBatch,
} from "firebase/firestore";
import { afterAll, beforeAll, beforeEach, describe, expect, it } from "vitest";
import {
  asUser,
  createTestEnvironment,
  household,
  item,
  JOIN_KEY,
  mealPlanEntry,
  MEMBER,
  OWNER,
  recipe,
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
});

// MEMBER deletes their account: they own OWNED_ID (shared with OWNER) and are only a member of JOINED_ID (owned by OWNER).
const OWNED_ID = "household-owned";
const JOINED_ID = "household-joined";
// OWNER's household the user is added to with their join key while their account is being deleted.
const ADDED_ID = "household-added";
const SECOND_JOIN_KEY = "4f7c1f0e-0000-4000-8000-000000000002";

// ConstraintsManager limits (client-side): HOUSEHOLDS_PER_USER, ITEMS_PER_HOUSEHOLD, RECIPES_PER_HOUSEHOLD and
// RECIPES_PER_MEAL_PLAN_DAY times the 21 days the plan keeps (two shown weeks and one past week of slack).
const MAX_HOUSEHOLDS = 3;
const MAX_ITEMS = 100;
const MAX_RECIPES = 100;
const MAX_MEAL_PLAN_ENTRIES = 5 * 21;

type AddWrites = (batch: WriteBatch) => void;

interface AccountDeletion {
  owned: DocumentReference[];
  /** The final batch: join keys, leaving the other households, the profile. Not yet committed. */
  finalBatch: WriteBatch;
}

/**
 * The same reads as the client's account deletion, in the same order: own join keys, then every household the user is a
 * member of. Returns the owned households (deleted by [deleteOwnedHouseholds]) and the final batch, not yet committed.
 */
async function prepareAccountDeletion(db: Firestore, uid: string): Promise<AccountDeletion> {
  const keys = await assertSucceeds(getDocs(query(collection(db, "joinKeys"), where("userId", "==", uid))));
  const households = await assertSucceeds(
    getDocs(query(collection(db, "households"), where("joinedMembers", "array-contains", uid))),
  );
  const owned = households.docs.filter((it) => it.data().ownerId === uid).map((it) => it.ref);
  const joined = households.docs.filter((it) => it.data().ownerId !== uid);

  const finalBatch = writeBatch(db);
  keys.docs.forEach((it) => finalBatch.delete(it.ref));
  joined.forEach((it) => finalBatch.update(it.ref, { joinedMembers: arrayRemove(uid) }));
  finalBatch.delete(doc(db, "users", uid));
  return { owned, finalBatch };
}

/**
 * Like the client: one owned household after another, each read and deleted with its items, recipes and meal plan in its own batch.
 * [extra] adds writes to every household's batch before it is committed.
 */
async function deleteOwnedHouseholds(db: Firestore, owned: DocumentReference[], extra: AddWrites = () => {}): Promise<void> {
  for (const household of owned) {
    const items = await assertSucceeds(getDocs(collection(db, "households", household.id, "items")));
    const recipes = await assertSucceeds(getDocs(collection(db, "households", household.id, "recipes")));
    const mealPlan = await assertSucceeds(getDocs(collection(db, "households", household.id, "mealPlan")));
    const batch = writeBatch(db);
    items.docs.forEach((it) => batch.delete(it.ref));
    recipes.docs.forEach((it) => batch.delete(it.ref));
    mealPlan.docs.forEach((it) => batch.delete(it.ref));
    batch.delete(household);
    extra(batch);
    await batch.commit();
  }
}

/** The whole client account deletion; [extraFinal] / [extraOwned] add writes to the final / every owned household's batch. */
async function deleteAccount(
  db: Firestore,
  uid: string,
  extraFinal: AddWrites = () => {},
  extraOwned: AddWrites = () => {},
): Promise<void> {
  const { owned, finalBatch } = await prepareAccountDeletion(db, uid);
  await deleteOwnedHouseholds(db, owned, extraOwned);
  extraFinal(finalBatch);
  await finalBatch.commit();
}

/** Same batch as the client's addMemberToHousehold: add the key's user and consume (delete) the key. */
function addMember(db: Firestore, householdId: string, joinKey: string, uid: string): Promise<void> {
  const batch = writeBatch(db);
  batch.update(doc(db, "households", householdId), { joinedMembers: arrayUnion(uid) });
  batch.delete(doc(db, "joinKeys", joinKey));
  return batch.commit();
}

/** Every document path in the emulator, read with the rules disabled. */
async function allPaths(): Promise<string[]> {
  const paths: string[] = [];
  await seed(env, async (admin) => {
    for (const name of ["joinKeys", "users", "households"]) {
      for (const it of (await getDocs(collection(admin, name))).docs) {
        paths.push(it.ref.path);
        if (name === "households") {
          for (const subcollection of ["items", "recipes", "mealPlan"]) {
            (await getDocs(collection(admin, "households", it.id, subcollection))).docs.forEach((child) =>
              paths.push(child.ref.path),
            );
          }
        }
      }
    }
  });
  return paths.sort();
}

describe("account deletion: a batch per owned household, then a final batch", () => {
  beforeEach(async () => {
    await seed(env, async (db) => {
      await setDoc(doc(db, "households", OWNED_ID), household({ ownerId: MEMBER, joinedMembers: [MEMBER, OWNER] }));
      await setDoc(doc(db, "households", OWNED_ID, "items", "item-1"), item({ text: "Milk" }));
      await setDoc(doc(db, "households", OWNED_ID, "items", "item-2"), item({ text: "Bread", isChecked: true, position: 2048 }));
      await setDoc(doc(db, "households", OWNED_ID, "recipes", "recipe-1"), recipe());
      await setDoc(doc(db, "households", OWNED_ID, "mealPlan", "entry-1"), mealPlanEntry());
      await setDoc(doc(db, "households", JOINED_ID), household({ ownerId: OWNER, joinedMembers: [OWNER, MEMBER] }));
      await setDoc(doc(db, "households", JOINED_ID, "items", "item-1"), item());
      await setDoc(doc(db, "households", JOINED_ID, "recipes", "recipe-1"), recipe({ name: "Gulaš" }));
      await setDoc(doc(db, "households", JOINED_ID, "mealPlan", "entry-1"), mealPlanEntry());
      await setDoc(doc(db, "joinKeys", JOIN_KEY), { userId: MEMBER });
      await setDoc(doc(db, "joinKeys", SECOND_JOIN_KEY), { userId: MEMBER });
      await setDoc(doc(db, "users", MEMBER), { name: "Ana", email: "ana@example.com" });
      await setDoc(doc(db, "users", OWNER), { name: "Ivan", email: "ivan@example.com" });
    });
  });

  it("deletes everything the user owns and leaves the other households", async () => {
    await assertSucceeds(deleteAccount(asUser(env, MEMBER), MEMBER));

    // Nothing of the user is left; the other member's household, its items, recipes, meal plan and profile still exist without them.
    expect(await allPaths()).toEqual([
      `households/${JOINED_ID}`,
      `households/${JOINED_ID}/items/item-1`,
      `households/${JOINED_ID}/mealPlan/entry-1`,
      `households/${JOINED_ID}/recipes/recipe-1`,
      `users/${OWNER}`,
    ]);
    await seed(env, async (admin) => {
      expect((await getDoc(doc(admin, "households", JOINED_ID))).data()?.joinedMembers).toEqual([OWNER]);
    });
  });

  // Worst case the app allows (and a bit more: membership of other households on top of the owned maximum, which a race
  // between two devices could produce). Together far above the 500 writes of one batch; proves that each household's 306
  // writes and the item, recipe and meal plan rules' get() of the parent fit in its own batch.
  it("deletes the maximum number of owned households with their items, recipes and meal plan", async () => {
    await seed(env, async (db) => {
      for (let h = 0; h < MAX_HOUSEHOLDS; h++) {
        const id = `max-household-${h}`;
        const batch = writeBatch(db);
        batch.set(doc(db, "households", id), household({ ownerId: STRANGER, joinedMembers: [STRANGER] }));
        for (let i = 0; i < MAX_ITEMS; i++) {
          batch.set(doc(db, "households", id, "items", `item-${i}`), item({ position: i * 1024 }));
        }
        for (let r = 0; r < MAX_RECIPES; r++) {
          batch.set(doc(db, "households", id, "recipes", `recipe-${r}`), recipe({ name: `Recipe ${r}` }));
        }
        for (let e = 0; e < MAX_MEAL_PLAN_ENTRIES; e++) {
          batch.set(doc(db, "households", id, "mealPlan", `entry-${e}`), mealPlanEntry({ recipeId: `recipe-${e}` }));
        }
        await batch.commit();
      }
      await setDoc(doc(db, "households", "stranger-other"), household({ ownerId: OWNER, joinedMembers: [OWNER, STRANGER] }));
      await setDoc(doc(db, "households", "stranger-other-2"), household({ ownerId: MEMBER, joinedMembers: [MEMBER, STRANGER] }));
      await setDoc(doc(db, "joinKeys", "stranger-key-1"), { userId: STRANGER });
      await setDoc(doc(db, "joinKeys", "stranger-key-2"), { userId: STRANGER });
      await setDoc(doc(db, "users", STRANGER), { name: "Marko", email: "marko@example.com" });
    });
    const before = await allPaths();

    await assertSucceeds(deleteAccount(asUser(env, STRANGER), STRANGER));

    const after = await allPaths();
    expect(after.filter((path) => path.includes("max-household") || path.includes("stranger-key"))).toEqual([]);
    expect(after).not.toContain(`users/${STRANGER}`);
    // Only the stranger's documents are gone; everything of MEMBER and OWNER is untouched.
    const strangers = before.filter(
      (path) => path.includes("max-household") || path.includes("stranger-key") || path === `users/${STRANGER}`,
    );
    expect(strangers.length).toBe(MAX_HOUSEHOLDS * (MAX_ITEMS + MAX_RECIPES + MAX_MEAL_PLAN_ENTRIES + 1) + 3);
    expect(after).toEqual(before.filter((path) => strangers.includes(path) === false));
    await seed(env, async (admin) => {
      for (const id of ["stranger-other", "stranger-other-2"]) {
        expect((await getDoc(doc(admin, "households", id))).data()?.joinedMembers).not.toContain(STRANGER);
      }
    });
  });

  // region Error handling

  const rejectedWrites: [string, (db: Firestore) => AddWrites][] = [
    ["deleting another user's profile", (db) => (batch) => batch.delete(doc(db, "users", OWNER))],
    ["deleting a household the user does not own", (db) => (batch) => batch.delete(doc(db, "households", JOINED_ID))],
    ["deleting an item of a household the user is not a member of", (db) => (batch) => batch.delete(doc(db, "households", "foreign", "items", "item-1"))],
    ["deleting a recipe of a household the user is not a member of", (db) => (batch) => batch.delete(doc(db, "households", "foreign", "recipes", "recipe-1"))],
    ["deleting a meal plan entry of a household the user is not a member of", (db) => (batch) => batch.delete(doc(db, "households", "foreign", "mealPlan", "entry-1"))],
  ];

  // The owned households are already deleted by then, but the account itself (profile, join keys, memberships) is intact.
  it.each(rejectedWrites)("rejects the whole final batch when it also contains %s, and a retry succeeds", async (_, rejectedWrite) => {
    await seed(env, async (db) => {
      await setDoc(doc(db, "households", "foreign"), household({ ownerId: OWNER, joinedMembers: [OWNER] }));
      await setDoc(doc(db, "households", "foreign", "items", "item-1"), item());
      await setDoc(doc(db, "households", "foreign", "recipes", "recipe-1"), recipe());
      await setDoc(doc(db, "households", "foreign", "mealPlan", "entry-1"), mealPlanEntry());
    });
    const before = await allPaths();
    const db = asUser(env, MEMBER);

    await assertFails(deleteAccount(db, MEMBER, rejectedWrite(db)));

    expect(await allPaths()).toEqual(before.filter((path) => path.startsWith(`households/${OWNED_ID}`) === false));
    await seed(env, async (admin) => {
      expect((await getDoc(doc(admin, "households", JOINED_ID))).data()?.joinedMembers).toEqual([OWNER, MEMBER]);
    });
    await assertSucceeds(deleteAccount(db, MEMBER));
    expect((await allPaths()).filter((path) => path.includes(MEMBER) || path.includes("joinKeys"))).toEqual([]);
  });

  // Each owned household is deleted atomically with its subcollections, and nothing after a failed batch is attempted.
  it.each(rejectedWrites)("rejects an owned household's whole batch and deletes nothing when it also contains %s", async (_, rejectedWrite) => {
    await seed(env, async (db) => {
      await setDoc(doc(db, "households", "foreign"), household({ ownerId: OWNER, joinedMembers: [OWNER] }));
      await setDoc(doc(db, "households", "foreign", "items", "item-1"), item());
      await setDoc(doc(db, "households", "foreign", "recipes", "recipe-1"), recipe());
      await setDoc(doc(db, "households", "foreign", "mealPlan", "entry-1"), mealPlanEntry());
    });
    const before = await allPaths();
    const db = asUser(env, MEMBER);

    await assertFails(deleteAccount(db, MEMBER, () => {}, rejectedWrite(db)));

    expect(await allPaths()).toEqual(before);
    await seed(env, async (admin) => {
      expect((await getDoc(doc(admin, "households", JOINED_ID))).data()?.joinedMembers).toEqual([OWNER, MEMBER]);
    });
  });

  it("rejects another user deleting someone's account documents", async () => {
    const db = asUser(env, OWNER);
    const batch = writeBatch(db);
    batch.delete(doc(db, "users", MEMBER));
    batch.delete(doc(db, "households", OWNED_ID));
    batch.update(doc(db, "households", JOINED_ID), { joinedMembers: arrayRemove(MEMBER) });

    await assertFails(batch.commit());

    expect(await allPaths()).toContain(`users/${MEMBER}`);
    expect(await allPaths()).toContain(`households/${OWNED_ID}`);
  });

  // The owner adds the user with their key after the deletion read the memberships: the final batch also deletes that key,
  // which no longer exists, so it fails as a whole instead of leaving the user in a household they never see again.
  it("fails the final batch when the owner consumes the user's key between the reads and its commit, and a retry succeeds", async () => {
    await seed(env, (db) => setDoc(doc(db, "households", ADDED_ID), household({ ownerId: OWNER, joinedMembers: [OWNER] })));
    const db = asUser(env, MEMBER);
    const { owned, finalBatch } = await prepareAccountDeletion(db, MEMBER);
    await assertSucceeds(addMember(asUser(env, OWNER), ADDED_ID, JOIN_KEY, MEMBER));
    await assertSucceeds(deleteOwnedHouseholds(db, owned));
    const beforeCommit = await allPaths();

    await assertFails(finalBatch.commit());

    expect(await allPaths()).toEqual(beforeCommit);
    expect(beforeCommit).toContain(`users/${MEMBER}`);
    await assertSucceeds(deleteAccount(db, MEMBER));
    await seed(env, async (admin) => {
      expect((await getDoc(doc(admin, "households", ADDED_ID))).data()?.joinedMembers).toEqual([OWNER]);
      expect((await getDoc(doc(admin, "users", MEMBER))).exists()).toBe(false);
      expect((await getDocs(collection(admin, "joinKeys"))).size).toBe(0);
    });
  });

  it("rejects the owner adding the user with a key the account deletion already deleted", async () => {
    await seed(env, (db) => setDoc(doc(db, "households", ADDED_ID), household({ ownerId: OWNER, joinedMembers: [OWNER] })));
    await assertSucceeds(deleteAccount(asUser(env, MEMBER), MEMBER));

    await assertFails(addMember(asUser(env, OWNER), ADDED_ID, JOIN_KEY, MEMBER));

    await seed(env, async (admin) => {
      expect((await getDoc(doc(admin, "households", ADDED_ID))).data()?.joinedMembers).toEqual([OWNER]);
    });
  });

  // endregion
});
