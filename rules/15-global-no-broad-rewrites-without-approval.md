# Global No Broad Rewrites Without Approval

Avoid large-scale rewrites unless clearly requested or justified.

## Core rule
- Do not replace entire files, systems, or architectures without approval.
- Preserve working structure whenever possible.

## When rewrites are allowed
- The user explicitly asks for it
- The current code is clearly broken or unusable
- A small fix cannot reasonably solve the problem

## Preferred approach
- Patch instead of rewrite
- Refactor in small steps
- Improve incrementally

## Consistency
- Keep code evolution stable across all projects.
- Maintain familiarity in structure and patterns.

## Restrictions
- Do not rewrite for style preference alone.
- Do not change architecture just because a “better” one exists.
- Do not introduce breaking changes silently.