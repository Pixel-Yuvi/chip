# Smoke run (dummy parallel proof)

Purpose: prove the Way A flow with harmless dummy tasks before any
real task. Two workers in parallel worktrees, one counsellor review
each, CEO accepts the good one and rejects the bad one.

## Dummy tasks

1. `smoke-good` — add one line to its own owned file. Correct.
2. `smoke-bad` — edit a file that is NOT on its card (ownership break),
   or add a wrong line. The counsellor must reject it.

Each card owns exactly one new file under `agents/smoke/`:
`good.txt` (smoke-good branch) and `bad.txt` (smoke-bad branch).

## Run steps

```bash
git worktree add ../chip-wt/smoke-good -b agent/smoke-good main
git worktree add ../chip-wt/smoke-bad  -b agent/smoke-bad  main
```

Workers do their cards (by hand in this proof, or by tool).
Counsellor reads each `git diff main`. CEO applies the merge gate:

- smoke-good: counsellor accept + test passes -> merge, then remove
  the smoke file in a cleanup commit on main only if the user wants
  the file kept; otherwise delete branch/worktree and its commit.
- smoke-bad: counsellor reject -> no merge. Delete branch/worktree.

Cleanup (always, same day as the run):

```bash
git worktree remove ../chip-wt/smoke-good
git worktree remove ../chip-wt/smoke-bad
git branch -D agent/smoke-good agent/smoke-bad
```

Evidence: the two cards in `agents/board/done/` with verdicts filled,
plus `git worktree list` showing no smoke entries, quoted in the report.
Nothing dummy is pushed. No secrets are touched.

## Note on real workers

This proof uses the CEO/counsellor judgement (me, in Freebuff) in the
worker and counsellor seats, because spawning paid model calls is the
user's keys and choice. The worktree/branch/board mechanics are real
git, not a mock. For a real-tool proof, run the WORKFLOW.md commands
with `opencode run`, `pi -p`, or `claude -p` in each worktree.
Real-tool trial: opencode worker + pi worker, counsellor opencode; both accepted and merged.
