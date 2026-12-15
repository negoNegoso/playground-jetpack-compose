package dev.playground.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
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
    // Estado de snapshot: se a composição que chamou adaptTo for descartada, volta junto com o layout.
    private var widthClass by mutableStateOf(initialWidth)

    var layout by mutableStateOf(PanelLayout.forWidth(initialWidth))
        private set

    // Observável (snapshot): depois de marcada, a tela passa null ao editor, que não cancela a rolagem por isso.
    private var appliedNavigationId by mutableStateOf(alreadyAppliedNavigationId)

    fun toggle(panel: StudioPanel) { layout = layout.toggle(panel) }

    /** Abre o painel se estiver recolhido (ex.: clicar num erro mostra o editor). */
    fun reveal(panel: StudioPanel) { layout = layout.open(panel) }

    /** Ao mudar de faixa de largura, volta ao padrão dela; dentro da faixa, vale a escolha do aluno. */
    fun adaptTo(newWidth: WindowWidthClass) {
        // Lê sem observar: chamado na composição, não deve invalidá-la só por ler o valor anterior.
        if (newWidth == Snapshot.withoutReadObservation { widthClass }) return
        widthClass = newWidth
        layout = PanelLayout.forWidth(newWidth)
    }

    /** Ida à linha ainda não feita e do arquivo aberto; trocar de aba ou reabrir o editor não a repete. */
    fun pendingNavigation(navigation: EditorNavigation?, activeTab: String?): EditorNavigation? =
        navigation?.takeIf { it.id != appliedNavigationId && it.path == activeTab }

    fun markApplied(navigation: EditorNavigation) { appliedNavigationId = navigation.id }
}
