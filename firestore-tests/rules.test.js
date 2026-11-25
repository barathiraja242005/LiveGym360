// Tests firestore.rules on the local emulator: every person tries what the app lets them do, and what it must not.
// Run with `npm test` in this folder (starts and stops the emulator).
import { readFileSync } from 'node:fs';
import { test, before, beforeEach, after } from 'node:test';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc, deleteDoc, writeBatch, deleteField } from 'firebase/firestore';

const TODAY = Math.floor(Date.now() / 86_400_000);
const G = 'g1';
let env;

const person = (role, status, extra = {}) => ({ name: role, photoUrl: null, role, status, joinedAt: 1, ...extra });
// Sets as the app saves them: "reps:kg:seconds:done" joined by "|".
const code = (...sets) => sets.map(({ reps = 10, kg = 20, seconds = 0, done = false }) => `${reps}:${kg}:${seconds}:${done ? 1 : 0}`).join('|');
const sets = (done) => code({ done });
// The old saved form (a list of maps), from before sets were one code.
const oldSets = (done) => [{ reps: 10, weightKg: 20, seconds: 0, done }];
const workout = (extra = {}) => ({
  trainerUid: 't1', memberUid: 'm1', title: 'Push', epochDay: TODAY,
  exercises: [{ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets: sets(false) }],
  status: 'assigned', startedAt: null, completedAt: null, verified: false, trainerNote: '', memberNote: '', ...extra,
});

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-jk',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});
after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const put = (path, data) => setDoc(doc(db, path), data);
    await put(`gyms/${G}`, { name: 'Iron', ownerUid: 'owner', gymCode: 'GYMCOD' });
    await put('codes/GYMCOD', { gymId: G, type: 'gym' });
    await put('codes/TRAIN1', { gymId: G, type: 'trainer', trainerUid: 't1' });
    await put(`gyms/${G}/people/owner`, person('owner', 'active'));
    await put(`gyms/${G}/people/t1`, person('trainer', 'active', { trainerCode: 'TRAIN1' }));
    await put(`gyms/${G}/people/t2`, person('trainer', 'active'));
    await put(`gyms/${G}/people/pend`, person('trainer', 'pending', { joinCode: 'GYMCOD' }));
    await put(`gyms/${G}/people/m1`, person('member', 'active', { trainerUid: 't1', joinCode: 'TRAIN1' }));
    await put(`gyms/${G}/people/m2`, person('member', 'active', { trainerUid: 't2' }));
    await put(`gyms/${G}/people/gone`, person('member', 'removed', { trainerUid: 't1' }));
    await put(`gyms/${G}/people/left`, person('member', 'removed', { trainerUid: 't1', leftSelf: true }));
    await put(`gyms/${G}/assignments/open`, workout());
    await put(`gyms/${G}/assignments/oldform`, workout({ exercises: [{ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets: oldSets(false) }] }));
    await put(`gyms/${G}/assignments/checked`, workout({ status: 'done', verified: true, completedAt: Date.now() - 3_600_000 }));
    await put(`gyms/${G}/assignments/future`, workout({ epochDay: TODAY + 5 }));
    await put(`gyms/${G}/assignments/started`, workout({ status: 'in_progress', startedAt: Date.now() }));
    await put('users/m1', { gymId: G, prefs: { age: 'i:25' } });
  });
});

const as = (uid) => env.authenticatedContext(uid).firestore();
const ref = (db, path) => doc(db, path);
const memberJoin = (code, trainerUid = 't1') => ({ ...person('member', 'active'), trainerUid, joinCode: code });

// ---------- joining and approval ----------

test('owner approves a waiting trainer', async () => {
  await assertSucceeds(updateDoc(ref(as('owner'), `gyms/${G}/people/pend`), { status: 'active' }));
});

test('a trainer cannot approve another trainer', async () => {
  await assertFails(updateDoc(ref(as('t1'), `gyms/${G}/people/pend`), { status: 'active' }));
});

test('a trainer joins with the gym code and waits; naming a trainer to approve them is refused', async () => {
  const db = as('newt');
  await assertFails(setDoc(ref(db, `gyms/${G}/people/newt`), { ...person('trainer', 'pending'), joinCode: 'GYMCOD', trainerUid: 't1' }));
  await assertFails(setDoc(ref(db, `gyms/${G}/people/newt`), person('trainer', 'pending')));
  await assertSucceeds(setDoc(ref(db, `gyms/${G}/people/newt`), { ...person('trainer', 'pending'), joinCode: 'GYMCOD' }));
});

test('a member joins with an active trainer code', async () => {
  await assertSucceeds(setDoc(ref(as('newm'), `gyms/${G}/people/newm`), memberJoin('TRAIN1')));
});

test('a code the trainer retired lets nobody in', async () => {
  await assertSucceeds(updateDoc(ref(as('t1'), 'codes/TRAIN1'), { active: false }));
  await assertFails(setDoc(ref(as('newm'), `gyms/${G}/people/newm`), memberJoin('TRAIN1')));
});

test("only the code's trainer can retire it", async () => {
  await assertFails(updateDoc(ref(as('t2'), 'codes/TRAIN1'), { active: false }));
});

test('someone the gym removed cannot rejoin; someone who left by themselves can', async () => {
  await assertFails(setDoc(ref(as('gone'), `gyms/${G}/people/gone`), memberJoin('TRAIN1')));
  await assertSucceeds(setDoc(ref(as('left'), `gyms/${G}/people/left`), memberJoin('TRAIN1')));
});

test('leaving marks the person as having left by themselves; nobody else can set that', async () => {
  await assertSucceeds(updateDoc(ref(as('m1'), `gyms/${G}/people/m1`), { status: 'removed', leftSelf: true }));
  await assertFails(updateDoc(ref(as('owner'), `gyms/${G}/people/m2`), { status: 'removed', leftSelf: true }));
});

test('a trainer can remove their own member, not approve or touch others', async () => {
  await assertSucceeds(updateDoc(ref(as('t1'), `gyms/${G}/people/m1`), { status: 'removed' }));
  await assertFails(updateDoc(ref(as('t1'), `gyms/${G}/people/gone`), { status: 'active' }));
  await assertFails(updateDoc(ref(as('t1'), `gyms/${G}/people/m2`), { status: 'removed' }));
});

test('names are short and photos must be Google profile photos', async () => {
  const db = as('m1');
  await assertSucceeds(updateDoc(ref(db, `gyms/${G}/people/m1`), { name: 'Meera', photoUrl: 'https://lh3.googleusercontent.com/a/abc' }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/people/m1`), { photoUrl: 'https://tracker.example.com/pixel.png' }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/people/m1`), { name: 'x'.repeat(61) }));
});

test('nobody can raise their own role', async () => {
  await assertFails(updateDoc(ref(as('m1'), `gyms/${G}/people/m1`), { role: 'trainer' }));
});

// ---------- workouts ----------

test('a member logs sets on their open workout and finishes it now', async () => {
  const db = as('m1');
  await assertSucceeds(updateDoc(ref(db, `gyms/${G}/assignments/open`), {
    exercises: [{ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets: sets(true) }],
    status: 'done', startedAt: Date.now() - 600_000, completedAt: Date.now(),
  }));
});

test('a finish time in the future or before the workout day is refused', async () => {
  const db = as('m1');
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { status: 'done', completedAt: Date.now() + 86_400_000 }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { status: 'done', completedAt: (TODAY - 5) * 86_400_000 }));
});

test('an unknown status or a changed number of exercises is refused', async () => {
  const db = as('m1');
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { status: 'champion' }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { exercises: [] }));
});

test('a checked workout is final, but the member can still send a note', async () => {
  const db = as('m1');
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/checked`), { status: 'in_progress' }));
  await assertSucceeds(updateDoc(ref(db, `gyms/${G}/assignments/checked`), { memberNote: 'Felt strong' }));
});

test('a workout that has not opened yet cannot be logged', async () => {
  await assertFails(updateDoc(ref(as('m1'), `gyms/${G}/assignments/future`), { status: 'in_progress', startedAt: Date.now() }));
});

test("a member cannot touch someone else's workout or verify their own", async () => {
  await assertFails(updateDoc(ref(as('m2'), `gyms/${G}/assignments/open`), { memberNote: 'hi' }));
  await assertFails(updateDoc(ref(as('m1'), `gyms/${G}/assignments/open`), { verified: true }));
});

test('a trainer sends a workout to their own member from today, never into the past or to others', async () => {
  const db = as('t1');
  await assertSucceeds(setDoc(ref(db, `gyms/${G}/assignments/new1`), workout()));
  await assertFails(setDoc(ref(db, `gyms/${G}/assignments/new2`), workout({ epochDay: TODAY - 10 })));
  await assertFails(setDoc(ref(db, `gyms/${G}/assignments/new3`), workout({ memberUid: 'm2' })));
  await assertFails(setDoc(ref(db, `gyms/${G}/assignments/new4`), workout({ status: 'done', completedAt: Date.now() })));
});

test('a trainer can take back only a workout nobody started', async () => {
  const db = as('t1');
  await assertSucceeds(deleteDoc(ref(db, `gyms/${G}/assignments/open`)));
  await assertFails(deleteDoc(ref(db, `gyms/${G}/assignments/started`)));
  await assertFails(deleteDoc(ref(db, `gyms/${G}/assignments/checked`)));
});

test('a trainer verifies and notes, but cannot mark a workout done', async () => {
  const db = as('t1');
  await assertSucceeds(updateDoc(ref(db, `gyms/${G}/assignments/checked`), { verified: false, trainerNote: 'Good' }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { status: 'done' }));
});

test('every logged set is checked: believable reps, kilos and seconds', async () => {
  const db = as('m1');
  const ex = (set) => [{ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets: code(set) }];
  await assertSucceeds(updateDoc(ref(db, `gyms/${G}/assignments/open`), { exercises: ex({ reps: 12, kg: 22.5, done: true }) }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { exercises: ex({ kg: 9999, done: true }) }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { exercises: ex({ reps: 500, done: true }) }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { exercises: ex({ kg: -5, done: true }) }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { exercises: ex({ seconds: 99999, done: true }) }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), { exercises: [{ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets: 'lots of kilos' }] }));
});

test('a workout saved in the old form is converted when the member logs it', async () => {
  await assertSucceeds(updateDoc(ref(as('m1'), `gyms/${G}/assignments/oldform`), {
    exercises: [{ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets: sets(true) }],
  }));
});

test('a member cannot swap the exercise or add sets', async () => {
  const db = as('m1');
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), {
    exercises: [{ exerciseId: 'Barbell_Squat', bodyPart: 'LEGS', cue: '', sets: sets(true) }],
  }));
  await assertFails(updateDoc(ref(db, `gyms/${G}/assignments/open`), {
    exercises: [{ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets: code({ done: true }, { done: true }) }],
  }));
});

test('a full workout (12 exercises × 10 sets) fits; more, ticked or impossible sets do not', async () => {
  const db = as('t1');
  const ex = (sets) => ({ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets });
  const ten = code(...Array(10).fill({ reps: 12, kg: 102.5 }));
  await assertSucceeds(setDoc(ref(db, `gyms/${G}/assignments/full`), workout({ exercises: Array(12).fill(ex(ten)) })));
  await assertFails(setDoc(ref(db, `gyms/${G}/assignments/w13`), workout({ exercises: Array(13).fill(ex(sets(false))) })));
  await assertFails(setDoc(ref(db, `gyms/${G}/assignments/s11`), workout({ exercises: [ex(code(...Array(11).fill({})))] })));
  await assertFails(setDoc(ref(db, `gyms/${G}/assignments/ticked`), workout({ exercises: [ex(sets(true))] })));
  await assertFails(setDoc(ref(db, `gyms/${G}/assignments/heavy`), workout({ exercises: [ex(code({ kg: 600 }))] })));
});

test('a member logs every set of a full workout in one save', async () => {
  const t = as('t1');
  const ex = (sets) => ({ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets });
  await assertSucceeds(setDoc(ref(t, `gyms/${G}/assignments/full`), workout({ exercises: Array(12).fill(ex(code(...Array(10).fill({})))) })));
  await assertSucceeds(updateDoc(ref(as('m1'), `gyms/${G}/assignments/full`), {
    exercises: Array(12).fill(ex(code(...Array(10).fill({ reps: 8, kg: 140, done: true })))), status: 'done', completedAt: Date.now(),
  }));
});

test('templates follow the same limits', async () => {
  const db = as('t1');
  const ex = (sets) => [{ exerciseId: 'Pushups', bodyPart: 'CHEST', cue: '', sets }];
  await assertSucceeds(setDoc(ref(db, `gyms/${G}/templates/tp`), { trainerUid: 't1', title: 'Push', exercises: ex(sets(false)) }));
  await assertFails(setDoc(ref(db, `gyms/${G}/templates/tp2`), { trainerUid: 't1', title: 'Push', exercises: ex(code({ reps: 1000 })) }));
});

// ---------- privacy ----------

test('a settings backup is private to its owner', async () => {
  await assertSucceeds(getDoc(ref(as('m1'), 'users/m1')));
  await assertFails(getDoc(ref(as('m2'), 'users/m1')));
});

test('people outside the gym cannot read it', async () => {
  await assertFails(getDoc(ref(as('stranger'), `gyms/${G}/assignments/open`)));
  await assertFails(getDoc(ref(as('stranger'), `gyms/${G}/people/m1`)));
});

test('awards: only the owner saves them, only for a finished month, and never changes them', async () => {
  const db = as('owner');
  const month = new Date(); month.setUTCMonth(month.getUTCMonth() - 1);
  const last = `${month.getUTCFullYear()}-${String(month.getUTCMonth() + 1).padStart(2, '0')}`;
  const now = new Date();
  const thisMonth = `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, '0')}`;
  await assertFails(setDoc(ref(as('t1'), `gyms/${G}/awards/${last}`), { winners: { BEST_MEMBER: 'm1' }, savedAt: 1 }));
  await assertFails(setDoc(ref(db, `gyms/${G}/awards/${thisMonth}`), { winners: { BEST_MEMBER: 'm1' }, savedAt: 1 }));
  await assertSucceeds(setDoc(ref(db, `gyms/${G}/awards/${last}`), { winners: { BEST_MEMBER: 'm1' }, savedAt: 1 }));
  await assertFails(setDoc(ref(db, `gyms/${G}/awards/${last}`), { winners: { BEST_MEMBER: 'm2' }, savedAt: 2 }));
});

// Only the owner sets the gym's logo, and only a small one.
test('owner sets and removes a small gym logo; others cannot', async () => {
  await assertSucceeds(updateDoc(ref(as('owner'), `gyms/${G}`), { logo: 'UklGRg==' }));
  await assertSucceeds(updateDoc(ref(as('owner'), `gyms/${G}`), { logo: deleteField() }));
  await assertFails(updateDoc(ref(as('owner'), `gyms/${G}`), { logo: 'x'.repeat(200_001) }));
  await assertFails(updateDoc(ref(as('owner'), `gyms/${G}`), { logo: 42 }));
  await assertFails(updateDoc(ref(as('t1'), `gyms/${G}`), { logo: 'UklGRg==' }));
  await assertFails(updateDoc(ref(as('m1'), `gyms/${G}`), { logo: 'UklGRg==' }));
});

// A batch like the app's own trainer join (person + code + user link) goes through.
test("the app's trainer-join batch is allowed", async () => {
  const db = as('newt');
  const b = writeBatch(db);
  b.set(ref(db, `gyms/${G}/people/newt`), { ...person('trainer', 'pending'), trainerCode: 'NEWTC1', joinCode: 'GYMCOD' });
  b.set(ref(db, 'codes/NEWTC1'), { gymId: G, type: 'trainer', trainerUid: 'newt' });
  b.set(ref(db, 'users/newt'), { gymId: G });
  await assertSucceeds(b.commit());
});
