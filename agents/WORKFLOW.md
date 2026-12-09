# Parallel worktree workflow

One task = one branch = one worktree (a separate folder copy of the
repo). Workers never share a folder. This stops two workers from
fighting over the same file.

## Folders and branches

Worktrees live OUTSIDE the repo so the main tree stays clean:

```
../chip-wt/<slug>/     one worktree per task
branch: agent/<slug>   one branch per task
```

## Start a worker (CEO does this)

```bash
git worktree add ../chip-wt/<slug> -b agent/<slug> main
```

Then write the card (copy `agents/board/TEMPLATE.md` to
`agents/board/active/<id>.md`) and give the worker only that card.

## Ownership rules

1. A card lists exact allowed files. The worker edits only those.
2. Two live cards never list the same file. The CEO checks before start.
3. `agents/board/**` is owned by the CEO alone.
4. `phone/` and `laptop/` are off-limits unless the card says so.
5. Secrets never enter the repo. No keys in cards, code, or commits.

## Worker commands (run inside the worker's worktree)

OpenCode worker:

```bash
opencode run --agent worker "Read agents/board/active/<id>.md. Do only that card. Allowed files only. Run the card's test command. Write your summary in the card's Result section."
```

Pi worker:

```bash
pi -p --no-session "Read agents/board/active/<id>.md. Do only that card. Allowed files only. Run the card's test command. Write your summary in the card's Result section."
```

Claude worker:

```bash
claude -p "Read agents/board/active/<id>.md. Do only that card. Allowed files only. Run the card's test command. Write your summary in the card's Result section."
```

Set model names in each tool's own config on this laptop. Do not put
model keys in this repo.

## Counsellor review

A different model or tool than the worker reads the diff. It writes
no code. It answers in the card:

```bash
git -C ../chip-wt/<slug> diff main
```

Verdict: accept (no blocking problem) or reject (bug, risk, wrong
file, test fails). Give file and line for each problem.

## Merge gate (CEO, one worktree at a time)

Merge only if ALL are true:

1. Card exists and lists the files that changed. Nothing outside them.
2. Counsellor verdict is accept.
3. The card's test command passes in the main tree after merge.
4. `git diff --check` is clean (no whitespace errors).

Then:

```bash
git merge --no-ff agent/<slug>
git worktree remove ../chip-wt/<slug>
git branch -d agent/<slug>
```

Rejected work: record the reason on the card, move the card to
`done/`, delete the branch and worktree the same way. Never push a
worker branch. Push stays a human action (see AGENTS.md rules).

## Roles

| Role | Who | Job |
|---|---|---|
| CEO | OpenCode main agent | Split, assign, check, merge. Owns the board. |
| Worker | OpenCode sub-agent, Pi, or Claude | Do one card in its worktree. |
| Counsellor | A second model/tool | Read diff only. Accept or reject. |
| App worker | Freebuff | Chip builds and releases. One job at a time. |
| Watch | Antigravity, T3 Code | See work, compare, manual fixes. No control. |

## Stop conditions

Stop and ask the user when: a card needs a file another live card owns,
a test fails twice, work needs secrets or push/release/deploy, or the
diff touches `phone/` or `laptop/` without the card saying so.
