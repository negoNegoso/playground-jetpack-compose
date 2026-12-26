plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)
}

// Atualização automática dos apps (internet ou rede da aula), sem UI.
dependencies {
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

// Gera o par de chaves da assinatura das atualizações (uma vez só; ver docs/seguranca.md).
// A privada vai para o arquivo indicado (fora do repositório) e dali para o segredo UPDATE_SIGNING_KEY.
tasks.register<JavaExec>("gerarChaveDeAssinatura") {
    group = "release"
    description = "Gera a chave Ed25519 das atualizações: -Psaida=<arquivo da chave privada>"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("dev.playground.updater.signing.GenerateSigningKeyKt")
    args(providers.gradleProperty("saida").orElse("chave-atualizacao.txt").get())
}
