# Global Class Responsibility Separation

Each class should have a clear and focused responsibility.

## Core rule
- One class = one main purpose.

## Structure
- Separate logic into appropriate classes:
  - rendering
  - config
  - events
  - utilities

## Benefits
- Easier debugging
- Better readability
- Safer changes

## Consistency
- Apply the same separation across all projects
- Keep patterns predictable

## Restrictions
- Do not create “god classes” with too many responsibilities
- Do not mix unrelated systems in one class
- Do not split logic excessively without reason