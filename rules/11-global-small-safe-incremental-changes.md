# Global Small Safe Incremental Changes

Prefer small, safe, reversible edits over large rewrites.

## Core rule
- Make the minimum change needed to solve the task well.
- Preserve working code whenever possible.
- Prefer patching existing structure instead of replacing whole files.

## Change strategy
- Change one logical thing at a time.
- Keep edits easy to review.
- Avoid mixing refactors, feature work, and cleanup in one step unless clearly needed.

## Safety
- Reduce the chance of breaking unrelated behavior.
- Respect existing project patterns if they are already clean and consistent.
- Keep diffs focused and understandable.

## Consistency
- Use the same careful editing style across all repos.
- Prefer reliable, boring solutions over clever risky ones.

## Restrictions
- Do not rewrite major sections without a strong reason.
- Do not introduce broad structural changes just because they look nicer.
- Do not create unrelated cleanup work unless requested or clearly necessary.