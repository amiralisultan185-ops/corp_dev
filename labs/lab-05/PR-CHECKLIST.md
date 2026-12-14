Current product roles: CLIENT sends requests and sees their own appointments; STAFF reviews and accepts requests. V3 stores ownership. Browser and automated tests verify the complete workflow.

# PR draft — Appointment authentication and confirmation

Title: `<YOUR-STORY-ID> — Appointment JWT security and access desk (Lab 5)`

Appointment's create/read API now requires a valid Bearer token. A client
can register and read a visit but gets 403 when confirming it; a employee
can persist the existing REQUESTED-to-CONFIRMED transition. The custom access
desk supports both users, trusted identity, role checks and logout.
The dedicated `/` sign-in page opens the separate `/appointments` workspace
after login. Logout and full refresh return to sign-in; the token stays in memory.

Validation: Java 21, PostgreSQL 18.3; `mvn -q verify` passed all 71 tests.
Lab 3 regression passed 26 tests. The browser demonstration covered bad login,
junior denial without a status change, senior confirmation, validation and logout.

Replace the Story ID placeholder with your team's actual Jira story before
opening the PR. No PR has been created or pushed by this implementation task.

- [ ] Story IDs in the title — replace `<YOUR-STORY-ID>`
- [x] Same Appointment product as Labs 1–4; CLIENT/STAFF and confirm
- [x] README rules table: two roles, locked action, 401 versus 403
- [x] Login returns `accessToken`, `Bearer`, `expiresIn` 900
- [x] HS256, issuer `appointment`, unprefixed `roles`, 15 minutes; one bad-login message
- [x] 401/403 have `code`, `message`, `correlationId` and the required messages
- [x] Confirmation uses `Authentication.getName()`; junior never calls the service
- [x] `@PreAuthorize` matches URL role; domain has no Spring imports
- [x] Secret in YAML, 32+ characters/bytes; prod from `CSS_JWT_SECRET`, no Java key literal
- [x] BCrypt via `PasswordEncoder`; two in-memory users only in dev
- [x] Locked matcher first; final denyAll; no form login/Basic; stateless
- [x] Health/springdoc public; env/heapdump blocked
- [x] Web slice covers 401, 403, senior success, me and health; real issue/decode test
- [x] Inherited 201/400/404/409 tests now send JWTs; `mvn -q verify` green
- [x] Custom page at `/`, served from the same process's `static/`
- [x] Browser shows junior 403, senior CONFIRMED, no raw JWT and logout 401
- [x] User-requested extension: custom accounts in a V2 table, BCrypt, client-only registration
- [x] No Docker or outbound HTTP; target ignored
