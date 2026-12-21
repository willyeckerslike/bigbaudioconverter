# BigB Audio Converter development rules

- The production Android application is native Kotlin with Jetpack Compose. Do not add web UI or WebView conversion paths to Android.
- Keep Android UI, application/domain logic, persistence, and native audio engine code in separate packages/modules.
- Audio conversion must use the isolated JNI engine. Never report simulated conversions as successful.
- Use the Storage Access Framework for user files and persist grants only when the user selects a folder.
- Preserve source files. Write to a temporary destination and publish only validated outputs.
- Pin all dependencies and native source revisions. Keep codec availability tied to the actual compiled engine configuration.
- Do not enable GPL or non-free FFmpeg components. Record source and third-party licenses.
- Avoid broad storage and network permissions. The application is offline-first and must not add analytics or advertising.
- Update CHANGELOG.md and the implementation plan when a milestone changes status.
- Run builds and relevant automated checks when requested by the milestone or user; report environment limitations clearly.
- Never claim a feature is complete until it is implemented and verified on its intended path.
