# Plan: Notification Trigger Google Doc
Status: Complete
Host: claude · Planner: host · Providers: claude+codex
Allowed providers: claude+codex
## Goal / Done when / Non-goals
Goal (CHANGED by user): THREE separate Google Docs, one per audience (Developers, Project Managers, Clients), named accordingly; folders created new in My Drive root (not the shared drive), private. Original: one Google Doc in the user's QuestionPro Drive at Development > Android SDK > feature > Notification Trigger > {doc}. Sections: What it is, How it works, How a client dev implements it; split by audience (Developers, Project managers, Clients). Plain words, short sentences. Plus extra points the user picks.
## Open questions
- [x] Q1 extras: testing steps, troubleshooting, limits, FAQ/glossary
- [x] Q2 title base: Notification Trigger - Android SDK
- [x] Drive: shared-drive Development has no Android SDK/feature/Notification Trigger; user: create new Development>Android SDK>feature>Notification Trigger in My Drive, private, move to shared docs later
- [x] Split into 3 docs by audience
## Contracts
## Waves
1.1 standard writer (claude) drafts 3 HTML files in scratchpad; 1.2 light publisher (claude, Needs mcp) creates 4 folders + 3 docs in My Drive; then light verifier (read-back, permissions) + standard reviewer (plain words, facts vs code).
## Log
- MAP: none · claude/codex available
- approved (revised: codex for 1.1/1.2, claude for Drive 1.3/1.4); codex probe net/write/mcp ok; budget default
- baseline git status saved (scratchpad/baseline.txt; has uncommitted dialog work from earlier run)
- launch 1.1 standard gpt-6.2-sol codex
- 1.1 done (codex, 3 drafts, no repo changes); launch 1.2 reviewer codex read-only
- 1.2 verdict changes (8 findings, no wrong code facts); retry 1.1 once on codex with findings
- 1.1 fix pass codex hung 10m with no model output; killed, rerun once on codex (timeout 8m), fallback claude
- 1.1 fix pass done (codex retry ok)
- 1.3 done (haiku): My Drive folders + 3 docs; Development parent 0A.. verified private My Drive via owner/driveId/permissions. 1.4 verify: chain+permissions pass; Developers formatting ok (HTML export); Clients link broken -> user approved recreate; new Clients doc created, old trashed.
- Mix: 2 light(haiku) + 2 standard(codex gpt-6.2-sol), 1 codex hang retry, 1 fix pass (8 findings), 0 deep
- DELTA approved by user: rewrite Clients doc (no demo app; client-dev technical sections; edge-case FAQ); evaluation by opus (deep, claude); recreate doc + trash old (1CD50nLX...) approved
- 2.1 launch standard gpt-6.2-sol codex
- 2.1 done (codex); launch 2.2 opus evaluator
- 2.2 opus verdict: changes (facts 8, requirements 4, missing 10); fix pass to codex writer once (keep title suffix Clients per user naming)
- VERIFY fix 2.1 (3 sentence edits, opus final check: event name defined, 30-min wording incl app open, sampling FAQ yes/no); opus otherwise approve; next 2.3 publish+trash old, 2.4 verify
- 2.3 done: new Clients doc 1c6iSVL0... published, previous (1CD50nLX...) trashed; 2.4 verifier pass (no demo/emulator/staging, no links, 22 FAQ, 3 docs in folder, owner-only). Delta mix: 1 standard codex (+1 fix pass), 1 deep opus x2 (eval + recheck), 2 light haiku, 1 VERIFY fix (3 sentences)
