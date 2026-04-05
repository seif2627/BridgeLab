# Global Event Handler Structure Standard

Keep event handling clean and organized.

## Core rule
- Separate event handling into dedicated classes.

## Structure
- One class per major event type when possible
- Group related events together

## Naming
- Use clear names (e.g., RenderEventHandler, KeyInputHandler)

## Responsibilities
- Handle events only
- Delegate logic to other classes if needed

## Consistency
- Use the same event structure across all mods
- Keep handlers predictable

## Restrictions
- Do not place event logic in the main class
- Do not mix unrelated event types in one class
- Do not overload handlers with heavy logic