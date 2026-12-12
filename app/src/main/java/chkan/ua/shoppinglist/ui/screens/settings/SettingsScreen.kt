package chkan.ua.shoppinglist.ui.screens.settings

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import chkan.ua.shoppinglist.R
import chkan.ua.shoppinglist.ui.theme.ShoppingListTheme
import com.chkan.readnext.ui.screens.settings.SettingCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingScreen(
    isSubscribed: Boolean,
    onClose: () -> Unit = {},
    onShowPaywall: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { paddingValue ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = paddingValue.calculateTopPadding())
        ) {
            SettingCard(
                idResString = R.string.terms_of_use,
                idResIcon = R.drawable.ic_lock,
                onClick = {
                    uriHandler.openUri("https://colistly.web.app/terms/")
                })
            Spacer(modifier = Modifier.height(8.dp))
            SettingCard(
                idResString = R.string.privacy_policy,
                idResIcon = R.drawable.ic_shield,
                onClick = {
                    uriHandler.openUri("https://colistly.web.app/pp/")
                })
            Spacer(modifier = Modifier.height(8.dp))
            SettingCard(
                idResString = R.string.contact_us,
                idResIcon = R.drawable.ic_question,
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = "mailto:chkan.dv@gmail.com?subject=Colistly".toUri()
                    }
                    context.startActivity(intent)
                })
            if(!isSubscribed){
                Spacer(modifier = Modifier.height(8.dp))
                SettingCard(
                    idResString = R.string.remove_ads,
                    idResIcon = R.drawable.ic_premium,
                    onClick = {
                        onShowPaywall()
                    })
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SettingPreview() {
    ShoppingListTheme {
        SettingScreen(
            isSubscribed = false,
            onClose = {},
            onShowPaywall = {}
        )
    }
}
