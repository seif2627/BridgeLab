# Global Clear Dependency Flow

Keep dependencies simple and understandable.

## Core rule
- Dependencies should flow in a clear direction.

## Guidelines
- High-level modules should not depend on low-level details unnecessarily
- Avoid circular dependencies
- Keep dependency chains short

## Benefits
- Easier maintenance
- Better scalability

## Consistency
- Apply across all projects

## Restrictions
- Do not create circular dependencies
- Do not tightly couple unrelated modules
- Do not create deep dependency chains