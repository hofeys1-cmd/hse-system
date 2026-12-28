// Root build configuration for the HSE Management System
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // KSP: plugin marker POM is available but .module metadata is 502 on aliyun mirrors.
    // Using the marker POM directly with metadataSources { pom } avoids the failing .module fetch.
    id("com.google.devtools.ksp") version "2.0.21-1.0.27" apply false
    id("com.google.gms.google-services") version "4.4.2" apply false
}
