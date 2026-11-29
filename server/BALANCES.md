# Server-authoritative balances

Status: implemented in `src/` (Cloudflare Pages Functions with D1 and Durable Objects, free plan) and covered by `test/*.test.mjs` (run each with `node --test`). All money lives on the server: the phone sends events and never a balance. Guests earn nothing. Reward paths: daily ladder (`daily.js`), ads with a server amount and a daily cap (`account.js` CFG.ADS), server-run Wall War matches, tasks, invites with same-network and per-inviter limits, leaderboard and box rewards. Every credit has a unique tx id per account (replays change nothing). Mail codes are capped at 100 a day (`MAIL_DAY_MAX`). `/health` shows version and commit. `POST /acct/delete` removes an account on a DELETE confirm.

The sections below are the original design notes and may differ in detail from the code.

## Rules
1. The phone never sends a balance. It sends events: `{seq, txId, kind, delta, evidence}`. The server computes `coins`, `diamonds`, `xp` itself.
2. Each `txId` is applied once per account (unique key). A replay returns the stored result and changes nothing.
3. Events apply in `seq` order per device. A gap or a lower seq is rejected and the device resyncs from the server balance (the server wins on conflict).
4. A debit that would go below zero is rejected.
5. Credits are checked against rules the server knows, not the amount the phone claims:
   - match rewards: bounded per match and per day, and only for a match id the server can tie to the account (online matches: the server saw the game; offline matches: capped daily because a hacked client can fake them).
   - rewarded ads: only through ad server-side verification callbacks; a client claim alone grants nothing in production.
   - purchases (later, separate approval): only after Play purchase verification on the server.
6. Per-account and per-IP rate limits; daily credit caps; every applied event is stored in an append-only ledger so a balance can be audited and rebuilt.
7. Sessions use unguessable per-session tokens bound to the account on the server; room codes are never authorization.
8. Limit that remains for any design: offline-earned coins on a modified phone cannot be proven honest. The server caps them; it cannot stop all cheating.

## Candidate backends (no account created, nothing approved)
- Cloudflare Worker + D1: Workers Free 5M rows read/day, 100k rows written/day, 5 GB, 10 databases (https://developers.cloudflare.com/d1/platform/pricing/). Needs a sign-in method built by us.
- Firebase Spark: Auth 50K MAU; Firestore free 1 GiB, 50k reads, 20k writes per day, one free database per project (https://firebase.google.com/docs/firestore/quotas). Email link sign-in on Android needs Firebase Hosting links, Android App Links, SDK 23.2.0+ (https://firebase.google.com/docs/auth/android/email-link-auth). Security rules alone cannot enforce rule 5, so a Cloud Function or Worker still has to validate events.

## Implemented in source (not deployed): `src/account.js`, `schema.sql`, `test/account.test.mjs`
Run: `node test/account.test.mjs` (Node 22, uses node:sqlite as a stand-in for D1). 8 tests pass locally. Not run against real Cloudflare.
- Sign-in: Google ID token verified in the Worker (RS256 signature against Google's published keys, issuer, our client id as audience, expiry), one account per Google id. Optional backup recovery code (130 bits, shown once, stored as SHA-256 hash) for players without Google. Login attempts rate limited per IP.
- Sessions: 256-bit random token, stored hashed, 30-day expiry, rotation, revoke one or all.
- Events: ordered by seq, each tx id applied once, spend cannot go below zero, batch and rate limits.
- Trusted credits come only from the server: daily login (server day, server amount), ad server-side verification and server-run online matches and verified purchases through `creditVerified` (endpoints not written yet). Everything else a phone reports is stored as an unverified claim and does not change the balance. `OFFLINE_CLAIM_DAILY_CAP = 0` means offline earnings stay on the phone until the owner decides otherwise.
- Known gaps: the Worker HTTP routes, JWKS fetching and caching, ad SSV endpoint, online match verification, and the Android client (Credential Manager sign-in, Keystore token storage, outbox upload) are not written. Check-then-write steps are not one atomic transaction; tx primary keys and single-statement balance updates protect balances, but concurrent requests with the same seq need a Durable Object or D1 batch before production.
