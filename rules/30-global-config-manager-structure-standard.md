# Global Config Manager Structure Standard

Keep all configuration handling centralized and consistent.

## Core rule
- Use a dedicated ConfigManager class.

## Responsibilities
- Load config
- Save config
- Provide access to config values

## Structure
- Separate config logic from feature logic
- Group related config options together

## Access
- Use clean getter methods or direct fields when appropriate
- Keep usage simple and predictable

## Consistency
- Use the same config structure across all mods
- Keep naming and organization uniform

## Restrictions
- Do not scatter config reads across multiple files
- Do not hardcode values that should be configurable
- Do not mix config logic with rendering or event logic