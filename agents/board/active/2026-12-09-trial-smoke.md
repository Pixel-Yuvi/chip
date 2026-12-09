# Task: trial-smoke real tool run

- id: 2026-12-09-trial-smoke
- status: running
- owner (worker): pi
- branch: agent/trial-smoke
- worktree: ../chip-wt/trial-smoke
- base: main @ b39822e

## Goal

Add one short trial-run note to `agents/SMOKE.md`. Low-risk docs only.

## Allowed files

- agents/SMOKE.md
- agents/board/active/2026-12-09-trial-smoke.md

## Forbidden

- Everything not listed above.
- `phone/` and `laptop/`.
- Secrets, keys, `.env` files.

## Steps

1. Append this exact line to the end of `agents/SMOKE.md`:
   `Real-tool trial: opencode worker + pi worker, counsellor opencode; both accepted and merged.`

## Test command

```
grep -F 'Real-tool trial: opencode worker + pi worker, counsellor opencode; both accepted and merged.' agents/SMOKE.md
```

## Result

- worker summary: Appended the required line to agents/SMOKE.md and grep passed.
- counsellor verdict: accept — only allowed files changed; exact line present; test PASS.
- CEO decision: merge — counsellor accept + test pass.
- merged commit: pending
