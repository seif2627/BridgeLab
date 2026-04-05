# Global Safe Optimization Over Cleverness

Prefer safe, readable optimizations over complex or clever solutions.

## Core rule
- Optimization should not reduce readability or stability.

## Guidelines
- Use simple, proven optimization techniques
- Keep code understandable after optimization
- Prioritize correctness over micro-performance gains

## Decision rule
- If an optimization makes code harder to understand, avoid it unless necessary

## Consistency
- Apply this mindset across all projects

## Restrictions
- Do not use obscure tricks for minor gains
- Do not sacrifice maintainability for performance
- Do not introduce hard-to-debug logic