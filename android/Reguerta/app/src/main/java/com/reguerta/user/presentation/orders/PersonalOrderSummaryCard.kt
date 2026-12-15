package com.reguerta.user.presentation.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.reguerta.user.R
import com.reguerta.user.domain.products.ProductMeasureOption
import com.reguerta.user.presentation.formatting.toEuroCurrencyText
import com.reguerta.user.ui.theme.ReguertaThemeTokens

internal data class PersonalOrderSummaryLineUi(
    val productName: String,
    val packagingLine: String,
    val quantityLabel: String,
    val subtotal: Double,
    val note: String? = null,
)

@Composable
internal fun PersonalOrderSummaryProducerCard(
    companyName: String,
    statusLabel: String? = null,
    lines: List<PersonalOrderSummaryLineUi>,
    subtotal: Double,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = companyName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                statusLabel?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f))

            lines.forEach { line ->
                Column(verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs)) {
                    PersonalOrderSummaryLineRow(line = line)
                    line.note?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f))

            Text(
                text = stringResource(R.string.my_order_producer_subtotal_format, subtotal.toEuroCurrencyText()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun PersonalOrderSummaryLineRow(line: PersonalOrderSummaryLineUi) {
    val spacing = ReguertaThemeTokens.spacing
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stackAmounts = maxWidth < 220.dp || LocalDensity.current.fontScale >= 1.3f
        if (stackAmounts) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                PersonalOrderSummaryProductDescription(line = line)
                PersonalOrderSummaryLineAmounts(line = line, modifier = Modifier.fillMaxWidth())
            }
        } else {
            val maximumAmountsWidth = maxWidth * 0.4f
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.Top,
            ) {
                PersonalOrderSummaryProductDescription(line = line, modifier = Modifier.weight(1f))
                PersonalOrderSummaryLineAmounts(line = line, modifier = Modifier.widthIn(max = maximumAmountsWidth))
            }
        }
    }
}

@Composable
private fun PersonalOrderSummaryProductDescription(
    line: PersonalOrderSummaryLineUi,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
    ) {
        Text(
            text = line.productName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = localizedPersonalOrderPackagingLine(
                line.packagingLine,
                singleUnitLabel = stringResource(R.string.my_order_quantity_single),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PersonalOrderSummaryLineAmounts(line: PersonalOrderSummaryLineUi, modifier: Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
    ) {
        Text(
            text = line.quantityLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
        Text(
            text = line.subtotal.toEuroCurrencyText(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

internal fun localizedPersonalOrderPackagingLine(line: String, singleUnitLabel: String): String =
    line.replace(singularPackagingMeasure) { singleUnitLabel }

private val singularPackagingMeasure = Regex(
    pattern = """(?<!\S)1\s+${Regex.escape(ProductMeasureOption.UNIT.abbreviation)}\s*$""",
    option = RegexOption.IGNORE_CASE,
)
