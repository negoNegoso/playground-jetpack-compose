package dev.playground.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.EditorNavigation

/**
 * Estado visual dos painéis da tela do aluno: quais estão abertos e qual ida à linha
 * do editor já foi feita. Fica na tela (não no ViewModel) porque é só visual e depende
 * da largura da janela.
 */
@Stable
class StudioPanelsState(
    initialWidth: WindowWidthClass,
    /** Ida à linha que já existia quando a tela foi montada: não é repetida. */
    alreadyAppliedNavigationId: Long? = null,
) {
    private var widthClass = initialWidth

    var layout by mutableStateOf(PanelLayout.forWidth(initialWidth))
        private set

    private var appliedNavigationId by mutableStateOf(alreadyAppliedNavigationId)

    fun toggle(panel: StudioPanel) { layout = layout.toggle(panel) }

    /** Abre o painel se estiver recolhido (ex.: clicar num erro mostra o editor). */
    fun reveal(panel: StudioPanel) { layout = layout.open(panel) }

    /** Ao mudar de faixa de largura, volta ao padrão dela; dentro da faixa, vale a escolha do aluno. */
    fun adaptTo(newWidth: WindowWidthClass) {
        if (newWidth == widthClass) return
        widthClass = newWidth
        layout = PanelLayout.forWidth(newWidth)
    }

    /** Ida à linha ainda não feita e do arquivo aberto; trocar de aba ou reabrir o editor não a repete. */
    fun pendingNavigation(navigation: EditorNavigation?, activeTab: String?): EditorNavigation? =
        navigation?.takeIf { it.id != appliedNavigationId && it.path == activeTab }

    fun markApplied(navigation: EditorNavigation) { appliedNavigationId = navigation.id }
}
