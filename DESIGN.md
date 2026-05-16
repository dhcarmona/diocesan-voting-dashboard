# Church Gathering Voting System — Design & Planning Document

## 1. Project Overview

A standalone, offline-capable digital voting application to replace the manual voting process at national church gatherings. The system runs locally on a laptop brought to each gathering and serves a web interface to 100–200 registered voters via a local Wi-Fi network. No internet connection is required during the gathering itself.

### Key Goals
- Eliminate paper ballots and manual vote counting
- Enforce that only pre-registered members can vote
- Support two distinct voting types: Resolution and Position
- Guarantee vote anonymity for Position voting
- Display live results on a projector
- Track participation and quorum

---

## 2. Context

### The Church
- Country-wide organization with multiple congregations across Costa Rica
- Holds national gatherings occasionally, at which binding votes are taken
- 100–200 registered voting members per gathering

### Existing Infrastructure
- A cloud-hosted web application ("the Dashboard") built with Java and Spring Boot
- Used for congregational reporting (attendance, finances, etc.)
- Users authenticate via a login link sent over WhatsApp
- **This voting application is separate from the Dashboard** — different repo, different deployment, different database

### Guaranteed On-Site Assets
- A projector and screen
- A decently powerful laptop (the voting server)
- A dedicated Wi-Fi router (local network only, no internet uplink required)

---

## 3. Architecture

### Deployment Model

```
[Laptop — runs the voting server]
  Spring Boot app (fat JAR, self-contained)
  H2 embedded database (persists to local file)
  Accessible at http://10.0.0.1 on local network
         |
  [Wi-Fi Router — local network only]
         |
  [Voter phones — connect to local Wi-Fi, use browser]
         |
  [Projector — second browser tab/window on laptop, fullscreen]
```

### Tech Stack
- **Backend:** Java, Spring Boot (fat JAR — single executable)
- **Database:** H2 embedded (file-persisted, no installation required)
- **Frontend:** React (served as static assets from the Spring Boot JAR)
- **Real-time:** STOMP over WebSocket for live updates to admin, voter, and projector views
- **Packaging:** Executable JAR with a launcher script; admin double-clicks to start

### Internet Dependency
| Moment | Internet needed? |
|---|---|
| Before gathering: pull voter list from Dashboard | Optional (manual import as fallback) |
| At gathering: all voting operations | ❌ None required |
| After gathering: export results to Dashboard | Optional |

---

## 4. Voter Authentication & Check-in

### QR Card System

Before each gathering, the admin generates a **unique QR card per registered voter**. Cards are printed and handed out at the entrance.

Each card contains:
- Voter's full name (for easy distribution)
- A QR code encoding `http://10.0.0.1/vote/{token}`
- Wi-Fi network name (SSID) and password
- A short alphanumeric backup code (e.g., `K7-4FX2`) for manual entry if QR scanning fails

### Check-in Flow

```
1. Voter arrives at entrance
2. Staff finds their card (alphabetical list, or searchable staff tablet)
3. Voter connects their phone to the gathering Wi-Fi (credentials on the card)
4. Voter scans QR code → browser opens → authenticated and checked in
   └── Fallback: voter goes to http://10.0.0.1 and types backup code
5. Phone shows waiting screen: "You're checked in. Voting will begin shortly."
6. Server marks voter as present; projector quorum meter updates in real time
```

### Edge Cases

| Situation | Resolution |
|---|---|
| Voter lost their card | Staff tablet shows their QR fullscreen from the voter list |
| Phone can't scan QR | Voter enters backup code manually at `http://10.0.0.1` |
| Voter arrives after session opens | Can still check in and vote on any open or future items |
| Voter tries to vote twice | Token is invalidated per item after first submission; second attempt shows "already voted" message |

---

## 5. Gathering Lifecycle

```
SETUP → CHECK-IN → IN SESSION → CLOSED
```

| State | Description |
|---|---|
| **SETUP** | Admin creates gathering, imports voter list, prints QR cards |
| **CHECK-IN** | Doors open; voters arrive and scan cards; quorum meter visible on projector |
| **IN SESSION** | Admin has confirmed quorum and opened the session; voting items can be opened one at a time |
| **CLOSED** | All items completed; session closed; results report generated |

### Quorum

- Configured per gathering as a percentage of registered voters (e.g., 60%)
- Met when enough voters have checked in
- Projector displays a live quorum meter during check-in
- Admin receives a visual confirmation when quorum is met and can open the session
- Quorum is **continuously monitored** throughout the session. If attendance drops below the threshold, the admin is blocked from opening new voting items until quorum is restored
- Voters can mark themselves as departed via their phone, or the admin can manually mark a voter as departed from the session control screen

---

## 6. Voting Types

### 6.1 Resolution Voting

A resolution text is presented to all members. They vote between a fixed set of options.

- Default options: **Yes / No / Abstain**
- Admin may configure a custom third option per resolution (e.g., "Table for later")
- Results are determined by two configurable fields set per resolution:
  - **Approval threshold %** — e.g., 50% (simple majority), 66% (supermajority)
  - **Denominator rule** — either *votes cast* or *members present*
- Example with 50% threshold, 150 present, 120 vote, 65 say Yes:
  - Against votes cast: 65/120 = 54% ✅
  - Against members present: 65/150 = 43% ❌
- The projector results screen explicitly states which rule was in effect

### 6.2 Position Voting

A list of approved candidates is presented for a specific role. The candidate with the most votes is elected.

- Voters select exactly one candidate
- **Vote anonymity is mandatory** — individual choices must never be traceable to a voter
- Live vote counts are **not shown** while voting is open (to avoid influencing remaining voters)
- Results shown only after admin closes the item
- **Tie handling:** If two or more candidates are tied, the system flags the tie clearly on the projector and admin screen. The admin can then either manually declare a winner or open a new vote for the same position

---

## 7. Vote Anonymity Design

For all voting items (but especially mandatory for Position voting), individual choices are never stored alongside voter identity.

### Two-Table Separation

```
voter_participation          ← WHO voted (no choice stored)
─────────────────────────────
gathering_voter_id
voting_item_id
voted_at

vote                         ← WHAT was chosen (no voter stored)
─────────────────────────────
voting_item_id
voting_option_id
submitted_at
```

These two tables share no common key. Even with full database access, individual votes cannot be attributed to specific voters.

**Submission transaction (atomic):**
1. Verify voter has not already participated (check `voter_participation`)
2. Insert into `vote` (no voter identity)
3. Insert into `voter_participation` (no choice)
4. Invalidate token for this item

---

## 8. Data Model

```
Gathering
  id, name, date, location, status (SETUP|CHECK_IN|IN_SESSION|CLOSED),
  attendance_quorum_pct, created_at

GatheringVoter
  id, gathering_id, full_name, phone_number,
  token (unique, opaque), checked_in_at (nullable)

VotingItem
  id, gathering_id, sequence, type (RESOLUTION|POSITION),
  title, body_text, status (PENDING|OPEN|CLOSED),
  approval_threshold_pct,
  approval_denominator (VOTES_CAST|MEMBERS_PRESENT),
  show_live_counts (default: false)

VotingOption
  id, voting_item_id, label, sequence

VoterParticipation          ← WHO voted
  id, gathering_voter_id, voting_item_id, voted_at

Vote                        ← WHAT was chosen
  id, voting_item_id, voting_option_id, submitted_at
```

---

## 9. User Interfaces

### 9.1 Admin Interface (desktop browser, localhost only)

Accessible only from `localhost` — enforced at the network level by Spring Security. Requires a password to log in (configured in `application.properties`).

| Screen | Purpose |
|---|---|
| Login | Single-password login; session cookie issued on success |
| Gathering list | View past and upcoming gatherings |
| Create gathering | Name, date, quorum threshold, voter list import |
| QR card generation | Generate and print voter cards (PDF) |
| Check-in monitor | Live voter list with check-in status; quorum progress bar |
| Session control | Open/close voting items, monitor live participation |
| Results view | Per-item results with participation breakdown |
| Report export | Download post-gathering summary |

**Real-time behavior:** All admin screens subscribe to WebSocket events. Check-in counts, quorum status, vote tallies (when enabled), and item status all update instantly without page refresh.

### 9.2 Voter Interface (phone browser)

| Screen | Purpose |
|---|---|
| Token entry (fallback) | Manual code entry if QR scan fails |
| Check-in confirmation | "You're checked in, [Name]. Waiting for session to begin." |
| Waiting screen | Displayed between voting items |
| Voting screen | Item text + options; submit button |
| Confirmation screen | "Your vote has been recorded." |
| Already voted screen | Shown on duplicate submission attempt |

### 9.3 Projector Display (fullscreen browser tab)

| State | Display |
|---|---|
| Check-in | Gathering name, live attendance count, quorum progress bar |
| Between items | Gathering name, neutral branding |
| Item open | Item title, body text, participation bar (% who have voted), **no live counts** |
| Item closed | Full results with counts and percentages; winner highlighted for Position votes |

---

## 10. Participation Reporting

Per voting item, the system tracks:

- **Total registered** — all voters on the list for this gathering
- **Checked in** — arrived and scanned their card
- **Voted** — submitted a vote for this item
- **Present but did not vote** — checked in but no submission
- **Absent** — registered but never checked in

Post-gathering report includes all of the above per item, plus aggregate gathering statistics. The report is exportable (PDF and/or CSV).

---

## 11. Integration with the Dashboard (Optional, Async)

The voting app and the Dashboard remain fully independent. Data can flow between them only when internet is available:

| Direction | When | Mechanism |
|---|---|---|
| Dashboard → Voting app | Before gathering | Admin exports voter list from Dashboard; imports into voting app (CSV or API call) |
| Voting app → Dashboard | After gathering | Admin exports results; uploads to Dashboard for permanent record |

Both integrations are optional. The voting app functions entirely without them.

---

## 12. Open Questions

~~All open questions have been resolved. See decisions below.~~

### Resolved Decisions

| # | Question | Decision |
|---|---|---|
| 1 | Quorum re-evaluation | Continuous — new items blocked if quorum is lost mid-session |
| 2 | Resolution approval threshold | Configurable per resolution: threshold % + denominator (votes cast OR members present) |
| 3 | Voter eligibility per item | All registered voters eligible for all items |
| 4 | Tie-breaking in Position voting | System flags tie; admin manually resolves (re-vote or declaration) |
| 5 | Session recovery after crash | Full recovery — H2 file persistence survives restart automatically |
| 6 | UI language | Spanish only |
| 7 | QR card printing | App generates print-ready PDFs directly |

---

## 14. Security Model

### Admin Authentication

- A single admin password is configured in `application.properties` (`admin.password`), overridable via environment variable at launch
- Admin logs in at `/admin/login` → receives an HTTP session cookie
- All admin API endpoints (`/api/admin/**`) require both:
  1. A valid session cookie
  2. The request originating from `127.0.0.1` or `::1` (localhost)
- The localhost check is enforced by Spring Security — even a valid session cookie is rejected if the request did not come from the local machine

### Route Access Matrix

| Route prefix | Accessible from | Auth required |
|---|---|---|
| `/api/admin/**` | localhost only | ✅ Session cookie |
| `/api/vote/**` | Entire local network | ❌ (voter token in URL) |
| `/projector/**` | Entire local network | ❌ (read-only) |
| `/h2-console` | localhost only | ✅ (Spring Boot default) |

### Real-time (WebSocket)

- STOMP over WebSocket (`/ws` endpoint)
- Admin and projector views subscribe to gathering-scoped topics (e.g., `/topic/gathering/{id}`)
- Server pushes events on: voter check-in, item opened/closed, vote received (count only — no identity)
- WebSocket connections from voter phones are **not** used — voters use plain HTTP for voting

---

## 15. Development Roadmap

### Phase 1 — Core Voting (MVP)
- [x] Data model (entities + repositories)
- [x] Service layer with full business logic
- [x] REST API controllers
- [x] 97 tests passing
- [ ] Spring Security: admin password + localhost restriction
- [ ] WebSocket: STOMP event broadcasting
- [ ] QR token PDF generation
- [ ] React frontend: admin UI (desktop)
- [ ] React frontend: voter UI (mobile)
- [ ] React frontend: projector display (fullscreen)

### Phase 2 — Reporting & Polish
- [ ] Post-gathering participation report (PDF/CSV export)
- [ ] Admin results history
- [ ] Improved projector display theming

### Phase 3 — Dashboard Integration (Optional)
- [ ] Voter list import from Dashboard API
- [ ] Results export to Dashboard API
- [ ] Shared voter registry (if needed)
