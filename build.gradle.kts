// AGP 9 compile le Kotlin lui-même : on ne pose pas le plugin kotlin-android sur le module.
// La ligne kotlin-jvm sert seulement à fixer la version du compilateur Kotlin pour tout le build.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
