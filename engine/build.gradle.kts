plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.kotlin.compiler.embeddable)
    // O plugin do Compose precisa estar no classpath em runtime para ser
    // repassado ao compilador embutido como -Xplugin.
    runtimeOnly(libs.kotlin.compose.compiler.plugin.embeddable)
    // Plugin de serialização: @Serializable e rotas tipadas do Navigation no código do aluno.
    runtimeOnly(libs.kotlin.serialization.compiler.plugin.embeddable)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(kotlin("test"))
    // O plugin do Compose exige o runtime no classpath do código compilado.
    testRuntimeOnly(libs.compose.runtime)
    testRuntimeOnly(libs.kotlinx.serialization.json)
}

tasks.test {
    useJUnitPlatform()
}
