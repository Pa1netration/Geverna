# Geverna 1.7.11 — Studio Media Only

Base: Geverna 1.7.10 with Final Namespace Migration Fix (39caf0d).

Studio now offers Default (node pages) and Advanced (graph) only. Its independent conversational UI, provider setup, session and LLM client have been retired. Image, video and music workflows, prompt processing, model management, native runtime and output checks are retained. Geverna's main AI Chat is unchanged. The local workflow API remains available for media automation; it is not a chat service. The shared credential encryption code retains its existing key alias to preserve model-download credentials. A stored legacy Chat view opens Default instead. Existing on-device chat data is not automatically erased.

Apply the incremental ZIP to a clean 1.7.10 repository, then run `python -B scripts/ci/remove-studio-chat.py` before testing or committing. Extraction alone does not delete retired files. The cleanup validates all listed hashes before deletion and will not delete changed source files or user data.

Run `python -B -m unittest discover -s scripts/tests -p 'test_*.py'`. Build the single signed APK via the usual workflow, then verify the two Studio views, all three media workflows, Local Generation and main Chat. Android compilation and actual media generation have not been tested in this environment.
