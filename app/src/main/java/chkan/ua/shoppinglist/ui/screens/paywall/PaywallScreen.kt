package chkan.ua.shoppinglist.ui.screens.paywall

import android.annotation.SuppressLint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import chkan.ua.shoppinglist.R
import chkan.ua.shoppinglist.core.analytics.LocalAnalytics
import chkan.ua.shoppinglist.ui.kit.buttons.SimpleButton
import chkan.ua.shoppinglist.ui.screens.paywall.data.PaywallEffect
import chkan.ua.shoppinglist.ui.screens.paywall.data.PaywallViewModel
import chkan.ua.shoppinglist.ui.theme.ShoppingListTheme
import chkan.ua.shoppinglist.ui.screens.paywall.contracts.PaywallItem
import chkan.ua.shoppinglist.ui.screens.paywall.contracts.PaywallUiEvent
import kotlinx.serialization.Serializable

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun PaywallScreen(
    onSubscribed: () -> Unit,
    onClose: () -> Unit,
    viewModel: PaywallViewModel
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val analytics = LocalAnalytics.current
    val paywallItems by viewModel.paywallItemsFlow.collectAsState()
    val isLoading by viewModel.loadingState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is PaywallEffect.OnRestoreFailed -> {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.error_restore_purchases_failed_message),
                        actionLabel = null
                    )
                }

                PaywallEffect.OnSubscribed -> {
                    onSubscribed()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        analytics.logEvent("paywall_view")
    }

    PaywallScreenContent(
        isLoading = isLoading,
        snackbarHostState = snackbarHostState,
        list = paywallItems,
        onItemSelected = { viewModel.onUiEvent(PaywallUiEvent.ProductSelected(it)) },
        onSubscribe = { viewModel.onUiEvent(PaywallUiEvent.Subscribe(activity)) },
        onSubscribeRestore = { viewModel.onUiEvent(PaywallUiEvent.SubscribeRestore) },
        onClose = {
            onClose()
            analytics.logEvent("paywall_dismissed")
        }
    )
}

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
private fun PaywallScreenContent(
    list: List<PaywallItem>,
    isLoading: Boolean,
    onItemSelected: (String) -> Unit,
    onSubscribe: () -> Unit,
    onSubscribeRestore: () -> Unit,
    onClose: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val uriHandler = LocalUriHandler.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(color = MaterialTheme.colorScheme.background)
    ) {
        Image(
            painter = painterResource(R.drawable.bg_paywall),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier.align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.Start
        ) {
            val bg = MaterialTheme.colorScheme.background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                bg.copy(alpha = 0.05f),
                                bg.copy(alpha = 0.15f),
                                bg.copy(alpha = 0.3f),
                                bg.copy(alpha = 0.5f),
                                bg.copy(alpha = 0.7f),
                                bg.copy(alpha = 0.85f),
                                bg.copy(alpha = 0.95f),
                                bg
                            )
                        )
                    )
                    .height(80.dp)
            ) { }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Text(
                    text = stringResource(R.string.unlimited_access),
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(20.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column {
                        val items = listOf(
                            Pair(
                                R.drawable.ic_infinity,
                                stringResource(R.string.unlimited_lists)
                            ),
                            Pair(
                                R.drawable.ic_no_ads,
                                stringResource(R.string.no_annoying_ads)
                            )
                        )
                        items.onEachIndexed { index, item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(item.first),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 2.dp, end = 8.dp).size(30.dp)
                                )
                                Text(
                                    text = item.second,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal),
                                    textAlign = TextAlign.Start
                                )
                            }
                            if (index != items.lastIndex) {
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))

                EqualHeightColumn(spacing = 12.dp) {
                    YearlyPlanOption(
                        subtitle = stringResource(
                            R.string.subs_for_n_price_per_year,
                            list[1].price
                        ),
                        perMonthPrice = list[1].pricePerMonth,
                        isSelected = list[1].isSelected,
                        horizontalPadding = 16.dp,
                        onClick = {
                            onItemSelected(list[1].id)
                        }
                    )

                    MonthlyPlanOption(
                        price = list[0].price,
                        isSelected = list[0].isSelected,
                        horizontalPadding = 16.dp,
                        onClick = {
                            onItemSelected(list[0].id)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                SimpleButton(
                    text = stringResource(R.string.continue_text),
                    onClicked = {
                        onSubscribe()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))
                if (isLoading){
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mark),
                            contentDescription = null,
                            tint = Color(0xFF3CA929)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.auto_renewable_cancel_anytime),
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Absolute.Center
                ) {
                    Text(
                        text = stringResource(R.string.terms_of_use),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            uriHandler.openUri("https://readnext-f8d7e.web.app/terms/")
                        })
                    Text(
                        text = stringResource(R.string.restore),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .clickable { onSubscribeRestore() }
                    )
                    Text(
                        text = stringResource(R.string.privacy_policy),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            uriHandler.openUri("https://readnext-f8d7e.web.app/pp/")
                        })
                }

                SnackbarHost(snackbarHostState)
                Spacer(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .height(8.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp,top = 8.dp)
                .clickable {
                    onClose()
                }
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = "",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = stringResource(R.string.close),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
@Preview(showBackground = true, showSystemUi = true)
@Preview(showBackground = true, showSystemUi = true, locale = "fr")
@Preview(showBackground = true, showSystemUi = true, locale = "de")
private fun PaywallPreview() {
    ShoppingListTheme {
        PaywallScreenContent(
            list = listOf(
                PaywallItem(
                    id = "weekly",
                    isSelected = false,
                    price = "$12.50"
                ), PaywallItem(
                    id = "year",
                    isSelected = true,
                    price = "$29.99",
                    pricePerMonth = "$2.49"
                )
            ),
            isLoading = false,
            onItemSelected = {},
            onSubscribe = {},
            onSubscribeRestore = {},
            onClose = {}
        )
    }
}