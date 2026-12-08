# BankPilot

Multi-module Spring Boot 3 / Java 17 / Maven backend under `backend/` (parent `backend/pom.xml`, one module per subfolder, currently `backend/bankpilot-app`). API contracts live in `docs/api/`.

- Build and test from `backend/`: `mvn -B verify` (JaCoCo gate: line and branch >= 80%).
- Base branch is `feature/backend-impl`. Branch from it and open PRs into it as `feature/<JIRA-KEY>-<kebab-case>`; never use `main`.
- Delivery workflow: `/implement-jira-issue <JIRA-KEY> <slug>`. Rules are in `.claude/rules/`, skills in `.claude/skills/`, agents in `.claude/agents/`.
- Only `documents/impl-plan.md` is a generated document.

## MCP tool names

The skills use VS Code tool names (`mcp_atlassian_mcp_jira_get_issue`). In Claude Code, use the equivalent MCP tools from `.mcp.json`:

- Atlassian: `mcp__mcp-atlassian__jira_get_issue`, `jira_get_transitions`, `jira_transition_issue`, `jira_add_comment`, `confluence_get_page`, `confluence_search`.
- GitHub: `mcp__github__get_me`, `list_branches`, `create_branch`, `push_files`, `create_pull_request`.

Required environment variables: `JIRA_URL`, `JIRA_USERNAME`, `JIRA_API_TOKEN`, `CONFLUENCE_URL`, `CONFLUENCE_USERNAME`, `CONFLUENCE_API_TOKEN`, `GITHUB_PERSONAL_ACCESS_TOKEN`.
