# Custom plugins — Phase 1

Open Settings → Tool connections, add an MCP server using its actual Streamable HTTP endpoint and authentication method. Complete OAuth if required. On the saved connection choose **Open custom plugin**, then **Discover / refresh tools**. Select a tool, inspect its schema, enter a JSON object, and confirm execution. No AI profile or model API key is required for this direct mode. Results are displayed locally, not automatically sent to a model. Remote tools can change data; confirm only trusted operations. Closing cancels the local request but cannot undo remote actions.

This phase reuses the existing connection store, credential vault, OAuth refresh and MCP transport. No database migration. Existing profile tools remain unchanged. Daash requires a compatible external endpoint and separate authorization; no endpoint is bundled. Automatic routing, chat integration, separate catalog and permission policies are future phases. Local network permission may need to be granted through Android settings for LAN servers.

## Build
Push the complete repository (including hidden .github files and Gradle wrapper) to main or run Actions → Debug build APK → Run workflow. Download debug-apk after a successful run. Existing native runtime preparation and APK audits are retained. The upstream SDK 37 and pinned build dependencies must be available. This is a debug build, not a signed production release.

## Acceptance checks
1. Add a trusted HTTPS MCP server and discover tools without assigning a profile.
2. Run a harmless read-only tool with valid JSON; inspect output.
3. Reject malformed JSON and cancel the confirmation; no tool call should occur.
4. Check OAuth, invalid credentials, timeouts and existing model chat behavior.
5. Test Daash only with its documented external endpoint and authorization.

Validation in preparation environment: 18 native-script unit tests passed. Android compilation and device tests not run (Android SDK absent).
