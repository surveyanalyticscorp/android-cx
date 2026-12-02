# Plan: Notification test dialog
Status: Complete
Host: claude · Planner: host · Providers: claude+codex
Allowed providers: claude+codex
## Goal / Done when / Non-goals
Goal: replace the drawer → Settings route to "Send Notification" with a dialog: radio "Send notification now" (default) / "Send notification with delay" (seconds textbox, default 5, editable); Send + Cancel buttons at the bottom.
## Open questions
- [x] Q1 entry: new floating button on home (home already has 2 FABs: search bottom-right, launch_survey bottom-left; new one goes bottom-center)
- [x] Q2 event name fixed employee_index, no field
- [x] Q3 remove inline section from Settings (frag_settings.xml:84-111)
- [x] Delay: in-process Handler.postDelayed; does not fire if the app is killed during the delay (acceptable for a test tool)
## Contracts
New NotificationTestDialog (DialogFragment, shown from HomeFragment new FAB id test_notification) owns send logic: channel cx_test, EXTRA_EVENT_NAME=employee_index, immediate or Handler-delayed notify. SettingsFragment loses notification code.
## Waves
1.1 standard→sonnet claude, Needs none. Own: new dialog class + layout, frag_product_category.xml, HomeFragment.java, SettingsFragment.java, frag_settings.xml, values/strings.xml. Scores A1 B2 R1=4.
## Log
- MAP: none
- budget: route default
- probe/availability: claude yes, codex yes
- approved; baseline git status: clean (plan file untracked excluded)
- launch 1.1 standard sonnet claude
- VERIFY fix 1.1 (2 lines): Integer.parseInt for delay, isAdded/getView guard in send(); verifier build pass, reviewer approve
- emulator-tested: default now, now posts, 6s delay posts at ~6s, empty delay shows error + stays, cancel posts nothing, tap -> survey launches. Mix: 1 standard builder, 1 light verifier(haiku), 1 standard reviewer; 1 VERIFY fix (2 lines); 0 escalations
