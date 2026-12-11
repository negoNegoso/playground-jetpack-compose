package dev.playground.updater

/** Sistema em que o app roda, com o mesmo nome usado nos arquivos de instalador. */
enum class Platform(val id: String, val extension: String) {
    Windows("windows", "msi"),
    Linux("linux", "deb"),
    MacAppleSilicon("macos-apple-silicon", "dmg"),
    MacIntel("macos-intel", "dmg");

    /** Ex.: ComposePlayground-windows.msi */
    fun installerName(app: AppId): String = "${app.fileName}-$id.$extension"

    companion object {
        fun current(
            osName: String = System.getProperty("os.name").orEmpty(),
            arch: String = System.getProperty("os.arch").orEmpty(),
        ): Platform? {
            val os = osName.lowercase()
            return when {
                os.startsWith("windows") -> Windows
                os.startsWith("mac") -> if (arch == "aarch64" || arch == "arm64") MacAppleSilicon else MacIntel
                os.startsWith("linux") -> Linux
                else -> null
            }
        }

        fun fromId(id: String): Platform? = entries.firstOrNull { it.id == id }
    }
}

/** Os dois apps do projeto. */
enum class AppId(val fileName: String) {
    Student("ComposePlayground"),
    Teacher("PlaygroundProfessor"),
}
