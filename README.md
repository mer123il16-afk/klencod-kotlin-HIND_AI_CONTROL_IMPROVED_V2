# HIND AI CONTROL — Android project

Native Android application built with Kotlin. This project is an offline task-planning and user-invoked accessibility helper; it is not an unrestricted AI agent.

## Included
- Lists launchable apps installed on the device and lets the user open one.
- Creates an Arabic checklist based on local keyword rules; no API key or network service is used.
- Keeps the latest 12 task requests locally and provides a clear-history action.
- Accessibility helper only attempts a text-matched click after the user presses the action button and confirms the dialog.
- Uses Android's system Accessibility settings for the user to enable or disable the service.
- GitHub Actions workflow builds and uploads a debug APK artifact.

## Important limitations
- There is no on-device language model in this project. The planner uses simple keyword rules and cannot understand arbitrary instructions like a large language model.
- It does not create/edit/export CapCut projects automatically. It cannot guarantee that another app exposes accessible text or clickable controls.
- Accessibility permission is sensitive and must be enabled by the device owner. The helper does not capture or upload screen contents and does not run workflows automatically in the background.

## Build
Open the project in Android Studio with JDK 17 and Android SDK Platform 35, then run `:app:assembleDebug`.

A GitHub Actions workflow is provided at `.github/workflows/android-build.yml`. It uses Gradle 8.9 and builds `app-debug.apk` when manually dispatched or pushed to the main/master branch.


## Build troubleshooting

The latest CI log can fail before Kotlin compilation if Maven Central returns HTTP 429 (rate limit) while Gradle downloads Android Gradle Plugin dependencies. This is a repository/network throttling error, not evidence of a Kotlin source error. The workflow retries the build up to four times with increasing delays and limits Gradle workers to reduce request bursts. If it still fails, rerun the workflow later; do not change source code solely because of HTTP 429.
