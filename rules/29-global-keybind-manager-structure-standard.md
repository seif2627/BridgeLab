# Global Keybind Manager Structure Standard

Keep keybind handling structured and consistent.

## Core rule
- Centralize keybind logic in a dedicated manager.

## Structure
- KeybindManager class
- Register all keybinds in one place

## Responsibilities
- Handle key registration
- Detect input events
- Trigger appropriate actions

## Organization
- Group related keybinds
- Use clear naming

## Consistency
- Use the same keybind pattern across all mods

## Restrictions
- Do not scatter keybind logic across multiple files
- Do not hardcode key checks in random classes
- Do not mix key handling with rendering logic