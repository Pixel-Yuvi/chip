# Chip multi-agent system (Way A: OpenCode CEO)

Date: 2026-12-09. Status: design only. Nothing is built yet.
Chip version at design time: 1.3.9.

## Why

The user runs many AI coding tools on one laptop. Work is slow because
each tool is used alone, by hand. The goal: the user gives one task,
agents work in parallel, one agent checks the work, one agent leads.

## What exists on this laptop (checked 2026-12-09)

- OpenCode CLI 2.4.6 (`opencode`) + OpenCode desktop app.
- Claude Code 2.1.287 (`claude`).
- Pi 1.8.0 (`.pi/agent/bin/pi`).
- Auggie 0.36.0.
- Freebuff desktop (this chat runs in it).
- Antigravity and Antigravity IDE apps.
- T3 Code Beta app.
- VS Code and Ollama: not found. Not needed for Way A.
- Config files exist: OpenCode `opencode.json`, Claude `~/.claude/settings.json`,
  Pi `~/.pi/agent`. Key values were not read.

## Roles

### CEO: OpenCode main agent

- Takes the task from the user. Reads the repo. Splits the task into parts.
- Gives each part to one worker, in its own worktree (a separate folder
  copy of the repo on its own branch).
- Gets the result back. Checks it. Runs tests. Merges good work only.
- Uses the strongest model available (Claude Opus if the key allows it).

### Workers: bulk work, cheap and fast models

- OpenCode sub-agents, Pi, and Claude Code in script mode
  (`claude -p "..."`).
- Models: DeepSeek or a free router (one key, many models), set by the
  user. No key is stored in this repo.
- Jobs: small code changes, docs, tests, web search.

### Counsellor: independent reviewer

- One model reads each worker's diff. It writes no code.
- It reports bugs, risk, and wrong files, with file and line numbers.
- The CEO does not merge work the counsellor rejects.

### Freebuff: Chip app worker

- Knows this repo: `android/`, `windows/`, builds, version bumps, releases.
- Gets one clear job at a time. Never the same files as another worker
  at the same time.

### T3 Code and Antigravity: watching tools

- For seeing parallel chats, comparing answers, and manual fixes.
- Not the CEO: they are hard to control by script. (Builder judgement:
  OpenCode can run as a server and accept work by script; the others
  are built for a human at the keyboard.)

## How parallel work stays safe

1. One task = one branch = one worktree. Workers never share a folder.
2. One task card per job: goal, allowed files, test command, result.
3. Two workers never edit the same file at the same time.
4. No worker writes keys or secrets in the repo. Project rules already
   forbid this for dictation keys; it applies to all keys here.
5. The CEO merges one worktree at a time. Tests pass first.
6. `phone/` and `laptop/` stay untouched unless the task says so.
   New system files go in `docs/` or a new `agents/` folder only.
7. Human approval stays for: push, release, delete, deploy. These are
   the repo's standing rules and they do not change.

## Flow

User -> CEO (OpenCode) -> workers in parallel (separate worktrees)
-> counsellor review -> CEO tests and merges -> Freebuff builds the
app and ships the release if the task needs it.

## Approaches considered

- Way A (picked): OpenCode CEO. OpenCode runs a server
  (`opencode serve`, port 4096 on 127.0.0.1), has main and sub-agents,
  a script mode (`opencode run`), and an SDK. Best fit for auto handoff.
- Way B (not picked): T3 Code as the main room. Good visibility, weak
  auto handoff, more hand work for the user.
- Way C (not picked): a custom script as CEO. Most control, most work
  and risk. Revisit only if Way A feels slow.

Sources: https://opencode.ai/docs/server , https://opencode.ai/docs/agents ,
https://opencode.ai/docs/cli

## What to build, in order (needs approval per step)

1. Task board: `agents/board/` with one card file per job.
2. CEO prompt rules: a short file the OpenCode CEO follows (split,
   assign, check, merge). No code yet.
3. Worker setup: exact `opencode run`, `claude -p`, and `pi` commands
   with model names set by the user.
4. One trial task end to end on a low-risk job (e.g. a docs fix).
   Measure time saved before building more.
5. Only then: scripts to create worktrees and collect results.

## Out of scope

- No new app installs. No paid keys bought by the agent.
- No changes to Chip app code (`phone/`, `laptop/`, `android/`,
  `windows/`) in this system itself.
- No background or auto-run agents. Work starts only when the user
  gives a task. (Same rule as Chip updates: no background checks.)
