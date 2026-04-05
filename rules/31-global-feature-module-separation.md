# Global Feature Module Separation

Separate features into independent modules.

## Core rule
- Each feature should have its own class or module.

## Structure
- One feature = one main class
- Use a features package to organize them

## Responsibilities
- Each module handles its own logic
- Avoid cross-dependency between unrelated features

## Benefits
- Easier to enable/disable features
- Cleaner debugging
- Better scalability

## Consistency
- Use the same feature separation pattern across all mods

## Restrictions
- Do not combine multiple features into one class
- Do not tightly couple unrelated features
- Do not create unnecessary feature splitting