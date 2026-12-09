# Task board

One card per job. Copy `TEMPLATE.md` to `active/<id>.md`.

- `active/` — jobs in progress.
- `done/` — merged or rejected jobs. Keep the card. It is the record.

Status flow: todo -> split -> running -> review -> merge -> done.
A rejected card also goes to `done/` with the reason in it.

Rules for the board:

- The CEO owns the board. Workers update only their own card's Result section.
- A card is the contract: goal, allowed files, test command, result.
- If work is not on a card, it does not exist. Do not do un-carded work
  in a worktree.
- Dummy smoke-run cards live in `active/` only while running, then move
  to `done/` and the smoke branches/worktrees are deleted. See
  `agents/SMOKE.md`.
