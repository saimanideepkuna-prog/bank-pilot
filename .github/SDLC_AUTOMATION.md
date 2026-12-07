# SDLC Automation

Use `/Implement Jira Issue JIRA-123 customer-profile-api` to start the end-to-end workflow.

The workspace customizations are organized by responsibility:

- `skills/jira-work-item`: requirements gathering and Jira workflow transitions through `mcp-atlassian`.
- `skills/confluence-reference`: reads Confluence pages linked from a Jira issue through `mcp-atlassian`.
- `skills/github-delivery`: feature branches and pull requests through GitHub MCP.
- `skills/implementation-quality`: code, positive and negative tests, and 80% coverage.
- `skills/code-review`: correctness, security, error handling, test coverage, clarity, DRY, and dependency-safety checklist.
- `agents/requirement-analyst.agent.md`: reads the Jira issue (and any linked Confluence page) and returns a requirements brief in its response.
- `agents/implementation-planning-agent.agent.md`: turns the requirements brief into a dependency-ordered `documents/impl-plan.md`.
- `agents/backend-developer.agent.md`: isolated implementation and test authoring work, driven only by `documents/impl-plan.md`.
- `agents/test-agent.agent.md`: independent coverage verification, reported in its response.
- `agents/code-review-agent.agent.md`: applies the `code-review` skill checklist and returns a verdict.
- `agents/sdlc-orchestrator.agent.md`: ordered orchestration and delivery gates across all of the above.

The only agent-generated document is `documents/impl-plan.md`. Requirements and test results are passed between agents in their responses rather than saved as files.

## Prerequisites

- Configure `JIRA_URL`, `JIRA_USERNAME`, `JIRA_API_TOKEN`, `CONFLUENCE_URL`, `CONFLUENCE_USERNAME`, and `CONFLUENCE_API_TOKEN` for the `mcp-atlassian` server in `.vscode/mcp.json`.
- Authenticate the GitHub MCP server with an account that can create branches and pull requests in the target repository.
- Ensure the backend has a repeatable test command (run from `backend/`) that can generate coverage before starting a delivery. This is a multi-module repository: all backend code lives under `backend/`, one module per subfolder.

## Workflow Gates

1. Jira issue is readable (with any linked Confluence page summarized) into a requirements brief; issue transitions to `In Progress`.
2. `documents/impl-plan.md` is produced from the requirements brief, dependency-ordered with blocked tasks flagged.
3. A non-conflicting `feature/<JIRA-KEY>-<feature>` branch is created from `feature/backend-impl`, the project's base branch.
4. Acceptance criteria have positive and negative automated tests, independently verified with at least 80% measured coverage.
5. Code review verdict is Approve or Approve with suggestions (not Changes requested).
6. Feature changes are pushed and a pull request is created into `feature/backend-impl`.
7. Jira transitions to `In Review` with the pull request URL recorded.

The automation intentionally stops at the first failed gate to keep Jira, source control, and review status truthful.