# Implementation plan and progress

Rules: small stages; compile and run the tests after each stage; never push to GitHub without the user's OK.
The model (`simu.model`), framework, controller and persistence are kept unless a stage says otherwise.

| Stage | Work | Touches | Status |
|-------|------|---------|--------|
| 0 | Audit, traceability, plan | `docs/` | Done 2026-12-04 |
| 1 | Fix README conflict markers; guard against an empty event list in `MyEngine.step()` with a test | `README.md`, `MyEngine`, `MyEngineTest` | Done 2026-12-04 |
| 2 | **GUI redesign**: agree on the look with the user (mockup), then rebuild the view. Simple input column, animated facility view, one control bar, one results page | `simu.view`, `style.css` | Done 2026-12-04 (look A "Calm flow"; plan `docs/superpowers/plans/2026-12-04-calm-flow-ui.md`) |
| 3 | Report alignment: scenarios saved as CSV (still loads old `.properties` files); `ServicePoint` subclasses **or** a report fix (user decides) | `simu.persistence`, maybe `simu.model` | Planned |
| 4 | Build hygiene: `maven-javadoc-plugin`, compile target 21, `mvn package` check | `pom.xml` | Planned |
| 5 | Project-local Claude configuration: `CLAUDE.md`, `.claude/rules`, `.claude/skills` (6 skills), `.claude/agents` | `.claude/` | Planned |
| 6 | Docs: README, ARCHITECTURE, UserManual, Testing, new screenshots, JavaDoc | `docs/`, `README.md` | Partly done 2026-12-04: interface docs and screenshots; JavaDoc after stage 4 |

## Open decisions for the user

1. ~~Which look for the new interface?~~ Decided: A "Calm flow" (2026-12-04).
2. Should `ServicePoint` really get subclasses, or should the report be corrected instead (stage 3)?
3. Should Caveman, Ponytail and Graphify be installed? They are third-party plugins, so the user should confirm the
   exact source before anything is installed.

## Progress log

* 2026-12-04: audit done; 28/28 tests pass; GUI launches. Old folder `Desktop/Smart_Recycling` deleted at the user's request.
* 2026-12-04: final work moved to the folder `Desktop/Smart_Recycling_Final` (branch `redesign`).
* 2026-12-04: stages 1 and 2 done. Calm-flow interface built in 6 commits; 36/36 tests pass. `docs/javadoc.zip` is
  now out of date (stage 4 will regenerate it with the javadoc plugin).
