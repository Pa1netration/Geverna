# Geverna Studio brand completion (1.7.7)

Base: Geverna 1.7.6 Studio Header Cleanup. This patch focuses on branding and does not alter inference or content safety.

## Changes

- Newly saved cutout images use `geverna-studio-cutout-`.
- The LoRA and catalog HTTP User-Agent is `GevernaStudio`; external repository URLs are unchanged.
- Studio generation wake-lock diagnostic tag uses the Geverna Studio name.
- New PNG workflow metadata uses `geverna-studio`. Geverna Studio reads either the new or legacy keyword; existing internal callers still receive the normalized legacy alias. Older external apps that only understand the legacy keyword may not recognize newly exported workflow metadata. Standard A1111 `parameters` metadata is unchanged.
- App version 1.7.7, code 114; signed single-APK workflow and artifact names updated.

## Compatibility boundaries

The existing namespace, native JNI bindings, backend protocol, plugin IDs, legacy preferences, model repository URLs, and license/notice text remain intact. Some old names may therefore still appear in technical diagnostics or external model host URLs. No bulk string replacement or removal of upstream attribution. Cloud, Local preview, and Studio media engines remain separate at the source level.

## Verification

Run `python -m unittest discover -s scripts/tests -p 'test_*.py'` and Android Studio module unit tests, including `PngInfoTest`. Then build the signed single APK using the Built-in Studio GitHub workflow. Check legacy PNG import, new PNG export, model and LoRA downloads, and image/video/music workflow regression on device. Android compilation and media inference require the actual Android toolchain and device.
