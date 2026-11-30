// Fichier de build racine : les plugins sont déclarés ici et appliqués dans :app
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.google.services) apply false
}
