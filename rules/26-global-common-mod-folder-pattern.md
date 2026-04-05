# Global Common Mod Folder Pattern

Use a predictable folder pattern for all mods.

## Standard folders
- client
- config
- events
- features
- utils

## Purpose
- Each folder should represent a clear responsibility
- Keep logic grouped logically

## Structure example
- cxwb.modname.client
- cxwb.modname.events
- cxwb.modname.utils

## Consistency
- Reuse this structure across all projects
- Avoid random folder naming

## Restrictions
- Do not mix unrelated logic in the same folder
- Do not create folders without a clear purpose
- Do not over-fragment into too many small folders