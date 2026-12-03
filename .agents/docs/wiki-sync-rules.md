---
name: Wiki Sync Rules
description: Which wiki/ page a user-facing MCPass change must update in the same pull request.
---

# Wiki Sync Rules

| Change | Update |
|---|---|
| `MCPassProvider` or other public API | `wiki/api.md` |
| Item editor, head textures, account types | `wiki/editor.md` |
| Config keys or environment variables | `wiki/environment.md` |
| MCAgents tools | `wiki/ai-tools.md` |
| Pass levels, currencies, `/pass` | `wiki/levels.md` |
| Requirements | `wiki/requirements.md` |
| Modules or architecture | `wiki/system.md` |

## Rules

* `README.md` holds only an overview. Detail lives in `wiki/`, in lowercase
  hyphenated file names.
* Do not add a `.env.example`. Document environment variables in
  `wiki/environment.md` with code blocks and placeholder values such as
  `your_github_token`.
