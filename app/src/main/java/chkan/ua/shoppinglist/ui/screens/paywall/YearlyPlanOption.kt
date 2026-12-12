package chkan.ua.shoppinglist.ui.screens.paywall

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chkan.ua.shoppinglist.R
import chkan.ua.shoppinglist.ui.theme.ShoppingListTheme

@Composable
fun YearlyPlanOption(
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    horizontalPadding: Dp = 48.dp,
    perMonthPrice: String? = null,
) {
    val backgroundColor = MaterialTheme.colorScheme.secondaryContainer
    val titleStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal)
    val badgeStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .padding(horizontal = horizontalPadding)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(164f / 364f)
                .height(24.dp)
                .background(MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(bottomEnd = 11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.save_percent, "80%").uppercase(),
                color = MaterialTheme.colorScheme.onPrimary,
                style = badgeStyle,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = badgeStyle.fontSize),
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        Row(
            modifier = Modifier
                .padding(start = 16.dp, bottom = 8.dp)
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.yearly_plan),
                    style = titleStyle,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = titleStyle.fontSize)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }
            perMonthPrice?.let {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = perMonthPrice,
                        style = titleStyle,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.per_month),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            RadioButton(
                selected = isSelected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = MaterialTheme.colorScheme.primary,
                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            )
        }
    }
}

@Preview(heightDp = 640, widthDp = 360, backgroundColor = 0xFFFFFFF, showBackground = true)
@Composable
private fun SubscriptionOptionPreview() {
    ShoppingListTheme {
        Box(contentAlignment = Alignment.Center, modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)){
            YearlyPlanOption(
                subtitle = "$29.99 per year",
                perMonthPrice = "$2.49",
                isSelected = false,
                onClick = {  }
            )
        }
    }
}