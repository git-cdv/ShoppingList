package chkan.ua.shoppinglist.ui.screens.paywall.data

import android.content.Context
import chkan.ua.domain.Logger
import chkan.ua.shoppinglist.di.ApplicationScope
import chkan.ua.shoppinglist.di.Dispatcher
import chkan.ua.shoppinglist.di.DispatcherType
import com.chkan.billing.domain.BillingRepository
import com.chkan.billing.domain.model.ProductType
import com.chkan.billing.domain.usecase.GetSubscriptionsUseCase
import chkan.ua.shoppinglist.ui.screens.paywall.contracts.PaywallItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Currency
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PaywallCollector @Inject constructor(
    @param:ApplicationContext val context: Context,
    @param:Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
    @param:ApplicationScope private val scope: CoroutineScope,
    private val logger: Logger,
    //private val remoteConfig: RemoteConfigManager,
    private val getSubscriptionsUseCase: GetSubscriptionsUseCase,
    private val billingRepository: BillingRepository
) {

    companion object {
        const val MONTHLY_ID = "nr.monthly.12.50"
        const val YEARLY_ID = "nr.yearly.29.99"
        const val BASE_PAYWALL_ID = "two_boxes_v1"
    }

    private var monthlyPrice: Double = 12.50
    private var yearlyPrice: Double = 29.99
    private var currency: String = "USD"
    //var isReview: Boolean = true
    private var selectedId: String = ""
    private val currencyFormat = NumberFormat.getCurrencyInstance().apply {
        currency = Currency.getInstance("USD")
    }

    var paywallId: String = BASE_PAYWALL_ID

    private val _items = MutableStateFlow(collectPaywallItems())

    fun init() {
        //observeRemoteConfig()
        scope.launch(ioDispatcher) {
            try {
                billingRepository.billingConnectionState.first { it.isSuccess }

                selectedId = YEARLY_ID

                val subsResult = getSubscriptionsUseCase(listOf(MONTHLY_ID, YEARLY_ID), ProductType.SUBS)

                subsResult
                    .onSuccess { subscriptions ->
                        logger.d("PAYWALL", "Subs: ${subscriptions.map { it.productId }}")
                        if (subscriptions.isNotEmpty()) {
                            monthlyPrice = subscriptions[0].price
                            //trialOfferToken = subscriptions[0].offerToken
                            yearlyPrice = subscriptions[1].price
                            currency = subscriptions[0].priceCurrencyCode
                            currencyFormat.currency = Currency.getInstance(currency)
                        }
                    }
                    .onFailure {
                        logger.e(it)
                    }
            } catch (e: Exception) {
                logger.e(e, "PaywallCollector init ERROR:$e")
            }
            _items.update { collectPaywallItems() }
        }
    }

/*    private fun observeRemoteConfig() {
        scope.launch(ioDispatcher) {
            remoteConfig.configState.collect { state ->
                if(state == RemoteConfigManager.ConfigState.Success){
                    isReview = remoteConfig.isLegalEnabled()
                }
            }
        }
    }*/

    fun getItemsFlow() = _items.asStateFlow()

    fun selectItem(selectedId: String) {
        this.selectedId = selectedId
        val list = _items.value
        val updatedList = list.map { it.copy(isSelected = it.id == selectedId) }
        _items.update { updatedList }
    }

    fun getSelectedId() = selectedId

    private fun collectWeeklyOfMonthPrice(priceMonthly: Double): String {
        return try {
            val resultPrice = priceMonthly / 4
            currencyFormat.format(resultPrice)
        } catch (e: Throwable) {
            logger.e(e)
            priceMonthly.toString()
        }
    }

    private fun collectWeeklyOfYearPrice(priceYearly: Double): String {
        return try {
            val resultPrice = priceYearly / 48
            currencyFormat.format(resultPrice)
        } catch (e: Throwable) {
            logger.e(e)
            priceYearly.toString()
        }
    }

    private fun collectDailyOfYearPrice(priceYearly: Double): String? {
        return try {
            val resultPrice = priceYearly / 365.25
            currencyFormat.format(resultPrice)
        } catch (e: Throwable) {
            logger.e(e)
            null
        }
    }

    private fun collectMonthOfYearPrice(priceYearly: Double): String {
        return try {
            val resultPrice = priceYearly / 12
            currencyFormat.format(resultPrice)
        } catch (e: Throwable) {
            logger.e(e)
            priceYearly.toString()
        }
    }

    private fun formatPrice(price: Double): String {
        return try {
            currencyFormat.format(price)
        } catch (e: Throwable) {
            logger.e(e)
            price.toString()
        }
    }

    private fun collectPaywallItems(): List<PaywallItem> {
        return listOf(
            PaywallItem(
                id = MONTHLY_ID,
                isSelected = false,
                price = formatPrice(monthlyPrice)
            ),
            PaywallItem(
                id = YEARLY_ID,
                isSelected = true,
                price = formatPrice(yearlyPrice),
                pricePerMonth = collectMonthOfYearPrice(yearlyPrice),
            )
        )
    }
}