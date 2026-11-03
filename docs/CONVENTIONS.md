# Conventions

**Owns:** how the team writes documents and code and merges changes.

**Due:** M1 · Revise as a team if a convention isn't working.

[Back to INDEX](../INDEX.md)

---

## Documentation

- **One file, one job.** Put information in the file that owns it (see [INDEX](../INDEX.md)) and link to it elsewhere instead of copying it.
- **Use IDs to connect files:** `US-xx` for user stories and `AC-xx` for acceptance criteria (both in [spec.md](../spec.md)), and `T-xx` for tasks (in [plan.md](../plan.md)).
- **Spec before code.** If a change alters required behavior, update [spec.md](../spec.md) first.
- **Keep plan.md current.** Update it when you start, finish, or get blocked on a task.
- Documentation changes go through merge requests, just like code.

## Team Communication

- **Channel:** [Where the team coordinates day to day, e.g., a Microsoft Teams channel, Slack, or Discord]
- **Meetings:** [Regular day, time, and location]
- **Response time:** [e.g., Reply to teammates within 24 hours on weekdays]

## Git Workflow

- `main` must always build. Do not commit directly to `main`.
- Create one branch per task, named with its task ID: `feature/T-03-add-task`, `fix/T-07-empty-list-crash`.
- Merge into `main` through a **merge request** reviewed by at least one other team member.
- Each merge request description states:
  - the task it completes (e.g., `T-03`),
  - the acceptance criteria it implements (e.g., `AC-01, AC-02`), and
  - how it was verified.

## Commit Messages

Write short, imperative messages that describe the change: `Add task detail screen`, `Fix crash when list is empty`.

## Code Style

- Follow the official style guide for your language: [e.g., [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html) or [Effective Dart](https://dart.dev/effective-dart/style)].
- [Naming rules, e.g., `PascalCase` for classes and UI components; `camelCase` for functions and variables.]
- Keep business logic out of UI code; place it in state holders (e.g., ViewModels) or repositories.
- Keep user-facing text in resource files [e.g., `strings.xml`], not hard-coded in UI code.
- [Add any team-specific conventions.]

## Working with AI Assistants

- Follow the CS407 Use of Generative AI Policy, including its citation format for AI-assisted code.
- Point the assistant to [INDEX.md](../INDEX.md) first, then give it only the files relevant to the task.
- Ask an assistant to work only on a task that is active in [plan.md](../plan.md).
- Review and understand all AI-generated code before committing it. Every team member must be able to explain any code in the repository.

## Definition of Done

A task is done when:

1. the code builds and the checks in the [README](../README.md#checks) pass,
2. its acceptance criteria are verified and recorded in [TESTING.md](./TESTING.md),
3. the merge request has been reviewed and merged into `main`, and
4. [plan.md](../plan.md) has been updated, including AI assistance used.
