# Plan: README - notification intercept usage
Status: Complete
Host: claude · Planner: host · Providers: claude+codex
Allowed providers: claude+codex
## Goal / Done when / Non-goals
Goal: update README.md so an integrator can use/implement the notification intercept (triggerNotificationEvent). Zero grill questions: facts known from this session's earlier work and CX_SDK_DOCUMENTATION.md (already documents triggerNotificationEvent ~281).
Non-goals: no code, no CX_SDK_DOCUMENTATION.md changes, no version bump.
## Open questions
none
## Contracts
Own: README.md only. Match existing README style (short ## sections, java snippets, tables).
## Waves
1.1 standard writer codex (A2 B1 R0 = 3, style-match requirement from user); 1.2 standard reviewer codex read-only; 1.3 light verifier claude.
## Log
- MAP: none
- budget: route default (claude/codex ok)
- approved (after edit: style must match current README); baseline git status saved (scratchpad/baseline2.txt)
- launch 1.1 standard gpt-6.2-sol codex
- 1.1 done (codex, +80 lines README only, no files outside baseline); launch 1.2 reviewer codex + 1.3 verifier
- 1.2 verdict changes (6 findings); retry 1.1 once: apply 5, skip version-pin note (flag to user: 1.2.8 pin predates feature)
- fix pass applied (5/6 findings; version-pin note skipped on purpose); diff check: README.md only, 80 added/0 removed, whitespace ok. Mix: 2 standard codex (writer + fix pass) + 1 standard codex reviewer + 1 light haiku verifier; 0 deep; 1 retry
