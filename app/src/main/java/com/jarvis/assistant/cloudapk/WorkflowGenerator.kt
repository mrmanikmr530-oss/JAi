package com.jarvis.assistant.cloudapk

object WorkflowGenerator {

    fun generateBuildWorkflow(
        jdkVersion: Int,
        gradleTaskOverride: String
    ): String {
        val safeJdk = when (jdkVersion) {
            11, 17, 21 -> jdkVersion
            else -> 17
        }
        val taskCommand = gradleTaskOverride.trim().ifEmpty { "assembleDebug" }

        return """name: Build Android APK

on:
  workflow_dispatch:
    inputs:
      jdk_version:
        description: 'JDK Version (11, 17, 21)'
        required: false
        default: '$safeJdk'
      gradle_task:
        description: 'Gradle task to run'
        required: false
        default: '$taskCommand'

permissions:
  contents: read

jobs:
  build:
    runs-on: ubuntu-latest
    timeout-minutes: 25

    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK $safeJdk
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '$safeJdk'

      - name: Accept Android SDK licenses
        run: |
          SDK_DIR="${'$'}{ANDROID_HOME:-/usr/local/lib/android/sdk}"
          echo "ANDROID_HOME=${'$'}SDK_DIR" >> "${'$'}GITHUB_ENV"
          echo "ANDROID_SDK_ROOT=${'$'}SDK_DIR" >> "${'$'}GITHUB_ENV"
          if [ -x "${'$'}SDK_DIR/cmdline-tools/latest/bin/sdkmanager" ]; then
            yes | "${'$'}SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null 2>&1 || true
          fi

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4

      - name: Ensure gradlew is executable
        run: |
          if [ -f "./gradlew" ]; then
            chmod +x ./gradlew
          fi

      - name: Build APK with Gradle
        run: |
          if [ -f "./gradlew" ] && [ -f "./gradle/wrapper/gradle-wrapper.jar" ]; then
            ./gradlew $taskCommand --no-daemon --stacktrace
          else
            gradle $taskCommand --no-daemon --stacktrace
          fi

      - name: Upload built APK artifact
        uses: actions/upload-artifact@v4
        with:
          name: app-apk-output
          path: |
            **/build/outputs/apk/**/*.apk
          if-no-files-found: error
          retention-days: 7
""".trimIndent()
    }
}
