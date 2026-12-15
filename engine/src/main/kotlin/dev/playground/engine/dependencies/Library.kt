package dev.playground.engine.dependencies

/**
 * Uma biblioteca que vem embutida no playground e que o código do aluno pode usar offline.
 *
 * @property coordinates "grupo:artefato" principal, a que a tela Bibliotecas escreve no `build.gradle.kts`.
 * @property version versão embutida no instalador; é sempre a usada, qualquer que seja a declarada.
 * @property includedByDefault já está no classpath mesmo sem declarar (projetos antigos continuam compilando).
 * @property aliases outras coordenadas aceitas, como a do Android, para o aluno copiar da documentação oficial.
 * @property jarPrefixes começo do nome dos jars da biblioteca; servem para tirá-la do classpath quando não declarada.
 * @property packages pacotes da biblioteca; um `import` deles sem declarar gera uma dica.
 */
data class Library(
    val id: String,
    val coordinates: String,
    val version: String,
    val name: String,
    val description: String,
    val includedByDefault: Boolean,
    val aliases: List<String> = emptyList(),
    val jarPrefixes: List<String> = emptyList(),
    val packages: List<String> = emptyList(),
) {
    /** A linha que declara esta biblioteca: `implementation("grupo:artefato:versão")`. */
    val declaration: String get() = """implementation("$coordinates:$version")"""

    /** Se [coordinates] ("grupo:artefato", sem versão) é esta biblioteca. */
    fun matches(coordinates: String): Boolean = coordinates == this.coordinates || coordinates in aliases
}
