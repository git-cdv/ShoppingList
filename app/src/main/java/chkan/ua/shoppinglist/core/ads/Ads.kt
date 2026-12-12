package chkan.ua.shoppinglist.core.ads

import android.app.Activity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import chkan.ua.shoppinglist.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

// Тестовые id — используй, пока разрабатываешь. Боевые подставишь перед релизом.
object AdIds {
    val BANNER: String = BuildConfig.ADMOB_BANNER_UNIT_ID
}

// ---- 1. Согласие (UMP) - на использование персональных данных (НЕ просмотр рекламы). Запускать ДО инициализации/загрузки рекламы, на каждом старте. ----
object Consent {
    fun gather(activity: Activity, onCanRequestAds: () -> Unit) {
        val info: ConsentInformation =
            UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()

        info.requestConsentInfoUpdate(
            activity,
            params,
            {
                // Инфо получено — показываем форму, если она требуется (ЕС/UK/CH).
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    if (info.canRequestAds()) onCanRequestAds()
                }
            },
            { _ ->
                // Обновление не удалось — фолбэк: грузим рекламу, если уже можно.
                if (info.canRequestAds()) onCanRequestAds()
            }
        )
    }
}

// ---- 2. Баннер. remember + lifecycle + destroy — иначе мигает и течёт. ----
@Composable
fun BannerAd(
    adUnitId: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val widthDp = LocalConfiguration.current.screenWidthDp

    val adView = remember {
        AdView(context).apply {
            // Адаптивный «заякоренный» баннер — лучше выглядит и платит, чем фиксированный 320x50.
            setAdSize(
                AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
            )
            this.adUnitId = adUnitId
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) = adView.resume()
            override fun onPause(owner: LifecycleOwner) = adView.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            adView.destroy()
        }
    }

    AndroidView(modifier = modifier.fillMaxWidth(), factory = { adView })
}

// ---- 3. Гейт: баннер показываем только тем, кто НЕ купил «без рекламы». ----
@Composable
fun GatedBanner(
    adsRemoved: Boolean,
    modifier: Modifier = Modifier,
    adUnitId: String = AdIds.BANNER,
) {
    if (!adsRemoved) {
        BannerAd(adUnitId = adUnitId, modifier = modifier)
    }
}

/* ----------------------------------------------------------------------
   ПРИМЕР ПОДКЛЮЧЕНИЯ

   // MainActivity.onCreate:
   //   Consent.gather(this) {
   //       MobileAds.initialize(this) { }   // инициализировать один раз, после согласия
   //       setAdsReady(true)                // твой state, чтобы начать рендерить баннеры
   //   }

   // На экране списков и на экране элементов:
   //   Scaffold(
   //       bottomBar = {
   //           if (adsReady) GatedBanner(adsRemoved = user.hasRemoveAds)
   //       }
   //   ) { padding ->
   //       ListContent(Modifier.padding(padding))
   //   }
   ---------------------------------------------------------------------- */