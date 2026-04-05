# Global Memory Allocation Awareness

Be mindful of memory usage and allocations.

## Core rule
- Avoid unnecessary object creation.

## Guidelines
- Reuse objects when safe
- Avoid allocating inside loops
- Keep memory usage predictable

## Stability
- Prevent memory leaks
- Ensure objects are cleaned up when no longer needed

## Consistency
- Apply memory awareness across all mods

## Restrictions
- Do not create temporary objects repeatedly in hot paths
- Do not ignore memory impact of features
- Do not leak resources