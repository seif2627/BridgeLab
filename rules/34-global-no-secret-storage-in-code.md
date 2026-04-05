# Global No Secret Storage in Code

Do not store sensitive information in source code.

## Core rule
- Never hardcode secrets.

## Examples of secrets
- API keys
- tokens
- passwords
- private endpoints

## Proper handling
- Use config files or environment variables when needed
- Keep sensitive data external

## Consistency
- Apply this rule across all repos

## Restrictions
- Do not commit secrets to version control
- Do not expose sensitive data in logs
- Do not embed private information in code