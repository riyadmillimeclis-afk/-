const { readFileSync } = require('node:fs');
const { describe, it, before, after, beforeEach } = require('node:test');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'demo-riyad-games';
const DB_ID = 'ai-studio-android-riyadgam-04b69079-c3a3-481f-b298-bdf725cbe965';

let testEnv;

function pastTimestamp() {
  return new Date(Date.now() - 2000);
}

function validRoomData(hostUid = 'alice') {
  const ts = pastTimestamp();
  return {
    gameType: 'CHECKERS',
    variant: 'SHORT',
    hostUid,
    hostName: 'Алиса',
    guestUid: '',
    guestName: '',
    memberUids: [hostUid],
    status: 'WAITING',
    turnUid: hostUid,
    winnerUid: '',
    moveSeq: 0,
    lastMoveSummary: 'Ожидание соперника',
    stateData: { turn: 'WHITE', rows: ['b', 'w'] },
    createdAt: ts,
    updatedAt: ts,
  };
}

describe('Riyad games online_rooms security rules', () => {
  before(async () => {
    const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085').split(':');
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host,
        port: Number(portStr),
        rules: readFileSync('firestore.rules', 'utf8'),
      },
    });
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    if (testEnv) await testEnv.cleanup();
  });

  function dbFor(uid) {
    return testEnv.authenticatedContext(uid).firestore(DB_ID);
  }

  it('denies unauthenticated access completely', async () => {
    const unauth = testEnv.unauthenticatedContext().firestore(DB_ID);
    await assertFails(unauth.doc('online_rooms/AB12CD').get());
    await assertFails(unauth.doc('online_rooms/AB12CD').set(validRoomData('anon')));
  });

  it('allows host to create a valid WAITING room and denies malformed payloads', async () => {
    const alice = dbFor('alice');
    await assertSucceeds(alice.doc('online_rooms/AB12CD').set(validRoomData('alice')));

    // Bad roomId (lowercase)
    await assertFails(alice.doc('online_rooms/ab12cd').set(validRoomData('alice')));

    // Extra unexpected field
    await assertFails(
      alice.doc('online_rooms/EF34GH').set({ ...validRoomData('alice'), evil: true }),
    );

    // Spoofed hostUid
    await assertFails(alice.doc('online_rooms/IJ56KL').set(validRoomData('bob')));

    // Unknown gameType
    await assertFails(
      alice.doc('online_rooms/MN78OP').set({ ...validRoomData('alice'), gameType: 'POKER' }),
    );

    // Future timestamp denied
    await assertFails(
      alice.doc('online_rooms/QR90ST').set({
        ...validRoomData('alice'),
        updatedAt: new Date(Date.now() + 3600_000),
      }),
    );
  });

  it('allows second user to join, enforces turn order, filtered queries, and terminal lock', async () => {
    const alice = dbFor('alice');
    const bob = dbFor('bob');
    const charlie = dbFor('charlie');

    await assertSucceeds(alice.doc('online_rooms/ROOM01').set(validRoomData('alice')));

    // Unfiltered list denied
    await assertFails(bob.collection('online_rooms').get());

    // Filtered WAITING query allowed
    await assertSucceeds(bob.collection('online_rooms').where('status', '==', 'WAITING').get());

    // Host cannot join own room
    await assertFails(
      alice.doc('online_rooms/ROOM01').update({
        guestUid: 'alice',
        guestName: 'Алиса',
        memberUids: ['alice', 'alice'],
        status: 'PLAYING',
        updatedAt: pastTimestamp(),
      }),
    );

    // Bob joins cleanly
    await assertSucceeds(
      bob.doc('online_rooms/ROOM01').update({
        guestUid: 'bob',
        guestName: 'Боб',
        memberUids: ['alice', 'bob'],
        status: 'PLAYING',
        updatedAt: pastTimestamp(),
      }),
    );

    // Outsider Charlie cannot read active PLAYING room
    await assertFails(charlie.doc('online_rooms/ROOM01').get());

    // Alice commits move 1 (her turn)
    await assertSucceeds(
      alice.doc('online_rooms/ROOM01').update({
        turnUid: 'bob',
        winnerUid: '',
        status: 'PLAYING',
        moveSeq: 1,
        lastMoveSummary: 'Ход сделан',
        stateData: { turn: 'BLACK', rows: ['w', 'b'] },
        updatedAt: pastTimestamp(),
      }),
    );

    // Alice cannot move twice in a row (now Bob's turn)
    await assertFails(
      alice.doc('online_rooms/ROOM01').update({
        turnUid: 'bob',
        winnerUid: '',
        status: 'PLAYING',
        moveSeq: 2,
        lastMoveSummary: 'Чит',
        stateData: { turn: 'BLACK' },
        updatedAt: pastTimestamp(),
      }),
    );

    // Bob cannot skip moveSeq (must be 2)
    await assertFails(
      bob.doc('online_rooms/ROOM01').update({
        turnUid: 'alice',
        winnerUid: '',
        status: 'PLAYING',
        moveSeq: 5,
        lastMoveSummary: 'Скачок',
        stateData: { turn: 'WHITE' },
        updatedAt: pastTimestamp(),
      }),
    );

    // Bob finishes via resign
    await assertSucceeds(
      bob.doc('online_rooms/ROOM01').update({
        status: 'FINISHED',
        winnerUid: 'alice',
        lastMoveSummary: 'Соперник сдался',
        updatedAt: pastTimestamp(),
      }),
    );

    // Terminal state locked: nobody can update FINISHED room
    await assertFails(
      alice.doc('online_rooms/ROOM01').update({
        status: 'PLAYING',
        updatedAt: pastTimestamp(),
      }),
    );
  });

  it('allows host to delete own WAITING room and blocks others', async () => {
    const alice = dbFor('alice');
    const bob = dbFor('bob');
    await assertSucceeds(alice.doc('online_rooms/WAIT99').set(validRoomData('alice')));
    await assertFails(bob.doc('online_rooms/WAIT99').delete());
    await assertSucceeds(alice.doc('online_rooms/WAIT99').delete());
  });
});
