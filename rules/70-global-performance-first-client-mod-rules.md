# Global Performance-First Client Mod Rules

Always prioritize performance when designing client-side features.

## Core rule
- Performance is a primary constraint, not an afterthought.

## Guidelines
- Design features to be lightweight from the start
- Avoid unnecessary per-tick or per-frame work
- Prefer event-driven logic over constant polling

## Efficiency
- Cache reusable values
- Minimize allocations in hot paths
- Reduce redundant computations

## Consistency
- Apply performance-first thinking across all mods

## Restrictions
- Do not add features that significantly degrade FPS
- Do not ignore performance impact during development
- Do not rely on hardware brute force