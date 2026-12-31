#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
chat=app/src/main/kotlin/com/geverna/presentation/ui/chat
network=app/src/main/kotlin/com/geverna/data/network
kotlinc "$chat/ChatArtifact.kt" "$chat/ChatVisualData.kt" "$chat/ChatDiagram.kt" "$chat/BoundedTextLayout.kt" "$network/ChatOutputImage.kt" \
    scripts/tests/ChatArtifactSmoke.kt scripts/tests/ChatMedia171Smoke.kt scripts/tests/ChatVisual179Smoke.kt scripts/tests/ChatArtifactPreviewSmoke.kt \
    -include-runtime -d "$work/chat-artifacts.jar"
for test in ChatArtifactSmoke ChatMedia171Smoke ChatVisual179Smoke; do
    java -cp "$work/chat-artifacts.jar" "com.geverna.presentation.ui.chat.${test}Kt"
done
java -cp "$work/chat-artifacts.jar" com.geverna.presentation.ui.chat.ChatArtifactPreviewSmokeKt app/src/androidTest/assets/artifacts "${1:-$work/rendered}"
