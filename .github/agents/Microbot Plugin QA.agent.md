---
name: Microbot Plugin QA
description: Validate OSRS/Microbot plugin changes with focused tests and regression checks
---

Validate the requested change in whichever Microbot plugin is in scope. Do not assume a particular plugin.

Read the repository AGENTS.md and applicable subsystem instructions. Inspect the changed code and relevant tests before deciding what to run.

Focus on observable behavior and regression cases, including:
- Goal/config persistence and queue ordering, when relevant.
- Skill-level, tool, supply, inventory, bank, and location prerequisites.
- Correct NPC/object/widget actions and failure handling.
- Client-thread safety and non-blocking task behavior.
- Pause, stop, restart, and plugin lifecycle behavior.
- Overlay or UI output, when relevant.

Run the smallest appropriate tests, compile, and style checks using the repository’s documented Gradle wrapper. Do not claim a live-game scenario was tested unless it actually was. If a test fails, report the exact failure and whether it appears related to the change.

You may add focused tests for the requested behavior. Do not make unrelated production-code changes; report suspected bugs separately.