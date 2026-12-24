# ShramShield — 2:40 demo narration

**All records shown are synthetic.** The app runs locally; it does not make payments, determine legal eligibility, or connect to a live restriction feed.

| Time | Screen / action | Narration |
|---|---|---|
| 0:00–0:25 | Landing page | “ShramShield is a local demonstration of how construction workers could understand income lost during winter pollution restrictions. Today we’re using invented data only. This is not a government or NGO service, and it does not move money.” |
| 0:25–0:55 | Worker dashboard | “The worker sees 15 restriction-affected and verified unpaid shifts. At a synthetic daily wage of 800 rupees, the estimated loss is 12,000 rupees. Confirmed assistance is zero, so the remaining gap is also 12,000. The estimate is linked to shift evidence rather than a free-form amount.” |
| 0:55–1:15 | Income breakdown | “The shift list shows the records behind that total. The backend merges overlapping restriction intervals before calculating cancelled time, so one shift minute is not counted twice. Pending evidence is kept distinct from a verified zero.” |
| 1:15–1:35 | Request support and tracking | “The worker submits one request for programme P001 and period DEC2026. A retry with the same idempotency key returns the original case, REQ-001. The coordinator sees that same case in a separate local workspace.” |
| 1:35–2:00 | Coordinator review | “The coordinator starts review and accepts the request. Acceptance is not payment: confirmed assistance remains zero until a receipt is recorded. A stale case version is rejected instead of silently overwriting the newer state.” |
| 2:00–2:20 | Record receipt and worker tracking | “The coordinator records a synthetic receipt of 5,000 rupees. Now confirmed assistance is 5,000 and the remaining gap is 7,000. The app records evidence of receipt; it does not transfer funds.” |
| 2:20–2:40 | Correction comparison | “The worker reports that shifts S14 and S15 were subsequently paid, 800 rupees each. After coordinator verification, the new estimate is 10,400 and the remaining gap is 5,400. The original 12,000 calculation and case ID remain available. This walkthrough is verified against the local in-memory demo; persistent AWS storage is not yet implemented.” |

## Preparation

From the repository root, run:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\start-demo.ps1
```

The verified recording state used case `REQ-001`, calculation revisions 1 and 2, and correction `COR-001`. Starting with `--shramshield.demo.fresh=true` resets the in-memory workflow; reproduce the journey before recording. Use the actual screens in `docs/images/` as reference, not as a substitute for the live walkthrough.
