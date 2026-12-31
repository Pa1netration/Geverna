# Aurora redesign v0.16.2

Based on v0.16.1. The provided Geverna symbol is cropped into PNG assets for the launcher, splash, home, onboarding, assistant and About. The monochrome themed launcher icon is a simplified vector. The home list has real conversation count, timestamps, provider chips and a gradient New Chat action. The composer has a full-width draft above the attachment, thinking and send controls. Settings has outlined sections and status labels. The shared Material 3 palette also affects Plugin Hub, model screens, dialogs and setup. Light and dynamic theme choices remain available. Gradients simulate glass without GPU blur. Provider chip colors use display names; unknown names fall back to primary. No agent, OAuth, database or model catalog changes intended.

## Acceptance checks

- Build and install over v0.16.1 without removing app data.
- Verify launcher and splash icon in light and dark mode, including themed launcher icons.
- Verify home chat count, timestamps, provider chips, search, long press, duplicate/delete and New Chat.
- Verify chat draft, paste, image attachment, send/cancel, thinking, plugin selection, reply revisions and multi-provider switching.
- Verify settings statuses, model download, Plugin Hub, OAuth, About/legal, light/dark/dynamic theme and large font sizes.
- Repeat v0.16.1 Cloudflare/Groq/Local MCP regression tests.

Android build and actual screen rendering require GitHub Actions and a device. No screenshot pixel-match is asserted.
