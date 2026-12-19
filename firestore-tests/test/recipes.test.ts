import { assertFails, assertSucceeds, type RulesTestEnvironment } from "@firebase/rules-unit-testing";
import {
  arrayRemove,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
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
  });
});

const recipesRef = (db: Firestore) => collection(db, "households", HOUSEHOLD_ID, "recipes");
const recipeRef = (db: Firestore, id = RECIPE_ID) => doc(db, "households", HOUSEHOLD_ID, "recipes", id);

/** Same write as addRecipe: `set` on a new auto-id document with all four fields. */
const addRecipe = (db: Firestore, data: Record<string, unknown>) => setDoc(doc(recipesRef(db)), data);

/** Same write as updateRecipe: `update` with all four fields. */
const updateRecipe = (db: Firestore, data: Record<string, unknown>) => updateDoc(recipeRef(db), data);

describe("recipes: members", () => {
  it("allows the owner and members to list the recipes with the app's query", async () => {
    await assertSucceeds(getDocs(recipesRef(asUser(env, OWNER))));
    await assertSucceeds(getDocs(recipesRef(asUser(env, MEMBER))));
  });

  it("allows a member to read a single recipe", async () => {
    await assertSucceeds(getDoc(recipeRef(asUser(env, MEMBER))));
  });

  it("allows a member to add a recipe", async () => {
    await assertSucceeds(addRecipe(asUser(env, MEMBER), recipe({ name: "Gulaš" })));
  });

  it("allows a member to edit a recipe someone else added", async () => {
    await assertSucceeds(
      updateRecipe(asUser(env, MEMBER), recipe({ name: "Sarma s kiselim zeljem", link: "", note: "Kuhati 3 sata" })),
    );
  });

  it("allows a member to delete a recipe", async () => {
    await assertSucceeds(deleteDoc(recipeRef(asUser(env, MEMBER))));
  });

  // The app deletes the subcollections and the household in one batch; the recipe rule reads the parent before the batch.
  it("allows the owner to delete the household together with its items and recipes in one batch", async () => {
    const db = asUser(env, OWNER);
    const batch = writeBatch(db);
    batch.delete(doc(db, "households", HOUSEHOLD_ID, "items", ITEM_ID));
    batch.delete(recipeRef(db));
    batch.delete(doc(db, "households", HOUSEHOLD_ID));

    await assertSucceeds(batch.commit());
  });

  // region Error handling

  it("rejects a member who left the household", async () => {
    await assertSucceeds(
      updateDoc(doc(asUser(env, MEMBER), "households", HOUSEHOLD_ID), { joinedMembers: arrayRemove(MEMBER) }),
    );
    const db = asUser(env, MEMBER);

    await assertFails(getDocs(recipesRef(db)));
    await assertFails(getDoc(recipeRef(db)));
    await assertFails(addRecipe(db, recipe()));
    await assertFails(updateRecipe(db, recipe({ name: "Gulaš" })));
    await assertFails(deleteDoc(recipeRef(db)));
  });

  // endregion
});

describe("recipes: document shape", () => {
  it("accepts a recipe with only a link", async () => {
    await assertSucceeds(addRecipe(asUser(env, MEMBER), recipe({ link: "https://example.com/r", note: "" })));
  });

  it("accepts a recipe with only a note", async () => {
    await assertSucceeds(addRecipe(asUser(env, MEMBER), recipe({ link: "", note: "Mama's recipe" })));
  });

  it("accepts http and https links", async () => {
    await assertSucceeds(addRecipe(asUser(env, MEMBER), recipe({ link: "http://example.com/recipe?id=1" })));
    await assertSucceeds(addRecipe(asUser(env, MEMBER), recipe({ link: "https://example.com/recipe#step-2" })));
  });

  it("accepts values at the maximum length", async () => {
    const db = asUser(env, MEMBER);

    await assertSucceeds(addRecipe(db, recipe({ name: "n".repeat(100) })));
    await assertSucceeds(addRecipe(db, recipe({ link: "https://" + "a".repeat(2048 - 8) })));
    await assertSucceeds(addRecipe(db, recipe({ note: "n".repeat(3000) })));
  });

  it("accepts non-ASCII values at the maximum length", async () => {
    const db = asUser(env, MEMBER);

    await assertSucceeds(addRecipe(db, recipe({ name: "č".repeat(100) })));
    await assertSucceeds(addRecipe(db, recipe({ note: "ž".repeat(3000) })));
    // size() counts UTF-16 units like Kotlin's String.length: 50 emojis are 100 units (and 400 UTF-8 bytes).
    await assertSucceeds(addRecipe(db, recipe({ name: "🍲".repeat(50) })));
  });

  // region Error handling

  it("rejects unknown fields", async () => {
    await assertFails(addRecipe(asUser(env, MEMBER), recipe({ servings: 4 })));
    await assertFails(updateRecipe(asUser(env, MEMBER), recipe({ servings: 4 })));
  });

  it("rejects a recipe with a missing field", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addRecipe(db, { link: "https://example.com", note: "", category: "savory" }));
    await assertFails(addRecipe(db, { name: "Sarma", note: "Note", category: "savory" }));
    await assertFails(addRecipe(db, { name: "Sarma", link: "https://example.com", category: "savory" }));
  });

  it("rejects fields of the wrong type", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addRecipe(db, recipe({ name: 42 })));
    await assertFails(addRecipe(db, recipe({ link: null })));
    await assertFails(addRecipe(db, recipe({ note: ["a"] })));
  });

  it("rejects a blank name", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addRecipe(db, recipe({ name: "" })));
    await assertFails(addRecipe(db, recipe({ name: "   " })));
    await assertFails(addRecipe(db, recipe({ name: "\t\n" })));
  });

  it("rejects values over the maximum length", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addRecipe(db, recipe({ name: "n".repeat(101) })));
    await assertFails(addRecipe(db, recipe({ link: "https://" + "a".repeat(2049 - 8) })));
    await assertFails(addRecipe(db, recipe({ note: "n".repeat(3001) })));
  });

  it("rejects non-ASCII values over the maximum length", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addRecipe(db, recipe({ name: "č".repeat(101) })));
    await assertFails(addRecipe(db, recipe({ note: "ž".repeat(3001) })));
    // 51 code points but 101 UTF-16 units.
    await assertFails(addRecipe(db, recipe({ name: "🍲".repeat(50) + "a" })));
  });

  it("rejects a recipe with neither a link nor a note", async () => {
    await assertFails(addRecipe(asUser(env, MEMBER), recipe({ link: "", note: "" })));
  });

  it("rejects links that are not a single http(s) URL", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addRecipe(db, recipe({ link: "coolinarika.com" })));
    await assertFails(addRecipe(db, recipe({ link: "ftp://x" })));
    await assertFails(addRecipe(db, recipe({ link: "https://example.com/a recipe" })));
    await assertFails(addRecipe(db, recipe({ link: "https://example.com\n" })));
    await assertFails(addRecipe(db, recipe({ link: "https://" })));
    await assertFails(addRecipe(db, recipe({ link: "see https://example.com" })));
  });

  it("rejects an update that would make the recipe invalid", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(updateRecipe(db, recipe({ name: " " })));
    await assertFails(updateRecipe(db, recipe({ link: "", note: "" })));
    await assertFails(updateRecipe(db, recipe({ link: "coolinarika.com" })));
    await assertFails(updateDoc(recipeRef(db), { link: "" }));
  });

  // endregion
});

describe("recipes: category", () => {
  /** A recipe stored before categories existed: only name, link and note. */
  const seedRecipeWithoutCategory = () =>
    seed(env, async (db) => {
      const { category: _, ...withoutCategory } = recipe();
      await setDoc(doc(db, "households", HOUSEHOLD_ID, "recipes", RECIPE_ID), withoutCategory);
    });

  it("accepts both categories when adding and editing a recipe", async () => {
    const db = asUser(env, MEMBER);

    await assertSucceeds(addRecipe(db, recipe({ category: "savory" })));
    await assertSucceeds(addRecipe(db, recipe({ category: "sweet" })));
    await assertSucceeds(updateRecipe(db, recipe({ category: "sweet" })));
    await assertSucceeds(updateRecipe(db, recipe({ category: "savory" })));
  });

  it("still lets members list and read a recipe stored without a category", async () => {
    await seedRecipeWithoutCategory();
    const db = asUser(env, MEMBER);

    await assertSucceeds(getDocs(recipesRef(db)));
    await assertSucceeds(getDoc(recipeRef(db)));
  });

  it("accepts editing a recipe stored without a category when the edit adds it", async () => {
    await seedRecipeWithoutCategory();

    await assertSucceeds(updateRecipe(asUser(env, MEMBER), recipe({ name: "Torta", category: "sweet" })));
  });

  // region Error handling

  it("rejects a recipe without a category", async () => {
    const { category: _, ...withoutCategory } = recipe();
    const db = asUser(env, MEMBER);

    await assertFails(addRecipe(db, withoutCategory));
  });

  it("rejects editing a recipe stored without a category when the edit does not add it", async () => {
    await seedRecipeWithoutCategory();
    const { category: _, ...withoutCategory } = recipe({ name: "Torta" });

    await assertFails(updateRecipe(asUser(env, MEMBER), withoutCategory));
  });

  it("rejects a category that is not savory or sweet", async () => {
    const db = asUser(env, MEMBER);

    await assertFails(addRecipe(db, recipe({ category: "dessert" })));
    await assertFails(addRecipe(db, recipe({ category: "Savory" })));
    await assertFails(addRecipe(db, recipe({ category: "" })));
    await assertFails(addRecipe(db, recipe({ category: 1 })));
    await assertFails(addRecipe(db, recipe({ category: null })));
    await assertFails(updateRecipe(db, recipe({ category: "dessert" })));
  });

  // endregion
});

describe("recipes: non-members", () => {
  // region Error handling

  it("rejects listing, reading, adding, changing and deleting recipes of a household the user is not in", async () => {
    const db = asUser(env, STRANGER);

    await assertFails(getDocs(recipesRef(db)));
    await assertFails(getDoc(recipeRef(db)));
    await assertFails(addRecipe(db, recipe()));
    await assertFails(updateRecipe(db, recipe({ name: "Gulaš" })));
    await assertFails(deleteDoc(recipeRef(db)));
  });

  it("rejects signed-out users", async () => {
    const db = asSignedOut(env);

    await assertFails(getDocs(recipesRef(db)));
    await assertFails(getDoc(recipeRef(db)));
    await assertFails(addRecipe(db, recipe()));
    await assertFails(updateRecipe(db, recipe({ name: "Gulaš" })));
    await assertFails(deleteDoc(recipeRef(db)));
  });

  // endregion
});
