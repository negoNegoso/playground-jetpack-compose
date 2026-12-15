plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    // Turma simulada (PES-12), compartilhada com os testes do professor e com a tarefa simularTurma.
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(21)
}

// Comunicação professor/alunos pela rede local, sem internet e sem UI.
dependencies {
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.test {
    useJUnitPlatform()
}

// Turma simulada contra um professor de verdade (PES-12, roteiro em docs/desempenho.md):
// ./gradlew :classroom:simularTurma -Pprofessor=192.168.0.10 -Palunos=40 -Pminutos=5
tasks.register<JavaExec>("simularTurma") {
    group = "verification"
    description = "Conecta uma turma simulada a um Playground Professor para medir desempenho."
    classpath = sourceSets["testFixtures"].runtimeClasspath
    mainClass.set("dev.playground.classroom.load.SimularTurmaKt")
    args = listOf(
        providers.gradleProperty("professor").getOrElse("127.0.0.1"),
        providers.gradleProperty("alunos").getOrElse("40"),
        providers.gradleProperty("minutos").getOrElse("5"),
        providers.gradleProperty("intervaloMs").getOrElse("3000"),
    )
}
