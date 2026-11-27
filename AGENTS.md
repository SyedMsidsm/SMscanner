# Instructions for AI coding agents

Read `docs/SPEC.md` (especially section 0) and `docs/PROGRESS.md` before doing anything.

- Work one block at a time, in the order of SPEC section 13. Every step ends with a check; don't start the next step until it passes.
- Build screens from the approved designs in `docs/design/` (pictures, exact HTML and notes; SPEC 3.6). Where a design and the spec disagree, the spec wins. Designs 07 and 08 are still waiting for the owner's approval (SPEC 3.2): show the owner a block's boards and get their OK before building it.
- Reusable code, tests and test images from the old app are in `docs/reference/old-app/` (SPEC 14).
- After each block, publish a test version (SPEC 0.4) and **stop**. Wait until the owner reports their results and says OK before starting anything else.
- The owner does not write code. Talk in plain English, and never ask for or handle their passwords.
- Keep `docs/PROGRESS.md` up to date after every step.
