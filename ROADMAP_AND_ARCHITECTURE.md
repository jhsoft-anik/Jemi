# Jemi — Feature Roadmap & Senior Engineering Checklist

> Note: Custom 3D model import from user storage is intentionally excluded. The app uses the 3 built-in characters (`juanita.vrm`, `blue_haired.vrm`, `model.glb`).

## Planned Feature Upgrades (Batch Implementation)
1. **Natural Bengali Voice (Edge-TTS / ElevenLabs / Gemini TTS)**:
   - Replace/augment default Android `TextToSpeech` with expressive Bengali male/female neural voices per character and companion mode.
2. **Live Camera Vision (Video Call Mode)**:
   - Capture periodic frames from `Camera2` (`ArCameraPreview`) and send them to Gemini multimodal API so the avatar can "see" homework, objects, or user expressions.
3. **Hands-Free Call Mode & VAD (Voice Activity Detection)**:
   - Continuous call-like conversation with automatic end-of-speech detection and barge-in interruption without pressing the mic button every turn.
4. **Teacher Mode Quiz & Flashcard Overlay**:
   - Structured `[QUIZ:...]` / `[NOTE:...]` tag parsing to render interactive flashcards and quick quizzes over the 3D stage in Teacher Mode.
5. **Daily Check-in & Emotional Bond System**:
   - `WorkManager` scheduled friendly notifications and a relationship/bond meter that adapts conversation warmth in Friend and Girlfriend modes.
6. **Additional Recommended Upgrades**:
   - **100% Offline 3D Engine**: Bundle `three.module.js`, `three-vrm.module.min.js`, and `three-vrm-animation.module.min.js` inside `assets/vendor/` instead of `cdn.jsdelivr.net`.
   - **Privacy PIN / Biometric Lock**: Optional lock for `MemoryStore` and chat history.
   - **Mood-Adaptive Stage Lighting**: Automatically shift 3D directional/rim light colors to match `happy`, `sad`, `romantic`, or `study` mood.

## Senior Developer Quality & Production Checklist
- **WebView Lifecycle & Battery**: Pause `requestAnimationFrame` and `WebView.onPause()` when switching away from the Home tab or backgrounding the app; cap pixel ratio to `1.5–2.0`.
- **Audio Focus & Echo Cancellation**: Use `AudioManager.MODE_IN_COMMUNICATION` + `AcousticEchoCanceler` in Live Audio mode so speaker output does not loop back into the mic.
- **API Key Security**: Move API keys from plain `SharedPreferences` to `EncryptedSharedPreferences` / Android Keystore AES-GCM.
- **Error & Rate-Limit Resilience**: Handle Gemini HTTP `429` / network drops with clean Bengali user messages and exponential backoff.
- **Asset Size Discipline**: Keep `noCompress += listOf("vrm", "glb")` in `app/build.gradle.kts` and avoid bloating APK with heavy native `.so` binaries unless needed.
