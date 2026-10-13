package chkan.ua.data.sources.firestore

import chkan.ua.core.exceptions.ResourceCode
import chkan.ua.core.exceptions.UserMessageException
import chkan.ua.core.models.ListRole
import chkan.ua.data.sources.RemoteDataSource
import chkan.ua.domain.Logger
import chkan.ua.domain.models.Item
import chkan.ua.domain.models.ListItems
import chkan.ua.domain.models.ListSummary
import chkan.ua.domain.objects.Editable
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton


const val collectionPath = "shopping_lists"

private const val FIELD_ID = "id"
private const val FIELD_TITLE = "title"
private const val FIELD_ITEMS = "items"
private const val FIELD_CREATED_BY = "createdBy"
private const val FIELD_CREATED_AT = "createdAt"
private const val FIELD_MEMBERS_IDS = "membersIds"
private const val FIELD_TOTAL_ITEMS = "totalItems"
private const val FIELD_READY_ITEMS = "readyItems"

private const val FIELD_ITEM_ID = "itemId"
private const val FIELD_CONTENT = "content"
private const val FIELD_LIST_ID = "listId"
private const val FIELD_READY = "ready"
private const val FIELD_NOTE = "note"

@Singleton
class FirestoreSourceImpl @Inject constructor (
    private val firestore: FirebaseFirestore,
    private val logger: Logger
) : RemoteDataSource {

    override suspend fun createSharedList(
        userId: String,
        list: ListItems
    ): String {
        val docRef = firestore.collection(collectionPath).document()
        val remoteModel = list.toRemoteModel(userId,docRef.id)
        docRef.set(remoteModel).await()
        return docRef.id
    }

    override fun getAllListsSummaryFlow(userId: String): Flow<List<ListSummary>> {
        return callbackFlow {
            val listenerRegistration = firestore
                .collection(collectionPath)
                .whereArrayContains(FIELD_MEMBERS_IDS, userId)
                .addSnapshotListener { querySnapshot, error ->
                    if (error != null) {
                        logger.e(error, "getAllListsSummaryFlow error: $error")
                        close(error)
                        return@addSnapshotListener
                    }

                    if (querySnapshot != null) {
                        try {
                            val listsSummary = querySnapshot.documents.mapNotNull { document ->
                                val id = document.getString(FIELD_ID) ?: return@mapNotNull null
                                val title = document.getString(FIELD_TITLE) ?: return@mapNotNull null
                                val createdBy = document.getString(FIELD_CREATED_BY) ?: return@mapNotNull null

                                // Теперь просто читаем счетчики, не загружая items!
                                val totalItems = document.getLong(FIELD_TOTAL_ITEMS)?.toInt() ?: 0
                                val readyItems = document.getLong(FIELD_READY_ITEMS)?.toInt() ?: 0

                                ListSummary(
                                    id = id,
                                    title = title,
                                    totalItems = totalItems,
                                    readyItems = readyItems,
                                    isOwner = userId == createdBy
                                )
                            }

                            trySend(listsSummary)
                        } catch (e: Exception) {
                            logger.e(e, "getAllListsSummaryFlow parsing error: $e")
                            close(e)
                        }
                    } else {
                        trySend(emptyList())
                    }
                }

            awaitClose { listenerRegistration.remove() }
        }.flowOn(Dispatchers.IO)
    }

    override fun getListWithItemsFlowById(listId: String): Flow<List<Item>> {
        return callbackFlow {
            val listenerRegistration = firestore
                .collection(collectionPath)
                .document(listId)
                .addSnapshotListener { documentSnapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }

                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        try {
                            val items = documentSnapshot.get(FIELD_ITEMS) as? List<Map<String, Any>>
                            val itemsList = items?.map { itemMap ->
                                Item(
                                    itemId = itemMap[FIELD_ITEM_ID] as? String ?: "",
                                    content = itemMap[FIELD_CONTENT] as? String ?: "",
                                    listId = itemMap[FIELD_LIST_ID] as? String ?: "",
                                    isReady = itemMap[FIELD_READY] as? Boolean ?: false,
                                    note = itemMap[FIELD_NOTE] as? String,
                                )
                            } ?: emptyList()

                            trySend(itemsList)
                        } catch (e: Exception) {
                            close(e)
                        }
                    } else {
                        trySend(emptyList())
                    }
                }

            awaitClose { listenerRegistration.remove() }
        }.flowOn(Dispatchers.IO)
    }

    override suspend fun markItemReady(listId: String, itemId: String, isReady: Boolean) {
        val docRef = firestore.collection(collectionPath).document(listId)

        firestore.runTransaction { transaction ->
            val document = transaction.get(docRef)
            val items = document.get(FIELD_ITEMS) as? List<Map<String, Any>> ?: emptyList()

            // Находим item и проверяем текущее состояние
            val currentItem = items.find { it[FIELD_ITEM_ID] == itemId }
            val currentIsReady = currentItem?.get(FIELD_READY) as? Boolean ?: false

            // Обновляем только если состояние действительно изменилось
            if (currentIsReady != isReady) {
                // Обновляем item в массиве
                val updatedItems = items.map { item ->
                    if (item[FIELD_ITEM_ID] == itemId) {
                        item.toMutableMap().apply {
                            put(FIELD_READY, isReady)
                        }
                    } else item
                }

                // Обновляем счетчик
                val increment = if (isReady) 1L else -1L

                transaction.update(docRef, mapOf(
                    FIELD_ITEMS to updatedItems,
                    FIELD_READY_ITEMS to FieldValue.increment(increment)
                ))
            }
        }.await()
    }

    override suspend fun addItem(item: Item) {
        val docRef = firestore.collection(collectionPath).document(item.listId)

        val updates = mutableMapOf<String, Any>(
            FIELD_ITEMS to FieldValue.arrayUnion(item.toRemoteMap(item.listId)),
            FIELD_TOTAL_ITEMS to FieldValue.increment(1)
        )

        // Если item добавляется как готовый, увеличиваем счетчик
        if (item.isReady) {
            updates[FIELD_READY_ITEMS] = FieldValue.increment(1)
        }

        docRef.update(updates).await()
    }

    override suspend fun deleteItem(listId: String, itemId: String, wasReady: Boolean) {
        val docRef = firestore.collection(collectionPath).document(listId)

        firestore.runTransaction { transaction ->
            val document = transaction.get(docRef)
            val items = document.get(FIELD_ITEMS) as? List<Map<String, Any>> ?: emptyList()

            // Удаляем item из массива
            val updatedItems = items.filter { it[FIELD_ITEM_ID] != itemId }

            val updates = mutableMapOf<String, Any>(
                FIELD_ITEMS to updatedItems,
                FIELD_TOTAL_ITEMS to FieldValue.increment(-1)
            )

            // Если удаленный item был готов, уменьшаем счетчик
            if (wasReady) {
                updates[FIELD_READY_ITEMS] = FieldValue.increment(-1)
            }

            transaction.update(docRef, updates)
        }.await()
    }

    override suspend fun clearReadyItems(listId: String) {
        val docRef = firestore.collection(collectionPath).document(listId)

        firestore.runTransaction { transaction ->
            val document = transaction.get(docRef)
            val items = document.get(FIELD_ITEMS) as? List<Map<String, Any>> ?: emptyList()
            
            val notReadyItems = items.filter { !(it[FIELD_READY] as? Boolean ?: false) }
            val readyItemsCount = items.size - notReadyItems.size

            transaction.update(docRef, mapOf(
                FIELD_ITEMS to notReadyItems,
                FIELD_TOTAL_ITEMS to FieldValue.increment(-readyItemsCount.toLong()),
                FIELD_READY_ITEMS to 0
            ))
        }.await()
    }

    override suspend fun editItem(listId: String, editable: Editable) {
        val docRef = firestore.collection(collectionPath).document(listId)

        firestore.runTransaction { transaction ->
            val document = transaction.get(docRef)
            val items = document.get(FIELD_ITEMS) as? List<Map<String, Any>> ?: emptyList()

            val updatedItems = items.map { existingItem ->
                if (existingItem[FIELD_ITEM_ID] == editable.id) {
                    existingItem.toMutableMap().apply {
                        put(FIELD_CONTENT, editable.title)
                        editable.note?.let { put(FIELD_NOTE, it) }
                    }
                } else existingItem
            }

            transaction.update(docRef, FIELD_ITEMS, updatedItems)
        }.await()
    }

    override suspend fun editList(config: Editable) {
        val docRef = firestore.collection(collectionPath).document(config.id)
        docRef.update(FIELD_TITLE, config.title).await()
    }

    override suspend fun deleteList(listId: String){
        val docRef = firestore.collection(collectionPath).document(listId)
        docRef.delete().await()
    }

    override suspend fun getListWithItemsById(listId: String): ListItems {
        val docRef = firestore.collection(collectionPath).document(listId)
        val document = docRef.get().await()

        if (!document.exists()) throw Exception("Document not found")

        val newListId = UUID.randomUUID().toString().take(6)
        val items = (document.get(FIELD_ITEMS) as? List<Map<String, Any>>)?.map { itemMap ->
            Item(
                itemId = itemMap[FIELD_ITEM_ID] as? String ?: "",
                content = itemMap[FIELD_CONTENT] as? String ?: "",
                listId = newListId,
                isReady = itemMap[FIELD_READY] as? Boolean ?: false,
                note = itemMap[FIELD_NOTE] as? String,
            )
        } ?: emptyList()

        return ListItems(
            id = newListId,
            title = document.getString(FIELD_TITLE) ?: "",
            items = items,
            position = 0,
            role = ListRole.LOCAL
        )
    }

    override suspend fun joinSharedList(userId: String, listId: String) {
        withContext(Dispatchers.IO) {
            try {
                val docRef = firestore.collection(collectionPath).document(listId)
                // Сначала пытаемся прочитать документ
                try {
                    val document = docRef.get().await()
                    if (document.exists()) {
                        // Если смогли прочитать - значит пользователь уже участник
                        throw UserMessageException(ResourceCode.JOINING_USER_ALREADY_MEMBER)
                    }
                } catch (e: FirebaseFirestoreException) {
                    when (e.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                            // Если получили PERMISSION_DENIED при чтении,
                            // значит документ существует, но пользователь не участник
                            try {
                                docRef.update(FIELD_MEMBERS_IDS, FieldValue.arrayUnion(userId)).await()
                            } catch (updateException: FirebaseFirestoreException) {
                                when (updateException.code) {
                                    FirebaseFirestoreException.Code.NOT_FOUND ->
                                        throw UserMessageException(ResourceCode.JOINING_LIST_NOT_FOUND)
                                    else -> throw UserMessageException(ResourceCode.UNKNOWN_ERROR)
                                }
                            }
                        }
                        FirebaseFirestoreException.Code.NOT_FOUND -> {
                            throw UserMessageException(ResourceCode.JOINING_LIST_NOT_FOUND)
                        }
                        else -> throw UserMessageException(ResourceCode.UNKNOWN_ERROR)
                    }
                }
            } catch (e: Exception) {
                if (e is UserMessageException) {
                    throw e
                } else {
                    throw UserMessageException(ResourceCode.UNKNOWN_ERROR, "$e")
                }
            }
        }
    }

    override suspend fun unfollow(userId: String, listId: String) {
        val docRef = firestore.collection(collectionPath).document(listId)
        docRef.update(FIELD_MEMBERS_IDS, FieldValue.arrayRemove(userId)).await()
    }

    private fun ListItems.toRemoteModel(createdBy: String, docRefId: String): HashMap<String, Any> {
        val readyCount = this.items.count { it.isReady }
        return hashMapOf(
            FIELD_ID to docRefId,
            FIELD_TITLE to this.title,
            FIELD_ITEMS to this.items
                .sortedBy { it.position }
                .map { item -> item.toRemoteMap(docRefId) },
            FIELD_CREATED_BY to createdBy,
            FIELD_CREATED_AT to FieldValue.serverTimestamp(),
            FIELD_MEMBERS_IDS to listOf(createdBy),
            FIELD_TOTAL_ITEMS to this.items.size,
            FIELD_READY_ITEMS to readyCount
        )
    }

    private fun Item.toRemoteMap(listId: String): Map<String, Any?> = mapOf(
        FIELD_ITEM_ID to itemId,
        FIELD_CONTENT to content,
        FIELD_LIST_ID to listId,
        FIELD_READY to isReady,
        FIELD_NOTE to note
    )


}