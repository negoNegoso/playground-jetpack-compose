package dev.playground.updater

/** Versão "x.y.z" dos instaladores. Rodando pelo Gradle (sem instalador), a versão é desconhecida. */
data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int =
        compareValuesBy(this, other, AppVersion::major, AppVersion::minor, AppVersion::patch)

    override fun toString() = "$major.$minor.$patch"

    companion object {
        fun parse(text: String?): AppVersion? {
            val parts = text?.trim()?.removePrefix("v")?.split('.') ?: return null
            if (parts.size != 3) return null
            val numbers = parts.map { it.toIntOrNull() ?: return null }
            if (numbers.any { it < 0 }) return null
            return AppVersion(numbers[0], numbers[1], numbers[2])
        }

        /** Versão do app instalado (passada pelo instalador em -Dplayground.version). */
        fun current(): AppVersion? = parse(System.getProperty("playground.version"))
    }
}
