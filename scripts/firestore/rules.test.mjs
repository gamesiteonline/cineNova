import { test, after } from "node:test";
import { readFileSync } from "node:fs";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { doc, getDoc, serverTimestamp, setDoc, writeBatch } from "firebase/firestore";

// Explicit loopback prevents using any configured production project by mistake.
const env = await initializeTestEnvironment({
  projectId: "demo-cinenova",
  firestore: {
    host: "127.0.0.1", port: 9199,
    rules: readFileSync("backend/firestore.rules", "utf8")
  }
});
after(async () => { await env.cleanup(); });
await env.clearFirestore();
const alice = env.authenticatedContext("alice").firestore();
const bob = env.authenticatedContext("bob").firestore();
const guest = env.unauthenticatedContext().firestore();
const record = {
  id:"title", owner:"alice", payload:"{}", progress:0, updated:100,
  favorite:false, watched:false, saved:true
};
const path="users/alice/library/title";
test("a guest cannot write or read an account library", async () => {
  await assertFails(setDoc(doc(guest,path),record));
  await assertFails(getDoc(doc(guest,path)));
});
test("a signed-in owner can save but a different account cannot read or overwrite",async()=>{
  await assertSucceeds(setDoc(doc(alice,path),record));
  await assertSucceeds(getDoc(doc(alice,path)));
  await assertFails(getDoc(doc(bob,path)));
  await assertFails(setDoc(doc(bob,path),record));
});
test("reject an owner mismatch, invalid progress and unexpected fields",async()=>{
  for (const diff of [{owner:"bob"},{progress:-1},{admin:true}])
    await assertFails(setDoc(doc(alice,path),{...record,...diff}));
});
test("username requires an atomic paired claim and stays unique",async()=>{
  await assertFails(setDoc(doc(alice,"handles/name"),{uid:"alice"}));
  function claim(db, uid) {
    const batch=writeBatch(db);
    batch.set(doc(db,"handles/name"),{uid});
    batch.set(doc(db,"users/"+uid),{username:"name",created:serverTimestamp()});
    return batch.commit();
  }
  await assertSucceeds(claim(alice,"alice"));
  await assertFails(claim(bob,"bob"));
  await assertFails(getDoc(doc(bob,"users/alice")));
});
test("no ordinary user can create an administrative role",async()=>{
  await assertFails(setDoc(doc(alice,"admins/alice"),{enabled:true}));
});
