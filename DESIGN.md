# ShramShield | Product design and frontend guide

**Team Menix · Winter Hacks 2026 · 19 December 2026**  
**Design owner** Damini Talaviya · **API and identity handoff** Mensi Borad and Damini Talaviya  
**Status** Implementation specification. Screens, routes and tests described here are planned.

[Visual system](#2-visual-system) · [Screen index](#3-navigation-and-screen-index) · [Worker home](#6-worker-home) · [Corrections](#8-before-and-after-a-correction) · [Components](#12-component-library) · [Wireframes](#17-wireframes-and-flows) · [Release checklist](#18-implementation-and-verification)

## 1. Design objective

A construction worker looking at a small phone should be able to say **which days were affected, what pay was lost, how much help was received and what to do next**. A coordinator must be able to trace every amount to the same evidence before changing a case.

[PRD.md](PRD.md) governs product rules, permissions, scope and acceptance. This document governs interface structure, visual tokens, content, interaction and frontend handoff. When a financial or permission rule changes, review its screen, error path and acceptance test together.

### Starting point

- At `develop` commit `9f885b4`, the working tree includes PRD revision 1.0. `frontend/` is empty. No package manifest, installed frontend dependencies, screens or components are present. The [README](README.md) describes the intended product.
- [SystemController](backend/src/main/java/com/menix/backend/controller/SystemController.java#L9-L22) declares `GET /api/v1/system/status`. [Application configuration](backend/src/main/resources/application.yaml#L5-L15) specifies port 8081 and Actuator health and info. Neither describes a worker’s eligibility, connectivity to DynamoDB or the freshness of a case.
- The controller reports `1.0.0` and [Maven](backend/pom.xml#L16-L18) declares `0.0.1-SNAPSHOT`. The PRD records a stale JAR. Pass ENG-001 before implementation. All business endpoints below refer to the [proposed shared contract](PRD.md#eng-002--p0--shared-api-contract) in PRD section 5. No live integration is assumed.

### Design decisions and questions to test

| User need or hypothesis | Design response | Task to observe with synthetic data |
|---|---|---|
| Limited familiarity with digital forms | One next action, familiar verbs, persistent labels and review before submission | Ask someone to find the unpaid dates and request help without prompting. |
| Uncertainty over what was received | Use a wage statement with aligned amounts and a separate receipt line | Ask “How much has Ramesh received?” immediately after acceptance and after the receipt. |
| Intermittent data connection | Keep the tracking path visible, avoid automatic resubmission with a new key | Interrupt the response. Watch whether the person can find the same request again. |
| A change in income can look like lost support | Keep the old and new figures together and name the changed dates | Ask “Why did the gap fall by ₹1,600? Did the support change?” |
| Shared phones and sensitive information | Obscure expired sessions, offer visible sign-out and clear private views on user change | Switch accounts and use browser Back. No prior worker details should appear. |

These are design hypotheses and proposed tasks. There are no interview findings or usability results. Use the worker’s language, avoid leading explanations, ask permission before observation and record task outcomes without identifiers.

**Visual principle.** Use a single readable statement, like a work register, with ruled rows, strong headings and generous space around the next action. Reserve colour for meaning. Skip decorative statistics, repeated floating cards, gradients, glass effects, testimonials, ornamental charts and automatic animation. Never render a button with no available outcome. Mark all synthetic surfaces **Demo data**, including receipts and video frames.

## 2. Visual system

### Colour roles and measured pairs

Use opaque sRGB colours. Ratios below compare each foreground with `surface` white **#FFFFFF** and `canvas` **#F8FAFC**. They use WCAG relative luminance, with the lighter luminance plus 0.05 divided by the darker plus 0.05. Display rounds to two decimals. Compare unrounded results with thresholds.

| Semantic token | Hex | On white | On canvas | Use |
|---|---|---:|---:|---|
| `brand` | #123047 | 13.64 | 13.04 | Navy wordmark, main buttons, headings and focus |
| `accent` | #087F78 | 4.86 | 4.65 | Teal selected indicator and underlined links on light surfaces |
| `accent-strong` | #066862 | 6.64 | 6.34 | Small inline actions, hover and secondary button text |
| `ink` | #0F172A | 17.85 | 17.06 | Body copy, amounts and pressed primary fill |
| `muted` | #475569 | 7.58 | 7.24 | Dates, supporting text and field hints |
| `success` | #15803D | 5.02 | 4.79 | Verified receipt or saved change with check icon and text |
| `warning` | #B45309 | 5.02 | 4.80 | Evidence missing, uncertain submission or stale version |
| `error` | #B91C1C | 6.47 | 6.18 | Error text, invalid outline and destructive confirmation |
| `control` | #64748B | 4.76 | 4.55 | Essential control boundaries and informative icons |
| `divider` | #E2E8F0 | 1.23 | 1.18 | Decorative rules and inactive fill only |

- Keep the proposed palette. White on navy is 13.64:1. White on strong teal is 6.64:1. Use navy for primary buttons, strong teal on hover and ink when pressed. Secondary actions use a white fill, strong teal label and matching outline. Current navigation uses navy text, a teal marker and a visible label.
- **Avoid teal on navy** at 2.80:1. On a navy header use white text, icons and current-item underline. Never place text directly on photography. Keep status text on a light surface with an icon and a word. Give a decline a neutral label and a decision reason. Reserve red for errors.
- Disabled controls use muted text on divider fill (6.15:1), no shadow and a visible explanation of what is needed. Do not dim the entire control with opacity. Hide forbidden operations. Keep a pending action labelled, guarded against repeat activation and discoverable by keyboard.
- Use a 3 px solid navy focus outline with 2 px white separation on light pages. Invert to a white outline with navy separation on dark areas. Do not clip at container edges or hide focus behind headers, keyboards or navigation. Preserve system focus colours in forced-colour mode.

Target [WCAG 2.2 AA](https://www.w3.org/TR/WCAG22/), including [text contrast](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) of 4.5:1 for normal text and 3:1 for large text, and [3:1 for essential non-text cues](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html). The ratios verify specified flat pairs only. Rendered states, font substitution and complete journeys still need testing.

### Typography

Prefer Inter with system sans-serif fallback for Latin, Noto Sans Devanagari for Hindi and Noto Sans Gujarati for future Gujarati. Load only the active script and needed weights. Let fallback text render immediately. Use rem equivalents of the following CSS pixel sizes with the user’s default root size. Use sentence case and no tracking on Indic scripts.

| Token | Mobile size / line | Desktop size / line | Weight and purpose |
|---|---|---|---|
| `display` | 32 / 40 | 44 / 52 | 700, landing headline only |
| `title` | 24 / 32 | 32 / 40 | 700, single page H1 |
| `section` | 20 / 28 | 24 / 32 | 600, H2 |
| `subhead` | 18 / 26 | 18 / 26 | 600, H3 and disclosure groups |
| `balance` | 28 / 36 | 36 / 44 | 700, remaining gap |
| `amount` | 20 / 28 | 24 / 32 | 600, estimated and confirmed rows |
| `body` | 16 / 24 | 16 / 24 | 400, instructions and field values |
| `action` | 16 / 24 | 16 / 24 | 600, labels, buttons and navigation |
| `meta` | 14 / 20 | 14 / 20 | 500, supplementary dates and references only |

Use logical heading order even where the visual size changes. Use tabular digits and right-aligned amounts. Never shrink an amount to fit. Wrap its label or move the whole amount to a separate line. Keep at least 1.5 line height for Hindi body copy and allow taller headings and controls for vowel marks.

### Geometry and Tailwind conventions

| Family | Rule |
|---|---|
| Spacing | 8 px base. `1` = 4 px for optical gaps, `2` = 8 px icon gap, `3` = 12 px compact padding, `4` = 16 px mobile gutter, `6` = 24 px group gap, `8` = 32 px section gap, `12` = 48 px page separation. |
| Corners and layers | 4 px status labels, 8 px fields and buttons, 12 px statement and dialog. Flat pages use rules. Only dialogs and menus use a shadow of 0 8px 24px navy at 12% opacity. |
| Controls | Buttons and fields minimum 48 px high, 16 px horizontal padding, 8 px between actions. Compact controls minimum 44 × 44 px. Textareas start at three visible lines. Touch targets include checkbox labels and disclosure rows. |
| Icons | Lucide React strokes at 2 px. 16 px inline, 20 px with an action, 24 px navigation or alert. Hide decorative icons from assistive technology. Label every icon-only control. |
| Layout | Mobile first. Base below 768, `md` 768, `lg` 1024, `xl` 1280. Use an extra 640 px layout only if the content fits. Maximum workspace 1200 px, worker reading column 720 px, authentication form 440 px. |
| Tailwind | Map semantic colours, spacing and text roles once in the future theme. Prefer `bg-surface`, `text-ink`, `gap-4`, `px-4`, `md:px-6` and `lg:px-8`. Keep variant class lists explicit and static. Avoid duplicated hex values, arbitrary one-off sizes and dynamically built status classes. |

## 3. Navigation and screen index

The following 19 screen specifications use proposed client routes. States, confirmation steps and expandable sections reuse their parent screen. L01, W01–W07, N01–N04 and the access guards form the core. A01–A05 describe account states, with hosted steps conditional on Cognito configuration. C01 and D01 are later workspaces. Permission checks belong to the server on each request. Show only destinations available to the current role and rollout stage.

| ID | Page and route | Audience and main task |
|---|---|---|
| L01 | Welcome `/` | Public. Learn how assistance works or enter the worker flow. |
| A01 | Sign in `/sign-in` | All roles. Authenticate and resume the permitted destination. |
| A02 | Register `/register` | Worker account only, when registration is enabled. |
| A03 | Recover account `/recover` | Start recovery and verify a code through the configured provider. |
| A04 | Session expired `/session-expired` | Reauthenticate without displaying private content. |
| A05 | Access unavailable `/access` | Return safely to an allowed page. |
| W01 | Profile and onboarding `/worker/profile` | Confirm the roster or edit allowed preferences. |
| W02 | Home `/worker` | Understand income and decide the next step. |
| W03 | My shifts `/worker/shifts` | Inspect a shift, restriction or exclusion. |
| W04 | Request support `/worker/request/new` | Select programme, review and confirm once. |
| W05 | My request `/worker/request` | Resolve the current case, track it and respond when permitted. |
| W06 | Report a mistake `/worker/request/correction` | Select disputed records and submit one correction. |
| W07 | Compare revisions `/worker/request/history` | Read what changed and why. |
| N01 | Assigned cases `/review` | Coordinator. Find assigned work. |
| N02 | Case detail `/review/:caseId` | Inspect evidence and take a permitted action. |
| N03 | Record receipt `/review/:caseId/support` | Verify receipt details and record support. |
| N04 | Review correction `/review/:caseId/correction/:correctionId` | Verify the proposed changes and inspect the comparison. |
| C01 | My sites `/contractor/sites` | Contractor. Verify roster and pay evidence. P2 workspace. |
| D01 | Administration `/admin` | Administrator. Maintain reference data and inspect aggregate quality. P2 workspace. |

### Role-specific navigation

| Role | Phone | Desktop | Boundary |
|---|---|---|---|
| Worker | Four labelled destinations in order **Home · My shifts · My request · Profile**. Back returns from details to the originating row. | Same order in a horizontal header. Read the statement beside the case summary when space permits. | Own profile, shifts, case and corrections only. No wage certification, support recording or decisions. |
| Coordinator | Start at **Assigned cases**. Open **Case detail** as a full page. Back restores filters, cursor and focus. | Queue and detail side by side when both fit. Keep the selected row visible. | Assigned organisation and cases only. No editing contractor evidence, publishing orders or deciding an unassigned case. |
| Contractor | **My sites** → site → roster → shift evidence. Evidence requests sit within the selected site. | Site list beside roster, shift editor on demand. | Assigned sites only. May supply verification evidence. No welfare decisions, financial support records or approval of corrections. |
| Administrator | Labelled menu for **Restrictions**, **Sites**, **Verification**, **Assignments**, **Impact**, **Audit**. | Same destinations in a left sidebar. Active item and scope stay visible. | Verified references, authorised bindings and redacted aggregates only. No routine personal finances, case decisions, history deletion or self-elevation. |

Use one shell with a skip link, wordmark, language switch, account and visible sign-out. Indicate the current page in text and with `aria-current`. Worker bottom navigation respects safe areas and reserves its own height. If labels wrap at zoom, move the links into a labelled in-flow menu. Do not show a role carousel. Resolve the authenticated role before painting private pages.

## 4. Landing page

**L01 · One short introduction.** Use the ShramShield wordmark in deep navy with a simple teal shield outline. No seals or government emblems. Header contains language and **Sign in**. Use this headline.

> When work stops, support shouldn't.

“Check income lost when pollution restrictions interrupt construction work. Ask for help and track your request.”

Use **Get started as a worker** as the main action. Route existing authenticated workers to W01 or W02. Otherwise open account access with a sign-in option. Use **Sign in with a demo account** in place of registration when only prepared accounts are enabled. The supporting line is **Check your shifts → See your estimate → Track your request**.

- Keep help, language and entry visible without scrolling past imagery. **How to get help** expands a plain-text guide to reviewing dates, checking pay with the assigned contractor and following the request timeline. Do not publish a fictional helpline or support link.
- **Privacy and limits** explains demo identities, who can see records, sign-out on shared devices and “This demonstration estimates lost pay. It does not guarantee support or transfer money.” No implied affiliation, verified partnerships or invented outcomes.
- At wide widths reserve at most 40% for one licensed, consented image of Indian construction workers reviewing a shift list together in appropriate protective gear. Show agency and everyday work, avoid exploitative distress imagery. Use accurate alt text for informative content. Omit an unavailable image and skip its download on slow connections. Never delay entry for a photo.

## 5. Authentication and onboarding

Follow SEC-001 and SEC-002. The following are interaction requirements for Amazon Cognito access. Provider-managed pages may supply these steps. Verify the actual pool settings, available languages and return paths before public release. Do not duplicate credential handling in a second form.

| Screen | Order of interaction | Recovery and safeguards |
|---|---|---|
| A01 | Language, configured identifier, password with labelled reveal, **Sign in**, **Forgot password?**, enabled worker registration. Show the required verification step, including hosted administrator MFA. | Support autofill, password managers, paste and a single code field. Give a neutral failure message and a retry. Never ask the person to select a privilege level. |
| A02 | State **Create a worker account**. Collect the minimum configured sign-in identifier and required authentication factors. Explain confirmation, verify through Cognito and continue to W01. | No contractor, NGO or administrator choice. If self-registration is off, replace it with the available sign-in instructions. Use only provisioned synthetic accounts in the demo. |
| A03 | Ask for the configured identifier, show a neutral acknowledgement, enter the recovery code and reset credentials. Return to sign-in after confirmation. | Allow a new code when permitted. On expiry explain how to restart. If self-service is unavailable, show the verified administrator contact route if configured, otherwise return to sign-in with instructions to ask the account organiser. Do not reveal whether an account exists. |
| A04 | Hide the private view immediately. “Your session ended. Sign in again to continue.” Show **Sign in again**. | After successful sign-in, reload the authorised record before restoring the task. Never silently replay a write. Clear sensitive drafts, cached records and cross-account state. |
| A05 | “This page is unavailable to this account.” Offer **Go to my home** or **Sign in with another account**. | Same presentation for unknown and inaccessible IDs. Do not echo names, case references or permission internals. |

Use the [Cognito recovery configuration](https://docs.aws.amazon.com/cognito/latest/developerguide/managing-users-passwords.html) to determine which recovery actions exist. A test-only identity may be established by the server on loopback in isolation. All protected public routes require Cognito, HTTPS, validated access and server scope checks. No public demo bypass.

### W01 · Confirm your work details

Use three short groups with visible progress and a Back action. Preserve safe input when returning to a step.

1. **About you.** Synthetic display name (Ramesh), preferred language, occupation (excavation worker), optional skills. “Use your demo name.” Never request real identity numbers, bank details, photos or uploaded evidence.
2. **Your work.** Select an assigned site, confirm activity and dates, daily wage in rupees (800), hours (08:00–16:00 IST) and any scheduled breaks. Show read-only employer or contractor context only if needed to distinguish assignments. Validate a positive wage, valid dates and end after start. Flag conflicting shifts or missing wage allocation. Never multiply a daily wage across several shifts.
3. **Check and save.** Show the name, language, site, dates, hours and formatted wage with **Change** links to the relevant group. **Save profile** leads to W02 once confirmed. If the profile already exists, load it. Later edits are limited to preferences and skills. For verified roster errors, explain the contractor route before a case or open W06 for an existing case.

## 6. Worker home

**W02 · Ramesh · Demo data · 1–15 Dec 2026 IST.** Design the first phone view around the period, reason, amounts and next step. Target visibility of those five lines of information and the primary action at 360 × 640 at default text size. Allow scrolling as text grows. Never hide a financial label to meet a height target.

1. **Context.** Name, worksite, selected programme and period. Show “Last updated” using the server snapshot time in IST. State whether a restriction applies now only when current scope and time are verified. For the historic fixture use “Excavation was restricted at Site A, 1–15 Dec” with **See orders**. These orders have ended. Never infer present suspension or a general all-clear from the selected period.
2. **Statement.** White background, left-aligned labels, right-aligned tabular rupees, one rule before the largest amount. Show “15 unpaid shifts × ₹800 = ₹12,000”. Use **Estimated income loss**, **Confirmed assistance received** and **Remaining gap**. Explain “The part of your lost pay still uncovered.” The gap is neither a debt nor a promised award.
3. **Next action.** If an active programme, positive verified loss and permission are confirmed with no existing case, show **Request support**. If a case exists, show the status, ID and **Track request**. If confirmation is uncertain, show **Check request status** instead. If eligibility cannot be established, state the missing evidence and **View shifts**. Never render both create and track for the same period.
4. **Evidence.** Affected, verified unpaid, paid, excluded and pending counts lead to filtered W03 lists. Categories may overlap. No sum of overlapping counts. Show **Report a mistake** for an existing case and **How to check a shift** before creation.
5. **History.** Preview the latest confirmed timeline event with date, explanation, next actor and correction link. W05 shows the full history. On desktop keep the statement in the main column and the current case and recent activity in the side column.

| Server checkpoint | Estimated income loss | Confirmed assistance received | Remaining gap | Main action |
|---|---:|---:|---:|---|
| Verified estimate, no case | ₹12,000 | ₹0 | ₹12,000 | Request support |
| Accepted, awaiting receipt | ₹12,000 | ₹0 | ₹12,000 | Track request |
| Receipt recorded | ₹12,000 | ₹5,000 | ₹7,000 | Track request |
| Correction verified | ₹10,400 | ₹5,000 | ₹5,400 | View changes |

**Guardrail.** Only show ₹0 when confirmed by the server. Never combine a new estimate with an older receipt total. If a refresh fails, label the time of the last complete view and withhold new writes while the authoritative version is unavailable.

## 7. Income loss explanation

**W03 · My shifts.** Show period, calculation revision, included loss and a one-sentence explanation before filters. Start with all dates in order, including exclusions. Offer filters for affected, unpaid, paid, excluded, pending and disputed shifts. Return to the same filter and row after viewing details.

On phones, each disclosure summary reads “8 Dec · Unpaid · ₹800 loss” with a labelled expand button. On wide screens show date, scheduled and cancelled hours, expected and received pay, estimated loss and verification in a real table. Put long explanations and sources in an expandable row on both layouts.

### One expanded record

| Label | S08 example and rule |
|---|---|
| Date and site | 8 Dec 2026 · Site A · Excavation. Include the site category and applicable zone in source details. |
| Scheduled / cancelled | 08:00–16:00 IST · 8 working hours · 8 cancelled. Separate breaks and eligible cancelled time when different. |
| Expected / received wages | ₹800 expected for the shift, ₹0 wages received. Label pay for work performed separately from pay retained during cancellation. |
| Estimated loss | ₹800. “Your whole shift was cancelled and unpaid.” |
| Restriction references | SIM-A v1 and SIM-B v1. “Two orders covered these hours. The hours count once.” Show source, authority, applicable interval, activity, version and exemption result. Use labelled demo references. |
| Verification and inclusion | Verified roster and pay · Included once. Show evidence revision and reason, then **Report a mistake** when available. |

**Explain the decision.** SIM-A runs from 1 Dec 00:00 to 11 Dec 00:00 IST, SIM-B from 8 Dec 00:00 to 16 Dec 00:00 IST. End times are exclusive. The three shared dates give 10 + 8 − 3 = 15 unique working days. The server evaluates amendments and withdrawals by effective interval. Show the version used at the time, the new version and recalculation reason when changed. AQI alone never determines classification.

| Evidence | Readable outcome |
|---|---|
| Full unpaid cancellation | “8 hours cancelled. ₹800 of expected pay was lost.” |
| Partial cancellation | “4 of 8 hours cancelled. ₹400 expected for those hours. ₹100 paid for them. Estimated loss ₹300.” Show the separate ₹400 of worked wages and total ₹500 received. Do not subtract worked pay again. |
| Fully paid cancellation | “Affected, fully paid. ₹800 received. ₹0 loss.” Keep the affected date visible. |
| Regular holiday or unrelated absence | “Excluded” with its specific reason. No wage loss counted. |
| Unaffected | State which zone, activity, category or time did not match. No deduction. |
| Exempt | “Work at Site B was exempt under both orders.” Display the two supporting clauses to the authorised site viewer. Never insert Site B in Ramesh’s roster. |
| Pending evidence | “Waiting for the contractor to confirm pay.” Show the actual verifier and needed fact. Use “Pending” for the amount. Exclude unresolved inputs from the verified sum. |
| Existing verified shift disputed | “Correction requested. Showing the last verified amount.” Keep it until a decision, distinct from an unverified new shift. |

Display the server’s integer-paise result and calculation method. For fixed rates explain eligible minutes divided by scheduled working minutes, rounded once per shift to the nearest paise, half up. Show verified interval amounts for irregular pay. No user-facing chart or client-generated entitlement calculation is necessary.

## 8. Before and after a correction

**W06 → N04 → W07 · Keep one case throughout.** Open W06 from the shift or request. Preselect the initiating date, let the worker select S14 and S15 together, choose attendance, wages or payment, enter the proposed values and explain why (maximum 500 characters). Show the original evidence beside each proposed change. Review dates and reason before **Send correction**. Use fixture evidence references only.

- **Pending.** Show the report time, disputed dates and “Your previous figures stay in place while the change is checked.” Prevent a repeat submission for the same pending edit. Allow tracking without reopening the form.
- **Reviewer.** N04 shows original, proposed and attested values. Require an assigned reviewer other than the reporter, an evidence reference and a decision reason. **Verify correction** or **Reject correction** requires explicit confirmation. A stale case or evidence version requires a reload.
- **Rejected.** Keep the old totals, outcome timestamp and explanation. Offer **View evidence** and the next action allowed by the server.
- **Verified.** Refresh the complete snapshot after the atomic commit. Announce the new gap once and focus the comparison heading. Rejection, replay, failure and a pending proposal must never create an extra calculation revision.

### W07 · What changed?

Put the persistent case ID, period and recalculation time above a single comparison. Use the actual server ID. `SS-7K4M` and the times in the sketches are illustrative. A deep link must reload the selected programme and period within the signed-in worker’s scope before showing history. Show original and current calculation revision numbers, changed dates, reason, verifying role, relevant evidence versions and the unchanged receipt.

| Measure | Before | After |
|---|---:|---:|
| Affected shifts | 15 | 15 |
| Unpaid shifts | 15 | 13 |
| Estimated income loss | ₹12,000 | ₹10,400 |
| Confirmed assistance received | ₹5,000 | ₹5,000 |
| Remaining gap | ₹7,000 | ₹5,400 |

> Your shifts on 14 and 15 December were confirmed as paid. Two shifts at ₹800 each reduce your estimated loss by ₹1,600. Your ₹5,000 support stays the same. The remaining gap is now ₹5,400.

On desktop align columns under **Before** and **After** and use a written “Unchanged” annotation for the receipt. On mobile keep both figures on one row below each label, or stack with repeated column labels at high zoom. Avoid sliders, strikes through old amounts or reliance on red and green. Make the dates and ₹1,600 explanation visible before history. Offer **View changed shifts**, **Earlier calculations** and **Back to my request**. Earlier entries are read-only.

The gap is the greater of zero and verified loss less confirmed receipts. If support exceeds revised loss, show ₹0 gap and route the excess for reconciliation. Never imply repayment or change the case status. For the recording, move from the pending row to the verified comparison with the case ID still visible. Avoid animated counting.

## 9. Assistance requests and tracking

### W04 · Select, review and confirm

1. **Choose support.** Present only available programmes and support periods returned by the authorised source. For the fixture preselect `DEMO-WINTER` and `DEMO-DEC-01-15` with a readable name and 1–15 Dec 2026. Explain any ineligible or unavailable option. Look up the existing case for this selection before enabling a new request.
2. **Review request.** Show the worker alias, worksite, selected programme, period, evidence summary, pending exclusions and ₹12,000 estimated loss. Explain “This is an estimate. A coordinator will review your request. Assistance is not guaranteed.” No bank fields, editable entitlement or duplicated wage entry.
3. **Confirm.** Use a focused confirmation step with **Send request** and **Go back**. Change no data until the person confirms. Guard against repeated activation immediately. Display “Sending your request…” with an accessible status message and the selection still visible.
4. **Resolve.** A confirmed creation opens a receipt view with **Request submitted**, tracking ID, time, next step and **Track request**. Allow selecting the ID as text. Only offer Copy when supported, with a success or manual selection fallback. Browser Back returns to the resolved case, never an active confirmation form.

| Result | Presentation |
|---|---|
| Known case before submission | Replace the form with “You already have a request for this period.” Show the ID and **View existing request**. Include closed cases. |
| New creation (`201`) | Announce submission once. Resolve to W05. |
| Retry or duplicate (`200`) | “We found your request.” Show the original ID and latest authorised status. No second success, timeline entry or celebratory toast. |
| Response missing | “We’re checking whether your request was saved.” Show **Check status**. Keep the original intent locked. Apply the recovery flow in section 17. |
| Changed payload or stale calculation (`409`) | Show the relevant conflict. Reconcile the prior operation before reviewing new values. Require a fresh explicit confirmation for a genuinely changed intent. |

### W05 · My request

Lead with tracking ID, programme, period, plain-language current status, last confirmed time and who acts next. The current action precedes an ordered timeline with timestamp, role, safe reason and linked corrections or receipts. Show only actual events in chronological order. Keep **Accepted** and **Support recorded** separate. At acceptance say “Your request was accepted. No payment has been confirmed.” Expand verified receipts to show date, provider and amount within permission scope.

Use the existing case for **Respond**, **Request appeal** or **Report a mistake**. A response must address the outstanding question. An appeal needs a reason and an independent reviewer. Corrections address evidence, not appeal outcomes. P1 actions appear only after their endpoints and permissions are available. A closed case stays readable. A permitted evidence correction never reopens a decision.

## 10. Coordinator review

### N01 · Assigned cases

Default to pending assigned work. Use compact, functional filters for **Needs review**, **Missing information**, **Corrections**, **Accepted**, **Declined**, **Support recorded** and **All assigned**, when enabled. Show scoped counts alongside filter names. Pending corrections can overlap status groups. Provide a status selector, period selector, exact case ID search, **Clear filters** and cursor-based pagination. Never search across organisations or expose hidden count differences.

The desktop queue shows tracking ID, alias, programme, period, status, verification gaps and last change. Prioritise the oldest waiting action when supported by the contract. Mobile uses a labelled list with the next task on each row. Select a row to inspect. **Opening a case does not start review.** No bulk approvals.

### N02 · Evidence and decisions

Keep the case ID, status, version, calculation revision, assignment and last change above the evidence. Show the same statement, expandable shifts and order reasons as W03. Then show missing facts, confirmed receipts, decision history and corrections. Include one main next action from server-permitted actions. Separate a negative decision from the primary action and require review of its reason. A reviewer must never infer a payment from acceptance.

| From | To | Action and responsibility | Phase |
|---|---|---|---|
| No case | SUBMITTED | Worker confirms W04 once | P0 |
| SUBMITTED | UNDER_REVIEW | Assigned coordinator selects **Start review** | P0 |
| UNDER_REVIEW | ACCEPTED | **Accept request** with a reason against the current evidence | P0 |
| ACCEPTED | SUPPORT_RECORDED | **Record confirmed assistance** in N03 with a verified receipt | P0 |
| UNDER_REVIEW | NEEDS_INFORMATION | **Request information** with a question and next step | P1 |
| NEEDS_INFORMATION | RESUBMITTED | Worker selects **Send information** in W05 | P1 |
| RESUBMITTED | UNDER_REVIEW | Assigned coordinator selects **Resume review** | P1 |
| UNDER_REVIEW | DECLINED | **Decline request** with reason and appeal guidance | P1 |
| DECLINED | APPEAL_REQUESTED | Worker selects **Request appeal** with reason | P1 |
| APPEAL_REQUESTED | UNDER_REVIEW | Newly assigned independent coordinator starts appeal review | P1 |
| SUPPORT_RECORDED | CLOSED | **Close case** after reconciliation and no pending dispute | P1 |
| DECLINED | CLOSED | **Close case** only after the worker explicitly chooses to end review | P1 |

**N03 · Confirmed support.** Enter provider, unique provider reference, positive amount, receipt date and evidence reference. Show the authenticated verifier and the case being credited. Confirm the amount and reason before saving. Reject offers, pledges and duplicate receipt references. Flag amounts above the remaining gap for reconciliation. Later distinct receipts append to an open supported case without changing its state. **Record** never sends money.

**N04 · Corrections.** Use the evidence review in section 8. On every committed action refresh the affected queue count, current version, timeline and totals from the same snapshot. Never append a financial result optimistically.

**Version conflict.** Present an inline warning above actions and focus it. “Another reviewer updated this case. Reload the latest details before deciding.” Keep the unsent explanation in memory for the same authorised reviewer. Prevent Save. **Reload case** shows what changed, rechecks permissions and requires a new confirmation. Discard the draft if assignment or identity changed. Never automatically retry a stale decision.

## 11. Future workspaces

**C01 · Contractor · P2.** Choose an assigned worksite and date. Inspect roster, scheduled hours and attendance. A shift editor records cancellation intervals, reason, expected wage and amounts retained for cancelled hours. Verify dates and overlapping assignments before **Confirm evidence**. A correction request opens the attestation beside the disputed fields. The contractor supplies evidence to the coordinator and cannot approve a correction. P0 uses prepared attestations and a scoped site-impact response for the exempt-site demonstration.

**D01 · Administrator · P2.** Maintain sites, zones, work categories and assignments. An order editor collects authority, source, version, effective start and end in IST, duration, affected activities, geographic scope and exempt categories. Preview impacted sites and unresolved evidence before publishing a reasoned amendment. Show distinct worker counts separately from shift counts, with period and zone filters, verification queue and redacted audit history. No raw financial drill-down. Provide a labelled table alongside any meaningful future trend chart. Do not build a map for the demo.

## 12. Component library

These 25 contracts describe behaviour. Shared pieces can live together until their screens need separate modules. Compose native elements first. Build shared pieces as their screens need them. The source column names the owner of the data. Components receive validated display models and callbacks rather than fetching independently. All controls inherit the focus, target size, translation, disabled and pending rules in sections 2 and 13.

### Controls and feedback

| Component and purpose | Required properties | Variants and states | Accessible behaviour | Phone → wide | Source |
|---|---|---|---|---|---|
| Button · trigger action | label, intent, type, onActivate | primary, outline, text, danger. Rest, focus, busy, disabled | Native button, specific verb, block repeat activation, explain disabled reason | Full-width main action → intrinsic width | Screen permissions and write state |
| Input · edit text or money | id, label, value, kind, onChange | text, decimal, search, multiline. Empty, invalid, read-only | Linked hint and error, input mode, explicit units, paste supported | One column → pair related fields | Draft and server errors |
| Select · choose a value | id, label, options, value, onChange | Single choice, loading, no choices, invalid | Native select, stable IDs and visible label. Never submit on selection | Full width → bounded filter | Authorised options or local filters |
| Modal · contain a short task | title, open, content, onClose | Standard, expanded, closing | Named dialog, move focus inside, contain Tab, Escape closes, restore opener. Closing never reverses a sent request | Inset full-height if needed → centred up to 480 px | Local task state |
| ConfirmDialog · verify a write | title, summary, confirmLabel, onConfirm, onCancel | Standard or consequential, pending, conflict | Uses Modal. Summarise amount and case. Start on safe choice for consequential actions. No automatic confirmation | Stacked controls → action row | Current snapshot and draft |
| Alert · explain an outcome | tone, title, message, action when recoverable | Information, warning, error, success. Persistent or resolved | Text plus icon. Assertive only for urgent failures. Link to remedy | In flow → aligned action | Normalised outcome |
| Toast · acknowledge a small action | message, onDismiss | Copied or preference saved, visible, dismissed | Polite status, no focus theft, dismissible. Never sole evidence of a write | Clear of bottom nav → page edge | Local noncritical acknowledgement |
| StatusBadge · name a state | label, tone | Neutral, pending, verified, disputed, unavailable | Visible words, decorative icon, no colour-only meaning | Wrap → inline | Translated status mapping |
| LoadingSkeleton · reserve layout | regionLabel, layout | Statement, list, details, refreshing | Hide shapes, announce loading once on busy region. No shimmer | Follow target layout | Read state |
| EmptyState · explain absence | title, explanation, nextAction | No records, no matches, no loss | Heading with useful link or filter reset. Only after completed read | In flow → constrained text | Successful empty response |
| ErrorState · recover from failure | safeCode, message, nextAction | Inline, section, full page, retrying | Focus summary when blocking. No raw exception or secrets | Stack → inline action | API error mapping |

### Navigation and lists

| Component and purpose | Required properties | Variants and states | Accessible behaviour | Phone → wide | Source |
|---|---|---|---|---|---|
| Navigation · orient the user | destinations, current, accountActions | Public or role shell, resolved, signed out | Named landmark, skip link, current page. One active navigation tree | Delegate to mobile → header or rail | Router and verified identity |
| Sidebar · group workspace links | items, current, onNavigate | Expanded, selected, unavailable item omitted | Text links and group headings, no hover-only labels | Replaced by menu → persistent when useful | Role navigation model |
| MobileNavigation · switch tasks | items, current, onNavigate | Worker bar, labelled menu, open, closed | Target spacing, current page, Escape and return focus for menu | Safe-area bar or flow menu → removed | Same destinations as Navigation |
| LanguageSelector · change language | locales, active, onChange | Public, account, changing, failed | Names in native script, language attributes and confirmation. Retain focus | Visible short label → labelled select | i18next and profile |
| DataTable · inspect records | caption, columns, rows, rowKey | Queue, shifts, selection, expanded detail | Caption, scoped headers, real links and buttons. Avoid clickable-only rows | Labelled list → semantic table | Authorised page of data |
| Pagination · move through results | hasNext, hasPrevious, onNext, onPrevious | Cursor, loading, first, last | Named buttons, announce new results. No fabricated page count | Two controls → aligned with list footer | Server cursor and local back stack |

### Financial and access components

| Component and purpose | Required properties | Variants and states | Accessible behaviour | Phone → wide | Source |
|---|---|---|---|---|---|
| CurrencyDisplay · show INR | label, paise, locale, availability | Estimate, receipt, gap, unavailable | Currency announced once in context. Missing is distinct from zero | Break before amount → align digits | Server integer paise |
| IncomeSummary · explain the gap | snapshot, period, onBreakdown | Original, revised, last confirmed | Definition list, visible labels, explain arithmetic and timestamp | Ruled rows → statement beside next step | Impact or case snapshot |
| ShiftBreakdown · inspect evidence | shifts, revision, filters, onSelect | Included, excluded, pending, disputed, expanded | Dated disclosure with expanded state and labelled details | Disclosure list → table and details | Impact evidence |
| RestrictionBanner · explain scope | classification, reason, interval, sources | Affected, unaffected, exempt, pending. Current or historical | Status text, explicit times and named source links. Static content does not interrupt | Short reason then expand → inline sources | Evaluated order versions |
| AssistanceTimeline · follow a case | caseId, events, currentStatus, allowedActions | Condensed, complete, new, empty | Ordered events, semantic dates and current step. Announce new event once | Vertical → vertical beside statement | Authorised immutable case events |
| CorrectionComparison · explain a change | caseId, before, after, changes, reason, verifiedAt | Proposed, verified, historical. Rejected uses original and reason | Row and column labels, spoken delta, unchanged amount stated. Proposed values clearly flagged | Paired labels → three-column table | Revision history or labelled proposal |
| NetworkStatus · recover safely | operationState, lastConfirmedAt, onCheck | Offline, checking, uncertain, restored | Persistent polite message and keyboard action. No rapid announcements | Above action → inline banner | Axios outcome, status read and connection hint |
| ProtectedRoute · prevent private view flashes | sessionState, requiredScope, destination | Resolving, allowed, expired, denied | No protected DOM during checks. Focus the replacement heading and restore only a safe local route | Same guard at every width | Authenticated identity and server authorisation |

## 13. Responsive behaviour and accessibility

Use CSS pixels, fluid widths and content-driven wrapping. Breakpoints enhance layout only when controls fit. Preserve reading order between views. Use a single rendered version of a list at a time.

| Width | Page structure | Task-specific check |
|---|---|---|
| 360 px | 16 px gutters, 328 px usable, one column. No permanent side rail. | Full amounts fit, shift summaries expand and the next action is reachable with one thumb. |
| 390 px | 16 px gutters, 358 px usable. Maintain single-column focus. | Show before and after side by side under each metric if labels fit. |
| 768 px | 24 px gutters, 720 px usable. Wide worker statement. | Pair related form fields, allow a shift table if readable. Queue and detail remain sequential. |
| 1024 px | 32 px gutters, 960 px usable. Use an 8/4 worker split or 4/8 queue and detail with a 24 px gap. | Use a compact queue list beside detail. Collapse the split if either pane clips. |
| 1280 px | 32 px gutters, cap at 1200 px. Keep forms narrow. | PRD desktop test. Check long references, action ordering and clear headings. |
| 1440 px | Centre 1200 px, 120 px outside margins. | Use space for evidence and history. Do not widen prose beyond about 65 characters a line. |

### Interaction checklist

- Provide semantic header, navigation, main, form and heading structure. Route changes update the page title and move focus to the H1. Browser Back restores the prior row, scroll position and filters. Tab order follows the visible task. No action depends on drag, swipe, hover or a pointer.
- Use native labels, fieldsets and legends. Show required status in words. After an invalid submission focus a linked error summary for several errors or the invalid field for one. Connect the message with `aria-describedby` and set `aria-invalid`. Retain safe values and remove errors when corrected.
- Maintain visible focus, including under sticky elements and the soft keyboard. Test 200% text size, reflow to 320 CSS pixels, portrait and landscape, high contrast, keyboard only and screen reader navigation. Allow long IDs to wrap at any character without changing their copied value.
- Use `role=status` for background progress and successful updates. Reserve `role=alert` for immediate errors. Announce each change once. Provide accessible names for repeated actions such as “View 8 December shift”. Give table headers, units and text equivalents to charts, including the underlying values.
- Honour reduced motion. No shimmer, parallax, autoplay, number roll or animated route changes. No transition is needed for correctness. Optional feedback fades are at most 120 ms and disabled on reduced motion.
- Prioritise text and current data over media. Defer images, extra scripts and optional chart code. Avoid polling loops, background queues of financial actions and duplicate route fetches. On slow networks keep the last complete authorised snapshot in memory with its timestamp. Never store private records for offline viewing on shared phones.

Verify contrast again in the browser for every state, including focus, hover and forced colours. Test actual assistive technology and translated screens before making any conformance claim.

## 14. Languages, money and time

**English and हिन्दी are core. ગુજરાતી is a future option.** Select language on L01, A01, W01 and the account menu. Use native names and a visible label. Never represent a language with a national flag.

- Proposed i18next resources under `frontend/src/locales/en/` and `frontend/src/locales/hi/` with `common.json`, `auth.json`, `worker.json`, `review.json` and `errors.json`. Add `gu/` only after review. Use stable meaning-based keys, plural rules, translated status and reason codes and whole sentences with placeholders. Do not translate opaque IDs or alter evidence text.
- Current explicit choice wins, then the authenticated profile, then the saved device language, then a supported browser language, with English fallback. Persist only the language preference locally. Save worker preference through the permitted profile action. On sync failure keep the selection and offer retry. Update document language, title and accessible names in place without losing the case, form, key or keyboard focus.
- Reserve space for at least 40% longer labels in review fixtures. Wrap at words. Use taller rows before truncating. No clipped matras or ellipsised money. Verify both scripts with fluent readers. Missing translations must use readable fallback and be reported before release.
- Use Indian grouping in the selected Indian locale, with Latin digits for consistency in this demo. Format paise exactly as INR, for example 1,200,000 paise → ₹12,000, 80,050 paise → ₹800.50 and 12,345,600 paise → ₹1,23,456. Hide decimals for whole rupees. Accept rupee inputs with at most two decimal places and review the formatted amount before submission.
- Use `Asia/Kolkata` and visible IST. Prefer “14 Dec 2026, 16:30 IST” or “14 दिस॰ 2026, 16:30 IST”. Include the year for ranges, absolute timestamps for verification and an explicit end date for overnight shifts. The timestamp represents confirmed server data.

| English | हिन्दी |
|---|---|
| Sign in | साइन इन करें |
| Home | होम |
| My shifts | मेरी शिफ्टें |
| My request | मेरा अनुरोध |
| Profile | प्रोफ़ाइल |
| Estimated income loss | कमाई का अनुमानित नुकसान |
| Confirmed assistance received | मिली हुई सहायता (पुष्टि हो चुकी है) |
| Remaining gap | बाकी नुकसान |
| View calculation | हिसाब देखें |
| Request support | सहायता माँगें |
| Send request | अनुरोध भेजें |
| Track request | अनुरोध की स्थिति देखें |
| Report a mistake | गलती बताएँ |
| View changes | बदलाव देखें |
| Check status | स्थिति जाँचें |
| Try again | फिर कोशिश करें |
| Enter a daily wage above ₹0. | रोज़ की मज़दूरी ₹0 से ज़्यादा भरें। |
| We’re checking whether your request was saved. | हम जाँच रहे हैं कि आपका अनुरोध दर्ज हुआ या नहीं। |

Use these timeline labels whenever the corresponding transition is enabled.

| Server state | English | हिन्दी |
|---|---|---|
| `SUBMITTED` | Request submitted | अनुरोध दर्ज हुआ |
| `UNDER_REVIEW` | Under review | जाँच जारी है |
| `NEEDS_INFORMATION` | More information needed | और जानकारी चाहिए |
| `RESUBMITTED` | Information sent again | जानकारी फिर से भेजी गई |
| `ACCEPTED` | Accepted, receipt pending | अनुरोध स्वीकार हुआ, राशि मिलने की पुष्टि बाकी है |
| `DECLINED` | Request declined | अनुरोध अस्वीकार हुआ |
| `APPEAL_REQUESTED` | Appeal requested | अपील दर्ज हुई |
| `SUPPORT_RECORDED` | Support confirmed as received | सहायता मिलने की पुष्टि हुई |
| `CLOSED` | Case closed | मामला बंद हुआ |

Treat these as draft labels. Test whether a worker can distinguish **accepted** from **received** in each language without extra explanation.

## 15. Application states and recovery copy

Place a persistent status next to its affected section. Maintain context except when identity or permissions fail. The action in the last column is the next useful step. Restrict actions to the signed-in scope. Use the equivalent translated copy in Hindi.

| State | Visual and message | Action and behaviour |
|---|---|---|
| Loading | Static skeleton in the result area. “Loading your shifts…” | Keep Back available. On timeout stop loading and offer **Try again**. |
| Empty data | Plain explanation. “No shifts are listed for this period.” | **Change period** or **Check profile**. For queue filters use **Clear filters**. |
| No affected shifts | Neutral statement. “No verified shifts were affected in this period.” | **See shift details**. Do not solicit a request. |
| Pending verification | Amber clock and named fact. “Pay for 14 Dec still needs checking.” | **See what’s missing** and identify the verifier. No assumed zero. |
| Invalid information | Red field boundary and specific text. “Enter a daily wage above ₹0.” | **Go to wage** from the summary. Correct and review before retrying. |
| Duplicate request | Navy information strip with existing ID. “You already have a request for this period.” | **View existing request**. No second creation receipt. |
| Network failure on read | Amber connectivity icon. “You’re offline. Showing the last confirmed details.” If none exist, say “We couldn’t load your details.” | **Try again** when connected. Show timestamp only for real saved data. |
| Network failure on write | Persistent amber strip. “We’re checking whether your request was saved.” | **Check status**. Reconcile the same intent. Do not start another submission. |
| Server unavailable | Blocking section. “The service is temporarily unavailable.” | **Try again** for a read. For uncertain writes **Check status** first. Keep safe draft input. |
| Session expiry | Replace private layout with A04. “Your session ended.” | **Sign in again**. Recheck ownership and outcome. |
| Access denied | A05, no private breadcrumb. “This page is unavailable to this account.” | **Go to my home** or **Sign in with another account**. |
| Stale record conflict | Amber warning beside the suspended decision. “Another reviewer updated this case.” | **Reload case**, compare changes and explicitly reconfirm. |
| Successful correction | Check icon and comparison. “Two shifts were paid. Your remaining gap is ₹5,400.” | **View changes**. Show the same case and retained receipt. |
| Assistance recorded | Green check with date. “₹5,000 confirmed as received.” | **View receipt** or **Track request**. Only after server confirmation. |
| Missing configuration | Before protected rendering, show “This service isn’t set up on this device.” | **Reload**. If it persists, ask the organiser to check setup. Never request credentials or show configuration values. |

Map service errors to approved text. Show a safe correlation reference only when useful. Never print raw exceptions, stack traces, tokens, secret keys, AWS account details, submitted reasons or sensitive data in diagnostics.

## 16. Frontend implementation boundaries

Use React.js with JavaScript and JSX, Vite, Tailwind CSS, Axios, React Router, Lucide React, i18next and Vitest. Recharts is optional only for a justified later visualisation with an equivalent table. There is no P0 chart dependency. Recheck the manifest before adding anything and reuse available packages. No TypeScript, Next.js, second production backend, additional UI framework, animation library or competing state store.

### Proposed frontend boundaries

| Future directory under `frontend/src/` | Responsibility |
|---|---|
| `app/` | Role-aware route tree, session boundary, page focus, language and shared shell. |
| `components/` | Shared controls, layout and feedback from section 12. |
| `features/worker/`, `features/review/`, `features/cases/` | Pages, local draft state, statement, history, corrections and shared case actions. |
| `services/` | One Axios client, response validation against the agreed contract, safe error mapping, account-scoped reads and mutation reconciliation. |
| `locales/`, `styles/` | Translation catalogues, semantic theme, typography and focus. |
| `tests/` | Synthetic fixtures shared with the agreed API examples and Vitest interactions. |

Keep filters and drafts local to their screen, identity and language in the shell and financial truth on the server. Cancel obsolete reads and ignore late responses after navigation, account, period or revision changes. Do not treat a cancelled client request as evidence that a server write failed. Do not place sensitive fields or operation keys in URLs or analytics.

### Screen-to-API handoff

Paths below use `/api/v1`. The PRD contract remains authoritative. The UI must not invent an endpoint or silently substitute a success fixture.

| Screen | Read or write | Required behaviour |
|---|---|---|
| W01 | `GET /workers/me`, `POST /workers`, `PATCH /workers/me` | Bind to current subject, prevent duplicate registration and restrict edit fields. |
| W02–W04 | `GET /workers/me/impact` with programme and period IDs | Render reasons, evidence and revision. Route an existing case to W05. |
| W04 | `POST /assistance-requests` | Send canonical programme and period IDs, calculation revision and original intent key. |
| W05, W07, N02 | `GET /assistance-requests/{caseId}` | Use complete scoped versions, timeline, receipts, allowed actions and revision history. |
| N01 | `GET /assistance-requests` | Paginate and filter server-scoped results. Never use an empty review queue as proof of a missing worker case. |
| W05, N02, N03 | Case subpaths `POST …/transitions` and `POST …/support` | Use expected case version and operation key. Keep the receipt write distinct from acceptance. |
| W06, N04 | `POST …/corrections` and `POST …/corrections/{correctionId}/decisions` | Preserve old evidence versions. Re-read complete case after write when needed. |
| C01 or scoped fixture evidence | `GET /sites/{siteId}/impact` | Show authorised site-level reasons only. No financial or personal data. |

### Recovery rules for every write

Create one opaque `Idempotency-Key` per confirmed intent. Preserve the submitted payload, key and original version together in account-scoped memory while unresolved. Disable duplicate activation immediately. Never reuse a key for changed inputs. Distinguish stale version from changed-key conflict by safe error code. Do not assume a successful status on a client timeout.

After connectivity returns, check the authoritative worker impact and case or corresponding operation outcome. If the original outcome remains unknown and the identical intent is available, retry with its key. Cap automatic retries at **three total per intent** with exponential backoff and jitter across the client, then offer manual recovery. Never retry invalid, denied or stale writes automatically. With a lost browser session, reauthenticate and resolve the existing case first. If the intent or outcome cannot be recovered, keep the change blocked and provide a verification path. Do not invent a new key to resolve uncertainty. Confirm recovery semantics with Mensi before implementing cross-session behaviour.

## 17. Wireframes and flows

These sketches show reading order and content density. Brackets mean actions. Vertical bars separate columns. All examples are synthetic. The sample ID and timestamps are illustrative placeholders for server values. Keep language and Demo data visible in the shell even where omitted below. Include sign-out on authenticated screens.

### 17.1 L01 · Landing

```text
Mobile
ShramShield            [Language]
Demo data               [Sign in]

When work stops,
support shouldn't.
Check lost pay and ask for help.
[Get started as a worker]

Check shifts > Estimate > Track
[How to get help]
[Privacy and limits]

Desktop
ShramShield                        [Language] [Sign in]
Demo data
When work stops,            | Workers reviewing a roster
support shouldn't.          | Optional licensed image
Check lost pay and ask for help.
[Get started as a worker]
Check shifts > See your estimate > Track your request
[How to get help]   [Privacy and limits]
```

### 17.2 W02 · Worker dashboard after confirmed support

```text
Mobile
Ramesh · Site A         Demo data
1–15 Dec 2026 · Updated 16:30 IST
Excavation restricted 1–15 Dec
[See orders]
Estimated loss            ₹12,000
Confirmed received         ₹5,000
---------------------------------
Remaining gap              ₹7,000
15 unpaid shifts × ₹800
[View calculation]
Support recorded · SS-7K4M
[Track request]
[Report a mistake]
Home  My shifts  My request  Profile

Desktop
Ramesh · Site A · 1–15 Dec 2026             Demo data
Excavation restricted 1–15 Dec              [See orders]
Estimated income loss    ₹12,000 | SS-7K4M · Support recorded
Confirmed received        ₹5,000 | Receipt confirmed · ₹5,000
-------------------------------- | [Track request]
Remaining gap             ₹7,000 | [Report a mistake]
15 unpaid × ₹800                 | Last updated 16:30 IST
[View calculation]               | [View timeline]
```

Before any case exists replace the right-hand case area with eligibility and **Request support**. Use the pre-submission amounts from section 6.

### 17.3 W03 · Income loss breakdown

```text
Mobile
[Back] My shifts · 1–15 Dec
15 unpaid             ₹12,000 loss
[Filter shifts]
[8 Dec · Unpaid · ₹800 loss  −]
  08:00–16:00 IST · 8 h cancelled
  Expected ₹800    Received ₹0
  Both orders covered this shift.
  Counted once · Verified
  [SIM-A v1] [SIM-B v1]
  [Report a mistake]
[9 Dec · Unpaid · ₹800 loss  +]

Desktop
My shifts · 1–15 Dec   15 unpaid · ₹12,000    [Filter shifts]
Date     Planned  Cancelled  Expected  Received  Loss  Evidence
[8 Dec]  8 h      8 h        ₹800      ₹0        ₹800  Verified
         SIM-A v1 and SIM-B v1 covered the same 8 hours.
         Counted once. [View orders] [Report a mistake]
[9 Dec]  8 h      8 h        ₹800      ₹0        ₹800  Verified
```

### 17.4 W04 · Assistance request confirmation

```text
Mobile
[Back] Check your request
Ramesh · Site A
Winter support · Demo programme
1–15 Dec 2026            [Change]
15 verified unpaid shifts
Estimated loss            ₹12,000
[Check shifts]
A coordinator will review this.
Support is not guaranteed.
[Send request]
[Go back]

Desktop
Check your request                     Demo data
Ramesh · Site A                | 15 verified unpaid shifts
Winter support · [Change]      | Estimated loss ₹12,000
1–15 Dec 2026                  | [Check shifts]
A coordinator will review this. Support is not guaranteed.
[Go back]                                  [Send request]
```

### 17.5 W05 · Assistance tracking

```text
Mobile
My request               SS-7K4M
Support recorded
Received                  ₹5,000
[View receipt]
History · 16 Dec 2026 IST
09:00  Request submitted
10:15  Review started
12:00  Accepted · no receipt yet
16:30  Receipt confirmed
[Report a mistake]

Desktop
My request · SS-7K4M                16 Dec 2026 · IST
Support recorded          | 09:00  Request submitted
Received ₹5,000           | 10:15  Review started
Remaining gap ₹7,000      | 12:00  Accepted · receipt pending
[View receipt]            | 16:30  Receipt confirmed
[Report a mistake]        | [View calculation history]
```

### 17.6 N01 and N02 · Coordinator review

```text
Mobile
Assigned cases        [Filters]
[Search exact case ID]
Needs review · 1
[SS-7K4M · Ramesh]
1–15 Dec · Under review
Updated 10:15 IST

After opening
[Back to assigned cases]
SS-7K4M · Under review
Version 2 · Calculation 1
15 shifts · Loss ₹12,000
[Inspect shifts] [History]
Decision reason [              ]
[Accept request]

Desktop
Assigned cases             | SS-7K4M · Ramesh · Under review
[Case ID] [Period] [Status]| Version 2 · Calculation 1
Needs review · 1           | 15 unpaid shifts · ₹12,000 loss
[SS-7K4M · Ramesh]         | [Inspect shifts] [History]
Under review · 10:15 IST   | Decision reason [               ]
                           | [Accept request]
```

This snapshot precedes the receipt. A submitted case offers **Start review**. An accepted case offers **Record confirmed assistance**. An update conflict replaces the action with **Reload case** until reconfirmed.

### 17.7 W07 · Correction comparison

```text
Mobile
What changed?            SS-7K4M
17 Dec 2026 · 11:10 IST
14 and 15 Dec were paid.
Loss fell by ₹1,600.

              Before      After
Unpaid            15         13
Est. loss    ₹12,000    ₹10,400
Received      ₹5,000     ₹5,000
Gap           ₹7,000     ₹5,400
Support unchanged.
[View changed shifts]
[Earlier calculations]

Desktop
What changed?  SS-7K4M         Verified 17 Dec 2026, 11:10 IST
14 and 15 Dec were paid. Loss fell by 2 × ₹800 = ₹1,600.
Metric                 Before (rev 1)  After (rev 2)
Unpaid shifts                      15             13
Estimated loss                ₹12,000        ₹10,400
Confirmed received             ₹5,000         ₹5,000  Unchanged
Remaining gap                  ₹7,000         ₹5,400
[View changed shifts]   [Earlier calculations]   [My request]
```

### 17.8 Application navigation

```mermaid
flowchart TD
    L[L01 Welcome] --> A[A01 Sign in]
    L --> R[A02 Worker registration if enabled]
    R --> A
    A --> H[A03 Recovery]
    H --> A
    A --> S{Authorised destination}
    S -->|Worker| P{Profile complete?}
    P -->|No| W1[W01 Confirm profile]
    W1 --> W2[W02 Home]
    P -->|Yes| W2
    W2 --> W3[W03 My shifts]
    W2 --> W4[W04 Request support]
    W2 --> W5[W05 My request]
    W2 --> W1
    S -->|Coordinator| N1[N01 Assigned cases]
    N1 --> N2[N02 Case detail]
    S -->|Contractor P2| C[C01 My sites]
    S -->|Admin P2| D[D01 Administration]
    S -->|Expired| E[A04 Sign in again]
    E --> A
    S -->|Denied| X[A05 Return to permitted home]
```

### 17.9 Worker journey

```mermaid
flowchart TD
    A[Confirm work details] --> B[Inspect period statement]
    B --> C[Inspect shift evidence and orders]
    C --> D{Existing case?}
    D -->|Yes| H[Track same request]
    D -->|No| E{Eligible verified loss?}
    E -->|No| F[Read exclusion or check roster with contractor]
    F -->|Evidence updated| B
    E -->|Yes| G[Select programme and confirm summary]
    G --> J{Confirmed outcome?}
    J -->|New or existing| H
    J -->|Unknown| K[Check status and recover safely]
    K -->|Resolved| H
    H --> M{Next task}
    M -->|Check receipt| B
    M -->|Dispute| N[W06 Report a mistake]
    M -->|Respond or appeal P1| O[Send information or appeal]
    O --> H
    N --> V[W07 View verified changes or reason]
```

### 17.10 NGO review journey

```mermaid
flowchart TD
    Q[Assigned queue] --> S[Inspect SUBMITTED case]
    S -->|Start review| U[UNDER_REVIEW]
    U -->|Accept with reason| A[ACCEPTED]
    A -->|Confirm receipt| R[SUPPORT_RECORDED]
    R -->|Reconcile and close P1| C[CLOSED]
    U -->|Ask question P1| I[NEEDS_INFORMATION]
    I -->|Worker responds| T[RESUBMITTED]
    T -->|Resume| U
    U -->|Decline with reason P1| D[DECLINED]
    D -->|Worker appeals| P[APPEAL_REQUESTED]
    P -->|Independent review| U
    D -->|Worker agrees to end review| C
    Q -->|Correction waiting| V[N04 Check attestation]
    V -->|Decision saved| Q
    Q -->|Stale action on any case| X[Reload and review latest version]
    X --> Q
```

### 17.11 Correction workflow

```mermaid
flowchart TD
    A[Select disputed shifts] --> B[Review proposed change and reason]
    B --> C[Pending with previous figures]
    C --> D[Assigned reviewer checks evidence]
    D --> E{Decision}
    E -->|Reject| F[Save reason and retain old totals]
    E -->|Verify| G[Recalculate using existing receipts]
    G --> H{Versioned commit succeeded?}
    H -->|No| I[Keep last snapshot and reload]
    I --> D
    H -->|Yes| J[Same case with new calculation revision]
    J --> K[Compare dates and amounts]
    F --> L[Read outcome in timeline]
    K --> L
```

### 17.12 Network failure recovery

```mermaid
flowchart TD
    A[Send confirmed intent with key] --> B{Outcome}
    B -->|Confirmed| C[Display server result once]
    B -->|Denied or invalid| D[Stop and explain next step]
    B -->|Stale| E[Reload before new decision]
    B -->|Uncertain| F[Show checking status]
    F --> G{Authoritative outcome lookup}
    G -->|Found| C
    G -->|Still unknown| H{Original intent and retry budget available?}
    H -->|Yes| I[Wait for connection and bounded backoff]
    I --> J[Retry identical payload with same key]
    J --> B
    H -->|No| K[Manual status check or verification]
    K -->|User checks| G
```

### 17.13 Duplicate request handling

```mermaid
flowchart TD
    A[Check owner and selected programme period] --> B{Case exists?}
    B -->|Yes| C[Display existing tracking ID]
    B -->|No| D[Confirm eligible request once]
    D --> E{Server outcome}
    E -->|201 created| F[Show new request receipt once]
    E -->|200 replay or duplicate| C
    E -->|409 changed input| G[Resolve earlier intent and review changes]
    E -->|Response lost| H[Recover with original key]
    H -->|Existing case confirmed| C
    C --> I[W05 Track original case]
    F --> I
```

## 18. Implementation and verification

### Priority resolution

The PRD puts English and Hindi on the essential journey in UX-001. The UI brief lists Hindi under P1. **P0 includes working English and Hindi for core actions, validation, status, reasons and recovery.** P1 covers broader Hindi localisation, fluent review and refinement. Base accessibility and responsive behaviour follow the same split. Keep FR-010 follow-up actions in P1. Do not enable a control just because it appears in a future flow.

Maps and additional languages are P2 design candidates. The PRD’s later validation and scope gates still apply before advanced mapping or production use. Authentication is mandatory before any public protected access, even if hosting work remains P1.

### P0 · Essential implementation checklist

- [ ] **Gate A, both.** Mensi verifies the packaged backend and status version. Both agree on role fixtures, payloads, reason codes, case outcomes and required evidence before feature work.
- [ ] **Core layout, Damini.** Implement semantic tokens, navigation, language switching, session guards, synthetic-data labels and essential error, empty, loading and recovery states.
- [ ] **Worker, Damini with Mensi.** Connect W01–W03, all four classifications, the partial-pay explanation and the exempt-site evidence. Check labels and arithmetic in both languages.
- [ ] **Assistance, both.** Connect W04–W05 to actual AWS persistence, demonstrate duplicate and retry recovery, and reconcile the creation event under contention.
- [ ] **Review, both.** Deliver N01–N03 with assigned search, status filters, receipt confirmation and reload after a stale action.
- [ ] **Correction, both.** Deliver W06, N04 and W07. Show both snapshots, unchanged ID and receipt, paid dates and a ₹5,400 final gap.
- [ ] **Release rehearsal, both.** Run TEST-001 with the packaged backend, deny another worker’s access, capture redacted AWS proof and actual tests. Label any incomplete gate. Use the PRD’s 2:50 video plan.

### P1 · Improvements

- [ ] Implement information, response, independent appeal and closure actions with their guards. Complete hosted account, CI and deployment checks where planned.
- [ ] Review Hindi and English with fluent readers. Repeat accessibility checks with assistive technology, constrained connections, long labels and 320 px reflow.
- [ ] Refine tablet split views, high zoom navigation, keyboard recovery and low-bandwidth loading. Add Vitest regressions for language persistence, permission changes, conflicts and stale responses.

### P2 · Optional workspaces

- [ ] Build C01 and D01 only after the core workflow passes. Evaluate aggregate charts and maps against a concrete task and permission boundaries.
- [ ] Introduce Gujarati after translation and font review. Defer live government integration and expanded hazard rules to the PRD’s production review.

### Traceability for every P0 requirement

The mapping identifies observable UI outcomes and the evidence needed for backend guarantees. It is not an execution report.

| PRD ID | UI surface or implementation gate | Verification |
|---|---|---|
| ENG-001 | Gate A before any screen consumes the backend. Verify status and health outside the worker UI. | TEST-002 |
| ENG-002 | W01–W07 and N01–N04 contract examples including missing, conflict and duplicate states | TEST-003 |
| ENG-003 | W05 and W07 IDs and revisions match redacted DynamoDB records after restart | TEST-004 |
| FR-001 | W01 onboarding and reload | TEST-005 |
| FR-002 | W02 and W03 reasons, plus the scoped site B test view | TEST-006 |
| FR-003 | W03 included, excluded, pending and partial wages | TEST-007 |
| FR-004 | W04 confirmation and W05 original case resolution | TEST-008 |
| FR-005 | N02, N03 and W05 separate acceptance from receipt | TEST-009 |
| FR-006 | W06, N04 and W07 verification and comparison | TEST-010 |
| FR-007 | W02 authorised, empty, stale and corrected summaries | TEST-011 |
| FR-008 | N01 and N02 scoped list, decisions and recovery | TEST-012 |
| UX-001 | Bilingual shell, all core screens, zoom, focus, target size and device checks | TEST-013 |
| NFR-002 | W04 and W05 recover before-commit, after-commit and database faults | TEST-014 |
| NFR-003 | W05 shows one ID. Isolated 100-client test verifies exactly one persistent case and one creation audit event for the same worker, programme and period. | TEST-015 |
| NFR-004 | N02–N04 and W07 show only complete snapshots. One of two competing reviewer writes succeeds. | TEST-016 |
| SEC-001 | A01, A04, A05, protected routes and cross-worker denial including direct IDs | TEST-017 |
| SEC-002 | W01, W06, N02–N04 and safe error states. Inspect validation, logs and redaction. | TEST-018 |
| SEC-003 | W05, W07 and N02 show one event per committed action after repeated writes | TEST-019 |

### Decisions to close before the affected work

| Owner | Open question | Interim design |
|---|---|---|
| Both | Which Cognito identifier, recovery channel, self-registration and language options will the hosted experience support? | Use pre-provisioned synthetic accounts in isolation. Hide unavailable account actions. |
| Mensi | Which contract supplies programme options, roster assignments, next actions, source labels and stable conflict codes? How is a lost write verified across sessions? | Use agreed PRD fixtures for design review only. Check the authorised case before retrying. Keep uncertain edits blocked. |
| Both | Who handles pre-case disagreements and account assistance? | Provide instructions to check the assigned roster or contact the organiser. No invented number or unconnected form. |
| Damini | Are the Hindi financial terms understood, and is a suitable licensed image available? | Review the labels with fluent users. Ship a text-first landing page if the image is unavailable. |

Stop at the highest verified gate. A screenshot cannot establish transaction safety, authorisation, WCAG conformance or actual receipt of funds.
