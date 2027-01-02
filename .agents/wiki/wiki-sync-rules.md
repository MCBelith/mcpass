---
name: Wiki Sync Rules
description: Which wiki/ page or README section a user-facing MCPass change must update in the same pull request.
tags:
  - agents/domain
  - area/wiki
source-paths:
  - wiki/
  - README.md
updated: 2026-12-04
---

# Wiki Sync Rules

`README.md` and `wiki/` are human-facing docs. Update them alongside code; never move their content into `.agents/`.

| Change | Update |
|---|---|
| `MCPassProvider` or other public API | `wiki/api.md` |
| Item editor, head textures, account types | `wiki/editor.md` |
| Config keys or environment variables | `wiki/environment.md` |
| MCAgents tools | `wiki/ai-tools.md` |
| Pass levels, currencies, `/pass` | `wiki/levels.md` |
| Rewards, costs, tasks, when a pass runs | `wiki/rewards.md` |
| Requirements | `wiki/requirements.md` |
| Modules or architecture | `wiki/system.md` |

## Rules

* `README.md` holds only an overview. Detail lives in `wiki/`, in lowercase
  hyphenated file names.
* The first section of `README.md` keeps the project hosting links exactly: platform
  [github.com](https://github.com), organization `MCBelith`, repository `mcpass`, each as
  a clickable link.
* Release notes live in `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md`; see [Cut a Release](../skills/cut-a-release/SKILL.md).
* Do not add a `.env.example`. Document environment variables in
  `wiki/environment.md` with code blocks and placeholder values such as
  `your_github_token`.
