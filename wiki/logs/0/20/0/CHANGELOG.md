# Changelog: 0.20.0

**Released:** 2027-01-01

MCPass has no `settings.yml` any more, and no AI settings of its own.

## Changed

- The setting defaults are part of the code. The database of MCLibs still holds what you changed.
- The AI key and the models are settings of MCLibs, set once for every plugin: `/mclibs settings set MCLibs agents.text <model>`.

## Upgrading

Stop the server, update MCLibs to 0.15.0 or newer together with every MCEngine plugin, replace the jar and start the server. An `agents` setting you changed for MCPass no longer counts, so set it once for MCLibs.
