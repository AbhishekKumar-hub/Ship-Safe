---
description: Start a build session - read the plan, check the repo, list today's tasks
argument-hint: [day number, e.g. 1]
---
We are starting build session for Day $ARGUMENTS.

1. Read `CLAUDE.md`, `docs/PLAN.md` and `docs/CHALLENGES.md`.
2. Look at the repo (folders, `git log --oneline -15`, `git status`) to see what already exists.
3. Run the existing tests if any (`mvn -q verify`, SDK tests) and report failures first.
4. List today's unticked tasks from `docs/PLAN.md` in order, with a time guess for each
   (the session is 3 hours). Mark the "cut first" item.
5. Ask me to confirm before writing code. Then build one task at a time.

Keep the summary short and in simple English.
