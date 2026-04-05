# Global AI Consistent Error Handling

Handle errors in a predictable and safe way.

## Core rule
- Anticipate and handle possible failures.

## Guidelines
- Validate inputs
- Use try/catch where appropriate
- Fail gracefully instead of crashing

## Logging
- Log meaningful error messages
- Avoid exposing sensitive data

## Consistency
- Use the same error handling approach across all projects

## Restrictions
- Do not ignore exceptions silently
- Do not use overly broad catch blocks without reason
- Do not crash the program unnecessarily