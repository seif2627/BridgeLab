# Global Feature Isolation and Toggle Safety

Ensure features are safely isolated and controllable.

## Core rule
- Features must operate independently when toggled.

## Guidelines
- Disabling a feature should fully disable its behavior
- Avoid shared state between unrelated features
- Ensure toggles are respected at all times

## Stability
- Prevent partial activation
- Avoid unintended interactions

## Consistency
- Apply across all mods

## Restrictions
- Do not allow disabled features to run logic
- Do not create hidden dependencies between features
- Do not bypass toggle checks