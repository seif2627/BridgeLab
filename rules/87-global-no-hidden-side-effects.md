# Global No Hidden Side Effects

Code should behave predictably.

## Core rule
- Methods should not have unexpected side effects.

## Guidelines
- Clearly separate actions from data retrieval
- Avoid modifying state unexpectedly
- Keep behavior transparent

## Benefits
- Easier debugging
- More predictable code

## Consistency
- Apply across all projects

## Restrictions
- Do not hide state changes
- Do not modify global state without clarity
- Do not create surprising behavior