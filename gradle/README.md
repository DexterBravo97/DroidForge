Gradle is installed by the GitHub Actions workflow using gradle/actions/setup-gradle.
For local Android Studio development, open the project and allow Android Studio to configure Gradle.
A Gradle Wrapper can be generated from a machine with Gradle installed using:

    gradle wrapper --gradle-version 8.9

Commit the generated gradlew, gradlew.bat and gradle/wrapper files if you want wrapper-based local builds.
