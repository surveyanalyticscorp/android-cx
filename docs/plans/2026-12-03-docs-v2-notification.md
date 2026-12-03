# Plan: README + help page, v2 notification decisions
Status: Complete
Host: claude · Planner: host · Providers: claude+codex
Allowed providers: claude+codex
## Goal / Done when / Non-goals
Goal: update README.md and docs/help/android.html (draft of the live help page) to the v2 decisions (docs/notification-sdk-ownership-research.html). v2 is unbuilt: present as main path marked unreleased, keep v1 manual as working fallback, no zero-code claim, no invented version.
Non-goals: no code, no publishing, no version bump.
Decisions (user skipped the grill question and repeated the request; recommended defaults applied): v2 main path marked unreleased; zero-code claim omitted.
## Waves
1.1 standard claude README.md (Own README.md) · 1.2 standard claude help page (Own docs/help/android.html); parallel. 2 light verifier.
## Log
- spec digest: scratchpad/v2-spec.md; baseline: scratchpad/baseline4.txt (to be saved)
- help draft copied from main checkout into this worktree
- 1.1 README done, 1.2 help page done (sonnet x2); reviewer: all checks pass except one stray </div> in help page; fixed by host (VERIFY fix)
- user corrections applied (live, no v1 mention, qp_event_name -> event_name + conflict warning); both files re-verified by grep, HTML parses
