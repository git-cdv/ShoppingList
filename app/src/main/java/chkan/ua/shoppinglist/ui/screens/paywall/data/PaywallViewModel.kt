package chkan.ua.shoppinglist.ui.screens.paywall.data

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import chkan.ua.core.exceptions.ResourceCode
import chkan.ua.core.exceptions.UserMessageException
import chkan.ua.domain.Analytics
import chkan.ua.domain.Logger
import chkan.ua.shoppinglist.core.services.ErrorHandler
import chkan.ua.shoppinglist.di.ApplicationScope
import com.chkan.billing.domain.error.PurchasesError
import com.chkan.billing.domain.error.PurchasesException
import com.chkan.billing.domain.error.toPurchasesException
import com.chkan.billing.domain.model.ProductType
import com.chkan.billing.domain.usecase.RestorePurchaseUseCase
import com.chkan.billing.domain.usecase.SubscriptionPurchaseUseCase
import com.chkan.billing.service.SubscriptionState
import com.chkan.billing.service.SubscriptionStateManager
import chkan.ua.shoppinglist.ui.screens.paywall.contracts.PaywallUiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class PaywallViewModel @Inject constructor(
    @param:ApplicationScope private val applicationScope: CoroutineScope,
    private val paywallCollector: PaywallCollector,
    private val purchaseUseCase: SubscriptionPurchaseUseCase,
    private val restoreUseCase: RestorePurchaseUseCase,
    private val subscriptionStateManager: SubscriptionStateManager,
    private val logger: Logger,
    private val errorHandler: ErrorHandler,
    private val analytics: Analytics,
) : ViewModel() {
    private val _effect: Channel<PaywallEffect> = Channel()
    val effect = _effect.receiveAsFlow()

    private val _loadingState = MutableStateFlow(false)
    val loadingState = _loadingState.asStateFlow()

    init {
        observeSubscriptionErrorState()
        observeIsSubscribed()
    }

    private var purchasesJob: Job? = null
    private var restoreJob: Job? = null
    private var selectedProductId: String? = null

    val paywallItemsFlow = paywallCollector.getItemsFlow()

    fun getPaywallId() = paywallCollector.paywallId

    fun onUiEvent(event: PaywallUiEvent) {
        when (event) {
            is PaywallUiEvent.ProductSelected -> {
                paywallCollector.selectItem(event.id)
                analytics.logEvent("plan_selected", mapOf(
                    "plan" to event.id
                ))
            }
            is PaywallUiEvent.Subscribe -> onSubscribe(event.activity)
            PaywallUiEvent.SubscribeRestore -> onSubscribeRestore()
        }
    }

    fun onSubscribe(activity: Activity) {
        val productId = paywallCollector.getSelectedId()
        selectedProductId = productId
        analytics.logEvent("purchase_initiated", mapOf("plan" to productId))

        if (purchasesJob?.isActive == true) {
            return
        }
        _loadingState.update { true }
        purchasesJob = applicationScope.launch {
            try {
                purchaseUseCase.purchase(activity, productId, ProductType.SUBS)
            } catch (e: Throwable) {
                _loadingState.update { false }
                Timber.e(e)
                logPurchaseFailed(e, productId)
                if (e is PurchasesException) {
                    handleError(e)
                }
            }
        }
    }

    private fun observeSubscriptionErrorState() {
        viewModelScope.launch(Dispatchers.IO) {
            subscriptionStateManager.subscriptionErrorState.collect { state ->
                state?.let { t ->
                    _loadingState.update { false }
                    logPurchaseFailed(t, selectedProductId ?: "")
                }
            }
        }
    }

    // reason — код из PurchasesError (enum.name не меняется при обфускации R8), текст ошибки отдельным параметром
    private fun logPurchaseFailed(t: Throwable, plan: String) {
        analytics.logEvent("purchase_failed", mapOf(
            "plan" to plan,
            "paywall_id" to getPaywallId(),
            "reason" to t.toPurchasesException().error.name,
            "error_message" to (t.message?.take(100) ?: "No message"),
        ))
    }

    private fun handleError(e: PurchasesException) {
        if (e.error == PurchasesError.ProductAlreadyPurchasedError) {
            onSubscribeRestore()
        }
        if (e.error == PurchasesError.NetworkError) {
            errorHandler.handle(UserMessageException(ResourceCode.NO_INTERNET_CONNECTION))
        }
        if (e.error != PurchasesError.PurchaseCancelledError){
            errorHandler.handle(UserMessageException(ResourceCode.PURCHASE_UNAVAILABLE))
        }
    }

    private fun observeIsSubscribed() {
        viewModelScope.launch {
            subscriptionStateManager.subscriptionState.collect { state ->
                logger.d("PAYWALL_VM", "subscriptionState: $state")
                when (state) {
                    is SubscriptionState.NewPurchase -> {
                        _loadingState.update { false }
                        selectedProductId?.let {
                            analytics.logEvent("purchase_success", mapOf(
                                "plan" to it
                            ))
                        }
                        _effect.trySend(PaywallEffect.OnSubscribed)
                    }
                    else -> {}
                }
            }
        }
    }

    fun onSubscribeRestore() {
        if (restoreJob?.isActive == true) {
            return
        }
        restoreJob = viewModelScope.launch {
            restoreUseCase()
                .onSuccess {
                    _effect.trySend(PaywallEffect.OnSubscribed)
                }
                .onFailure {
                    _effect.trySend(PaywallEffect.OnRestoreFailed)
                }
        }
    }
}

sealed interface PaywallEffect {
    data object OnRestoreFailed : PaywallEffect
    data object OnSubscribed : PaywallEffect
}