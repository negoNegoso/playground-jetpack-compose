package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme

/**
 * Caixa de resposta da questão dissertativa: rótulo "Sua resposta", campo de várias linhas
 * (no mínimo [AcademicSizes.essayAnswerMinHeight]) e, abaixo, [savedText] (ex.: "Salvo há 1 s
 * em questao-1.md"; null esconde) e [counterText] (ex.: "412 de 20 000 caracteres").
 *
 * [enabled] false (prévia do professor, prova encerrada) não aceita digitação.
 * [fillHeight] true (o pai dá uma altura fixa, ex.: `Modifier.weight(1f)`) estica o campo até ocupar a
 * altura que sobra e deixa "Salvo há…" e o contador sempre no pé, à vista sem rolar. Não usar dentro de
 * uma rolagem vertical: lá a altura é infinita e o campo ficaria sem altura.
 * O componente não decide nada sobre colar: o app bloqueia a cola de fora (modo prova) trocando o
 * `LocalClipboard` em volta dele, como faz com o editor.
 */
@Composable
fun EssayAnswerField(
    value: String,
    onValueChange: (String) -> Unit,
    savedText: String?,
    counterText: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    val extra = AcademicTheme.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs)) {
        Text("Sua resposta", style = MaterialTheme.typography.labelLarge, color = extra.text)
        TextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = MaterialTheme.shapes.medium,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = extra.inputBackground,
                unfocusedContainerColor = extra.inputBackground,
                disabledContainerColor = extra.inputBackground,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                disabledTextColor = extra.textMuted,
                cursorColor = extra.brand,
            ),
            modifier = if (fillHeight) {
                Modifier.fillMaxWidth().weight(1f)
            } else {
                Modifier.fillMaxWidth().heightIn(min = AcademicSizes.essayAnswerMinHeight)
            },
        )
        // Em janela estreita o contador desce para baixo do "Salvo há…".
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(savedText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = extra.textMuted)
            Text(counterText, style = MaterialTheme.typography.bodySmall, color = extra.textMuted)
        }
    }
}
