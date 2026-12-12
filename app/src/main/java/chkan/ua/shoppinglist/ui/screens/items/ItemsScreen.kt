package chkan.ua.shoppinglist.ui.screens.items

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import chkan.ua.core.extensions.firstAsTitle
import chkan.ua.core.models.ListRole
import chkan.ua.core.models.isShared
import chkan.ua.core.models.toListRole
import chkan.ua.domain.Analytics
import chkan.ua.domain.models.Item
import chkan.ua.domain.objects.Editable
import chkan.ua.shoppinglist.R
import chkan.ua.shoppinglist.core.ads.AdIds
import chkan.ua.shoppinglist.core.ads.BannerAd
import chkan.ua.shoppinglist.core.analytics.AnalyticsScreenViewEffect
import chkan.ua.shoppinglist.core.analytics.LocalAnalytics
import chkan.ua.shoppinglist.navigation.ItemsRoute
import chkan.ua.shoppinglist.navigation.LocalNavController
import chkan.ua.shoppinglist.session.SessionState
import chkan.ua.shoppinglist.ui.kit.bottom_sheets.AddItemBottomSheet
import chkan.ua.shoppinglist.ui.kit.bottom_sheets.BottomSheetAction
import chkan.ua.shoppinglist.ui.kit.bottom_sheets.ConfirmBottomSheet
import chkan.ua.shoppinglist.ui.kit.bottom_sheets.EditItemBottomSheet
import chkan.ua.shoppinglist.ui.kit.empty_state.CenteredTextScreen
import chkan.ua.shoppinglist.ui.kit.items.ItemItem
import chkan.ua.shoppinglist.ui.kit.items.ReadyItem
import chkan.ua.shoppinglist.ui.kit.togglers.ToggleShowCompleted
import chkan.ua.shoppinglist.ui.screens.items.ItemsIntent.AddItem
import chkan.ua.shoppinglist.ui.screens.items.ItemsIntent.ClearReadyItems
import chkan.ua.shoppinglist.ui.screens.items.ItemsIntent.DeleteItem
import chkan.ua.shoppinglist.ui.screens.items.ItemsIntent.EditItem
import chkan.ua.shoppinglist.ui.screens.items.ItemsIntent.MarkReady
import chkan.ua.shoppinglist.ui.screens.items.ItemsIntent.MoveToTop
import chkan.ua.shoppinglist.ui.screens.items.ItemsIntent.ShareList
import chkan.ua.shoppinglist.ui.screens.lists.ListsViewModel
import chkan.ua.shoppinglist.ui.theme.ShoppingListTheme
import chkan.ua.shoppinglist.utils.AppEvent
import chkan.ua.shoppinglist.utils.EventBus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemsScreen(
    args: ItemsRoute,
    sessionState: SessionState,
    listsViewModel: ListsViewModel,
    itemsViewModel: ItemsViewModel = hiltViewModel()
) {
    AnalyticsScreenViewEffect("ItemsScreen")
    val context = LocalContext.current
    val navController = LocalNavController.current
    val analytics = LocalAnalytics.current
    val listId = args.listId
    val listTitle = args.listTitle
    val role = args.role.toListRole()

    //confirmShare
    var showConfirmShareBottomSheet by remember { mutableStateOf(false) }
    val confirmShareSheetState = rememberModalBottomSheetState()

    LaunchedEffect(Unit) {
        if (role.isShared) {
            itemsViewModel.observeRemoteItems(listId)
        } else {
            itemsViewModel.observeItems(listId)
        }
        itemsViewModel.saveLastOpenedList(listId, listTitle, role)
    }

    val eventBus: EventBus = itemsViewModel.eventBus

    LaunchedEffect(Unit) {
        eventBus.events.collect { event ->
            when (event) {
                is AppEvent.SharedSuccess -> {
                    showShareLink(context, event.listId)
                    eventBus.consumeEvent()
                    analytics.logEvent("items_shown_share_link")
                }

                AppEvent.GoToBackAfterUnfollow -> {
                    eventBus.consumeEvent()
                    navController.popBackStack()
                }
                null -> {}
            }
        }
    }

    val uiState by itemsViewModel.state.collectAsStateWithLifecycle()
    val isLoading by itemsViewModel.isLoading.collectAsStateWithLifecycle()

    val addItemBottomSheetState by itemsViewModel.addItemBottomSheetState
    val addItemSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showEditBottomSheet by remember { mutableStateOf(false) }
    val editSheetState = rememberModalBottomSheetState()
    var editable by remember { mutableStateOf(Editable()) }
    val scope = rememberCoroutineScope()

    //unfollow list
    var showConfirmUnfollowList by remember { mutableStateOf(false) }
    val confirmUnfollowListState = rememberModalBottomSheetState()

    ItemsScreenContent(
        title = listTitle,
        uiState = uiState,
        isLoading = isLoading,
        sessionState = sessionState,
        handleAddItemSheet = { isShow ->
            itemsViewModel.processAddItemBottomSheetChange(BottomSheetAction.SetIsOpen(isShow))
            if (isShow) {
                scope.launch { addItemSheetState.show() }
            } else {
                scope.launch { addItemSheetState.hide() }
            }
        },
        onDeleteItem = { item -> itemsViewModel.processIntent(DeleteItem(item)) },
        onMarkReady = { item, state ->
            itemsViewModel.processIntent(
                MarkReady(
                    item,
                    state
                )
            )
        },
        goToBack = { navController.popBackStack() },
        clearReadyItems = { itemsViewModel.processIntent(ClearReadyItems(listId)) },
        onEditItem = { edited ->
            editable = edited
            showEditBottomSheet = true
            scope.launch { editSheetState.show() }
        },
        onMoveToTop = { id, position ->
            itemsViewModel.processIntent(
                MoveToTop(
                    id,
                    position
                )
            )
        },
        onUnfollow = {
            showConfirmUnfollowList = true
            scope.launch { confirmUnfollowListState.show() }
        },
        onShowConfirmShare = {
            showConfirmShareBottomSheet = true
            scope.launch { confirmShareSheetState.show() }
        },
        analytics = analytics
    )

    if (addItemBottomSheetState.isOpen) {
        AddItemBottomSheet(
            addItemSheetState,
            listId,
            onDismiss = {
                itemsViewModel.processAddItemBottomSheetChange(
                    BottomSheetAction.SetIsOpen(
                        false
                    )
                )
            },
            addItem = { addedItem ->
                itemsViewModel.processIntent(
                    AddItem(
                        title = addedItem.content.firstAsTitle(),
                        note = addedItem.note
                    )
                )
            }
        )
    }

    if (showEditBottomSheet) {
        EditItemBottomSheet(
            editSheetState,
            onDismiss = { showEditBottomSheet = false },
            onEdit = { edited -> itemsViewModel.processIntent(EditItem(edited)) },
            editable = editable
        )
    }

    if (showConfirmUnfollowList) {
        ConfirmBottomSheet(
            confirmUnfollowListState,
            question = stringResource(id = R.string.sure_unfollow_list),
            onConfirm = {
                scope.launch {
                    listsViewModel.onUnfollow(listId)
                    confirmUnfollowListState.hide()
                    showConfirmUnfollowList = false
                }
            },
            onDismiss = {
                scope.launch {
                    confirmUnfollowListState.hide()
                    showConfirmUnfollowList = false
                }
            }
        )
    }
    if (showConfirmShareBottomSheet) {
        ConfirmBottomSheet(
            confirmShareSheetState,
            question = stringResource(id = R.string.sure_share_list),
            onConfirm = {
                analytics.logEvent("items_confirm_sharing")
                scope.launch {
                    itemsViewModel.processIntent(ShareList(listId))
                    confirmShareSheetState.hide()
                    showConfirmShareBottomSheet = false
                }
            },
            onDismiss = {
                scope.launch {
                    confirmShareSheetState.hide()
                    showConfirmShareBottomSheet = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemsScreenContent(
    title: String,
    uiState: ItemsState,
    sessionState: SessionState,
    handleAddItemSheet: (Boolean) -> Unit,
    onMarkReady: (Item, Boolean) -> Unit,
    onDeleteItem: (Item) -> Unit,
    goToBack: () -> Unit,
    clearReadyItems: () -> Unit,
    onEditItem: (Editable) -> Unit,
    onMoveToTop: (String, Int) -> Unit,
    onUnfollow: () -> Unit,
    onShowConfirmShare: () -> Unit,
    isLoading: Boolean,
    analytics: Analytics? = null
) {
    var showConfirmBottomSheet by remember { mutableStateOf(false) }
    val confirmSheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var isReadyShown by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    if (uiState.role.isShared){
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(24.dp),
                            )
                        } else {
                            Icon(
                                painterResource(R.drawable.ic_share),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                contentDescription = "Share list"
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            when (uiState.role) {
                                ListRole.SHARED_MEMBER -> {
                                    onUnfollow()
                                }

                                ListRole.SHARED_OWNER -> {
                                    showShareLink(context, uiState.listId)
                                    analytics?.logEvent("items_shown_share_link")
                                }

                                ListRole.LOCAL -> {
                                    onShowConfirmShare()
                                }
                            }
                        },
                        modifier = Modifier.padding(end = dimensionResource(R.dimen.inner_padding))
                    ) {
                        val resIcon =
                            if (uiState.role == ListRole.SHARED_MEMBER) R.drawable.ic_unfollow else R.drawable.ic_member_add
                        Icon(
                            painterResource(resIcon),
                            tint = MaterialTheme.colorScheme.onSurface,
                            contentDescription = "Share list"
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { goToBack.invoke() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            contentDescription = "Back"
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    handleAddItemSheet.invoke(true)
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(dimensionResource(id = R.dimen.root_padding))
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Item")
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        bottomBar = {
            if (sessionState.isAdsReady && sessionState.isSubscribed == false) {
                BannerAd(
                    adUnitId = AdIds.BANNER,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        }
    ) { paddingValue ->

        LaunchedEffect(uiState.isEmpty) {
            if (uiState.isEmpty) {
                handleAddItemSheet.invoke(true)
            }
        }

        if (uiState.isEmpty) {
            CenteredTextScreen(stringResource(id = R.string.text_empty_items))
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = paddingValue.calculateBottomPadding() + 100.dp
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = paddingValue.calculateTopPadding(),
                        start = dimensionResource(R.dimen.root_padding),
                        end = dimensionResource(R.dimen.root_padding)
                    )
            ) {
                itemsIndexed(
                    uiState.notReadyItems,
                    key = { _, item -> "nr${item.itemId}" }) { index, item ->
                    ItemItem(
                        text = item.content,
                        note = item.note,
                        modifier = Modifier.animateItem(),
                        onReady = { onMarkReady(item, true) },
                        onDelete = { onDeleteItem(item) },
                        onEdit = {
                            onEditItem(
                                Editable(
                                    item.itemId,
                                    item.content,
                                    note = item.note
                                )
                            )
                        },
                        onMoveToTop = { onMoveToTop(item.itemId, item.position) },
                        isFirst = index == 0,
                        isShared = uiState.role.isShared
                    )
                }

                if (uiState.readyItems.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        ToggleShowCompleted(
                            isShowing = isReadyShown,
                            showText = stringResource(id = R.string.show_completed) + " (${uiState.readyItems.size})",
                            hideText = stringResource(id = R.string.hide_completed) + " (${uiState.readyItems.size})",
                            onToggle = {
                                isReadyShown = it
                            },
                            onClearAll = {
                                showConfirmBottomSheet = true
                                scope.launch { confirmSheetState.show() }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (isReadyShown) {
                    items(uiState.readyItems, key = { "r${it.itemId}" }) { item ->
                        ReadyItem(
                            text = item.content,
                            modifier = Modifier.animateItem(),
                            onNotReady = { onMarkReady.invoke(item, false) },
                            onDeleteItem = { onDeleteItem.invoke(item) })
                    }
                }
            }
        }

        if (showConfirmBottomSheet) {
            ConfirmBottomSheet(
                confirmSheetState,
                question = stringResource(id = R.string.sure_clear_everything),
                onConfirm = {
                    scope.launch {
                        clearReadyItems.invoke()
                        confirmSheetState.hide()
                        showConfirmBottomSheet = false
                    }
                },
                onDismiss = {
                    scope.launch {
                        confirmSheetState.hide()
                        showConfirmBottomSheet = false
                    }
                }
            )
        }
    }
}

fun showShareLink(context: Context, listId: String) {
    val code = "${listId.first()}${listId.last()}$listId"
    val sharedLink =
        "${context.getString(R.string.join_my_list)} https://colistly.web.app/join?code=$code"
    shareLink(context, sharedLink)
}


fun shareLink(context: Context, link: String) {
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, link)
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, context.getString(R.string.share_invitation))
    context.startActivity(shareIntent)
}

@Preview(showBackground = true)
@Composable
fun ItemsScreenContentPreview() {
    ShoppingListTheme {
        ItemsScreenContent(
            "Products",
            uiState = ItemsState(
                listId = "preview_list",
                isEmpty = false,
                notReadyItems = listOf(
                    Item(itemId = "1", content = "Milk", listId = "preview_list", position = 0, note = "2 liters"),
                    Item(itemId = "2", content = "Bread", listId = "preview_list", position = 1),
                    Item(itemId = "3", content = "Eggs", listId = "preview_list", position = 2, note = "10 pcs"),
                    Item(itemId = "4", content = "Apples", listId = "preview_list", position = 3)
                ),
                readyItems = listOf(
                    Item(itemId = "5", content = "Cheese", listId = "preview_list", position = 4, isReady = true),
                    Item(itemId = "6", content = "Coffee", listId = "preview_list", position = 5, isReady = true)
                ),
                role = ListRole.LOCAL
            ),
            sessionState = SessionState(),
            {},
            { _, _ -> },
            {},
            {},
            {},
            {},
            { _, _ -> },
            {},
            {},
            isLoading = false
        )
    }
}