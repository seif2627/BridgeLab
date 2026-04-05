# Global No Random File Generation

Do not create files unless they are necessary for the task or clearly fit the project structure.

## Core rule
- Only add new files when there is a real purpose.
- Prefer editing existing files when that is the cleaner solution.

## When new files are allowed
- A missing file is required for the feature
- The project structure clearly expects that file
- Separation of responsibility makes the new file justified

## Quality rule
- New files must have a clear name and clear role.
- New files must match the repo's folder structure and naming conventions.

## Consistency
- Keep repositories lean and intentional.
- Avoid clutter and duplicated logic.

## Restrictions
- Do not generate extra docs, configs, helpers, or wrappers without a reason.
- Do not create placeholder files that serve no immediate purpose.
- Do not split logic into many tiny files unless it improves maintainability.