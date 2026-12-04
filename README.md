# AURA — Native Android AI Cinematography Director

Built with **100% Kotlin**, **Jetpack Compose**, **Material 3 Expressive**, **CameraX + Camera2Interop**, **Android TextToSpeech**, and **Gemini 2.5 Flash Vision**.

## Included Features
- **Live CameraX Viewfinder**: Full-bleed Preview + ImageAnalysis + ImageCapture + VideoCapture (FHD with audio).
- **AI Cinematographer HUD**: Real-time framing cues, composition notes, lighting diagnosis, and video movement coaching.
- **Voice Coaching (TTS)**: Hands-free spoken framing instructions with a top-bar mute/unmute toggle.
- **Collapsible Pro Manual Tray**: Live sliders for **EV**, **ISO (50–3200)**, **Shutter Speed (1/30s–1/2000s)**, and **Manual Focus** via `Camera2Interop`, plus one-tap `RESET AUTO`.
- **One-Tap AI Settings**: Apply AI-recommended ISO, Shutter, EV, and White Balance directly to the camera hardware.
- **GitHub Actions APK Pipeline**: Push to `main` to automatically compile and publish `app-debug.apk`.
