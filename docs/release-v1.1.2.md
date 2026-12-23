# Geverna 1.1.2 — Aurora loading ring

Version code 50. Follow [the stable release procedure](release-v1.0.0.md) with tag `v1.1.2`. Build and validation must pass for the same main-branch commit, and test the exact signed APK before drafting a release.

## Acceptance checks

- Update over v1.1.1 without uninstalling; verify data and settings remain.
- Verify the full circular avatar ring during cloud/local generation, including long streaming replies, tool calls, reasoning, and retry.
- Verify the smaller inline ring below streaming content and in expanded/collapsed reasoning. Verify that loading indicators stop on completion, failure, and cancellation, and previous messages remain idle.
- Check light, dark, dynamic themes, small screens, and large fonts.
- Verify the existing 12 model options, manual download and switching; cloud, MCP, OAuth, and existing Aurora controls remain unchanged.
- Run unit tests, Android Lint and on-device instrumentation tests for chat presentation.

The catalog and runtime are unchanged. Static checks do not establish actual device rendering.
