# Global Memory Allocation Awareness

Manage memory usage carefully.

## Core rule
- Avoid unnecessary allocations in performance-critical code.

## Guidelines
- Reuse objects when safe
- Avoid creating objects in loops
- Keep allocation predictable

## Stability
- Prevent memory leaks
- Clean up resources properly

## Consistency
- Apply across all projects

## Restrictions
- Do not create excessive temporary objects
- Do not ignore memory impact
- Do not leak resources