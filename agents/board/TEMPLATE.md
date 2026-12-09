# Task: <short name>

- id: YYYY-MM-DD-<slug>
- status: todo | split | running | review | merge | done | rejected
- owner (worker): opencode | pi | claude | freebuff | human
- branch: agent/<slug>
- worktree: ../chip-wt/<slug>   (outside the repo; see agents/WORKFLOW.md)
- base: main @ <short commit>

## Goal (one or two sentences)

<what must be true when this is done>

## Allowed files (ownership — only these; no other worker touches them)

- <path 1>
- <path 2>

## Forbidden

- Everything not listed above.
- `phone/` and `laptop/` unless the card says otherwise.
- Secrets, keys, `.env` files. Never write them in the repo.

## Steps

1. <step 1>
2. <step 2>

## Test command (must pass before merge)

```
<exact command, e.g. git diff --check>
```

## Result

- worker summary: <fill in>
- counsellor verdict: accept | reject — <reason, file:line>
- CEO decision: merge | reject — <reason>
- merged commit: <short sha or "not merged">
