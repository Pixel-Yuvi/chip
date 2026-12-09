# Task: trial-readme real tool run

- id: 2026-12-09-trial-readme
- status: running
- owner (worker): opencode
- branch: agent/trial-readme
- worktree: ../chip-wt/trial-readme
- base: main @ b39822e

## Goal

Add one short trial-run note to `agents/README.md`. Low-risk docs only.

## Allowed files

- agents/README.md
- agents/board/active/2026-12-09-trial-readme.md

## Forbidden

- Everything not listed above.
- `phone/` and `laptop/`.
- Secrets, keys, `.env` files.

## Steps

1. Append this exact line to the end of `agents/README.md`:
   `Trial run: 2026-12-09 real tools (opencode worker + pi worker), counsellor pi.`

## Test command

```
grep -F 'Trial run: 2026-12-09 real tools (opencode worker + pi worker), counsellor pi.' agents/README.md
```

## Result

- worker summary: Appended the exact trial-run line to `agents/README.md` (line 15). Verified the line is present via grep match for the card's test string. No other files changed; no commit made.
- counsellor verdict: accept — only allowed files changed; exact line present; test PASS.
- CEO decision: merge — counsellor accept + test pass.
- merged commit: pending
