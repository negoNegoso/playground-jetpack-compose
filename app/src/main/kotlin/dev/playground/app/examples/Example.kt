package dev.playground.app.examples

/** Exemplo pronto: vira uma pasta de projeto no workspace. [files] usa caminhos relativos ao projeto. */
data class Example(
    val id: String,
    val title: String,
    val description: String,
    val files: Map<String, String>,
)
