// AGP 9 ships built-in Kotlin (bundles KGP 2.2.10 / KSP 2.2.10-2.0.2). These classpath pins
// are the documented way to run a newer Kotlin + KSP than the bundled ones.
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
        classpath("com.google.devtools.ksp:symbol-processing-gradle-plugin:${libs.versions.ksp.get()}")
        // Patched build-time transitives of AGP (Dependabot alerts; see `bouncycastle` in
        // gradle/libs.versions.toml). Gradle keeps the highest version, so these win over AGP's.
        classpath(libs.build.bcprov)
        classpath(libs.build.bcpkix)
        classpath(libs.build.bcutil)
        classpath(libs.build.guava)
        classpath(libs.build.jose4j)
        classpath(libs.build.jdom2)
        classpath(libs.build.commons.lang3)
        classpath(libs.build.httpclient)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}

// Lint resolves its own copy of the Android tools (`androidLintTool`) with the same vulnerable
// transitives, so the pins above are forced on every module configuration too. None of these
// coordinates is in the app's runtime classpath, so the APK is unaffected.
val buildToolPins = listOf(
    libs.build.bcprov, libs.build.bcpkix, libs.build.bcutil, libs.build.guava,
    libs.build.jose4j, libs.build.jdom2, libs.build.commons.lang3, libs.build.httpclient,
).map { it.get().toString() }
allprojects {
    configurations.all {
        resolutionStrategy.force(*buildToolPins.toTypedArray())
    }
}
