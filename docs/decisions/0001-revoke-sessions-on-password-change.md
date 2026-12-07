# Decision 0001: Sessions survive a password change

Lab: Engineering Decision-Making Process, 7 December 2026.
Author: Abdurauf Qarshiboyev. Branch: `lab/revoke-sessions-on-password-change`, based on `feature/ACC-7-change-own-password` (release 1.4.0, PR #11).

Steps 1 to 4 were written and committed **before** any code was changed, so the predictions below can be compared with what actually happened (step 6).

## 1. The feature and its weakness

**Feature:** login and sessions (ACC-4), and password changes, both by the CEO on the Users page (ACC-4) and by users themselves (ACC-7, 1.4.0).

**Weakness:** login returns a signed JWT that is valid for 12 hours (`app.jwt.ttl-hours`). The server never checks whether the password changed after the token was issued. So when a password is changed because it may have leaked, anyone already holding a token keeps full access for up to 12 more hours. "Log out" only deletes the token in the browser.

It is a **known** weakness. PR #11 lists it under "Known limitation: tokens are stateless JWTs, so other sessions that are already signed in stay valid until their token expires."

**Reproduced** on the running app (Docker, PostgreSQL 16, build of 1.4.1):

| Step | Result |
|---|---|
| `accountant` logs in and gets token T | 200 |
| CEO resets the accountant's password (`PUT /api/users/{id}`) | 200 |
| Login with the old password | 401, as expected |
| `GET /api/auth/me` with the old token T | **200**: still signed in |
| `GET /api/accounting/accounts` with T | **200**: still reads the books |

What already works: a **disabled** user is cut off at once, because every request loads the user and checks `active`. A **role change** also applies at once, because the role is read from the database, not from the token.

## 2. Selection criteria

| Criterion | Weight | What a high score (5) means |
|---|---|---|
| Security | 30% | Old sessions stop working as soon as the password changes |
| Cost (hours) | 20% | Few hours of work |
| Risk of new bugs | 20% | Small change in the login path; few existing tests break |
| Maintainability | 20% | Little new code, no new infrastructure, fits the module rules (`ArchitectureTest`) |
| Operations and UX | 10% | No extra servers or per-request cost, users aren't logged out unexpectedly |

Security has the biggest weight because the whole point of changing a leaked password is to lock the attacker out.

## 3. Alternatives

| | Alternative | Kind | How it works |
|---|---|---|---|
| A | Do nothing | do nothing | Keep 12-hour tokens and document the limitation. |
| B | Short token lifetime | patch | Lower `ttl-hours` to 30 minutes. A stolen token works for at most 30 minutes, but everyone has to log in again every 30 minutes. |
| C | Token version | patch | Each user gets a `tokenVersion` number, stored with the user and copied into every token as a claim. Changing the password increases it. A token whose version doesn't match the user's is rejected. Every request already loads the user, so this adds no database query. After changing their own password, the user gets a new token so their own session continues. |
| D | Revoked-token list | refactor | Give each token an ID and keep a table of revoked IDs that every request checks. Revoking all of a user's tokens means also recording every token issued, plus a clean-up job for expired rows. This would also allow "log out this device". |
| E | Server-side sessions | rewrite | Replace JWTs with random session IDs stored in a `sessions` table (or Spring Session JDBC). Revoking is deleting rows, and "log out" becomes real. Rewrites the login path and the authentication filter. |
| F | Spring Authorization Server | library | Use Spring Authorization Server to issue tokens and the OAuth2 resource server to check them, with token introspection for revocation. |
| G | External identity provider | service | Move login to Keycloak or Auth0 (OpenID Connect). The provider handles sessions, revocation and lockout. Needs a new container or a paid service, and a redirect-based login page. |

## 4. Evaluation and predictions

Scores from 1 (bad) to 5 (good); weighted total out of 5.

| | Security 30% | Cost 20% | Risk 20% | Maint. 20% | Ops/UX 10% | **Total** |
|---|---|---|---|---|---|---|
| A Do nothing | 1 | 5 | 5 | 4 | 5 | 3.6 |
| B Short lifetime | 2 | 5 | 4 | 4 | 1 | 3.3 |
| **C Token version** | 4 | 4 | 4 | 4 | 4 | **4.0** |
| D Revoked-token list | 5 | 2 | 3 | 3 | 5 | 3.6 |
| E Server-side sessions | 5 | 2 | 2 | 4 | 5 | 3.6 |
| F Spring Authorization Server | 5 | 1 | 1 | 3 | 3 | 2.8 |
| G External identity provider | 5 | 1 | 1 | 3 | 2 | 2.7 |

C gets 4 and not 5 for security because it revokes **all** of a user's sessions on a password change, but it can't log out a single device.

### Predictions

| | Hours | Lines changed | Existing tests likely to break |
|---|---|---|---|
| A | 0 | 0 | 0 |
| B | 0.25 | about 2 (config) | 0 |
| **C** | **2** | **about +160 / −15 in about 12 files** | **3** (see below) |
| D | 6 | about +350 / −20 | 2 to 4 |
| E | 8 | about +400 / −150 | 4 to 10 |
| F | 16 | about +500 / −200 | 10 or more (all identity tests) |
| G | 20 or more, plus server setup | about +600 / −300, mostly frontend login | all identity and audit login tests |

**Detailed predictions for C:**

- **Production code:** about 60 lines in `UserAccount`, `UserRecord`, the repository mapping, `TokenService` / `JwtTokenService`, `LoginUser`, `AuthenticateToken`, `ChangeOwnPassword`, `AuthController` and the frontend `ChangePasswordDialog` / `api.ts`.
- **Tests:** about 100 lines: a domain test for the version bump and integration tests for both reset paths.
- **Existing tests that will break:**
  1. `ChangeOwnPasswordTest`: it won't compile, because `ChangeOwnPassword` will need a `TokenService` to issue the new token.
  2. `IdentityAccessIntegrationTest.anyUserCanChangeTheirOwnPasswordWithTheCurrentOne`: it expects `204 No Content`, but the endpoint will return the new token with `200`.
  3. `AuditIntegrationTest.aUserChangingTheirOwnPasswordIsAuditedWithoutAnyPassword`: it also expects `204`.
- **Baseline before the change:** 129 backend tests, all passing.
- **Database:** one new column, added automatically at start-up. Existing users start at version 0, and tokens issued before the upgrade count as version 0, so a deploy doesn't log anyone out.

## 5. Selected alternative

**C, token version.** It closes the gap the weakness is about, a password change, at the lowest cost and risk. It needs no new table, job or server, and it costs nothing per request because the user is already loaded. D and E would also give "log out this device", but at three to four times the cost and with more risk in the login path. That can be a later decision if it's needed.

## 6. Results: predicted and actual

### Commits

| Commit | Time | What |
|---|---|---|
| `f738518` | 15:56:07 | Steps 1 to 5 with the predictions, before any code |
| `d971930` | 15:57:05 | Production change (backend and frontend), existing tests not touched |
| `2159a8c` | 15:58:34 | Two broken tests updated, 9 new tests |

### Comparison

| Measure | Predicted | Actual | Difference |
|---|---|---|---|
| Time spent (from commits) | 2 hours | 2 min 27 s from `f738518` to `2159a8c` | Far less. The code was written with an AI coding assistant (Claude Code), and the 2-hour estimate was for writing it by hand. Checking it on PostgreSQL and in the browser came after the last commit and isn't in the commit time. |
| Lines changed, total | about +160 / −15 | **+212 / −36** | 33% more added lines |
| Production code | about 60 lines in about 10 files | +63 / −28 in **12 files** | Close on lines; 2 more files (`TokenService` and `JpaUserAccountRepository` were in the list but not counted) |
| Test code | about 100 lines | +149 / −8 in 5 files | 49% more: the integration tests needed helpers, and two small new test classes were added |
| Existing tests broken | 3 | **3, the same three** | Exactly as predicted (details below) |
| Tests passing | 129 before | **138 after, 0 failing** | +9 new tests |

**Tests that broke:**

1. `ChangeOwnPasswordTest` didn't compile, as predicted, because the constructor gained a `TokenService`. It also failed in a second place I didn't predict: `UserAccount.restore(...)` gained a `tokenVersion` argument and the test builds a user with it.
2. `IdentityAccessIntegrationTest.anyUserCanChangeTheirOwnPasswordWithTheCurrentOne`: `expected:<204> but was:<200>`, as predicted.
3. `AuditIntegrationTest.aUserChangingTheirOwnPasswordIsAuditedWithoutAnyPassword`: `expected:<204> but was:<200>`, as predicted.

No other test broke, including `ArchitectureTest`.

### Does it fix the weakness?

The step 1 reproduction, repeated on the running app after the change:

| Step | Before | After |
|---|---|---|
| Old token after the CEO resets the password, `GET /api/auth/me` | 200 | **401** |
| Same token, `GET /api/accounting/accounts` | 200 | **401** |
| Another device's token after the user changes their own password | 200 | **401** |
| The token returned by the change (this session continues) | n/a | 200 |
| Other users' sessions, including the CEO's | 200 | 200 |

Upgrade on PostgreSQL 16, with users created by the old version: the `token_version` column was added at start-up (integer, default 0, not null) and every user started at 0. A token issued by the old version still worked after the deploy, so nobody was logged out by the upgrade.

### What I didn't predict

- **The CEO resetting their own password on the Users page signs the CEO out.** That page uses the CEO's user-management endpoint, which doesn't hand back a new token, so the CEO's own session ends with the old password. It's safe but surprising. A follow-up could make the Users page send the CEO to "Change password" for their own account.
- The extra `restore(...)` compile error described above. Any change to a constructor or factory method breaks every caller, test fakes included, and I should have counted those.

## 7. Would I make the same choice again?

**Yes.** Alternative C closed the gap the weakness was about, a password change, for the cost of one integer column. It adds no database query per request, needs no new table, job or server, and the deploy logged nobody out. The predictions about which tests would break were exact, which confirms the change stayed as small and contained as planned.

What I'd do differently:

- **Count signature changes when predicting breakage.** For every constructor or factory method that changes, list all of its callers, tests included.
- **Plan the edge cases of "who is changing whose password".** The CEO changing their own password through user management was missed.

When I'd choose differently: if "log out this device" or a list of active sessions becomes a requirement, C can't do it. Then D (revoked-token list) or E (server-side sessions) is worth its three to four times higher cost, and the version number from C could stay as the "log out everywhere" switch.
