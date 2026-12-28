pluginManagement {
    // در GitHub Actions مخازن رسمی گوگل مستقیم در دسترس‌اند و سریع‌ترند.
    val onCi = System.getenv("GITHUB_ACTIONS") == "true"
    repositories {
        if (onCi) {
            google()
            mavenCentral()
            gradlePluginPortal()
        }
        // Tencent Nexus mirrors google+central+gradle-plugin with full Gradle module metadata.
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        if (!onCi) {
            // Official repositories as fallback.
            gradlePluginPortal()
            mavenCentral()
            google()
        }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    val onCi = System.getenv("GITHUB_ACTIONS") == "true"
    repositories {
        if (onCi) {
            google()
            mavenCentral()
        }
        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        if (!onCi) {
            mavenCentral()
            google()
        }
    }
}

rootProject.name = "HseSystem"
include(":app")
