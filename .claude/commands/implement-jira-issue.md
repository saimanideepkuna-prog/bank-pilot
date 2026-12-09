---
description: "Start the gated end-to-end SDLC workflow for a Jira issue, from requirements through pull request and In Review transition."
argument-hint: "[Jira issue key] [optional feature slug]"
---

Run the gated SDLC workflow for this Jira issue key and optional feature slug: $ARGUMENTS

Read `.claude/agents/sdlc-orchestrator.agent.md` and follow its Required Order and Failure Policy yourself in this session (subagents cannot spawn subagents, so do not delegate the orchestration). Delegate each stage to the matching specialist subagent (`Requirement Analyst`, `Implementation Planning Agent`, `Backend Developer`, `Frontend Developer`, `Test Agent`, `Code Review Agent`) via the Agent tool, and handle the Jira transitions and GitHub branch/PR steps directly. Stop and ask the user at any gate that needs a decision.
