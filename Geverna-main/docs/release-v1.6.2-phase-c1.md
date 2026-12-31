# Phase C1 — fixed CPU tensor diagnostics
Version name 1.6.2, code 61; prerelease tag v1.6.2-phase-c1.
Build uses pinned MNN from Phase B, mandatory LICENSE.txt and existing APK hash checks.
Run native, MNN version and MNN tensor tests in Local preview. Expect [6,8,10,12] from Add([1,2,3,4],[5,6,7,8]). Repeat offline. Check resource snapshots and existing cloud/chat features. No external model or diffusion execution. Heap delta is not peak RAM; executor objects have scoped lifetimes, library remains loaded. Android build and device test required.
