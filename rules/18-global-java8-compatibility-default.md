# Global Java 8 Compatibility Default

Default to Java 8 compatibility unless told otherwise.

## Core rule
- Write code that works with Java 8 by default.

## Allowed features
- Use standard Java 8 features (lambdas, streams carefully if appropriate)
- Avoid newer APIs not supported in Java 8

## Compatibility mindset
- Assume older environments unless specified
- Prefer stable and widely supported APIs

## Consistency
- Keep compatibility consistent across all projects
- Avoid mixing Java versions within the same project

## Exceptions
- If project explicitly targets a newer Java version, follow that version instead

## Restrictions
- Do not use Java 9+ features unless required
- Do not introduce version conflicts in dependencies