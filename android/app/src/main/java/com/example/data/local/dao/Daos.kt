package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.data.local.entity.AnnouncementEntity
import com.example.data.local.entity.CartItemEntity
import com.example.data.local.entity.CartLineView
import com.example.data.local.entity.ChatEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.OrderEntity
import com.example.data.local.entity.PartnerEntity
import com.example.data.local.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

/** Caché local del catálogo (la fuente es catalogo-service). */
@Dao
abstract class ProductDao {
    /** Más recientes primero. */
    @Query("SELECT * FROM products ORDER BY createdAt DESC, id ASC")
    abstract fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id")
    abstract fun observeById(id: Long): Flow<ProductEntity?>

    @Query("SELECT * FROM products WHERE partnerId = :partnerId ORDER BY createdAt DESC, id ASC")
    abstract fun observeByPartnerId(partnerId: Long): Flow<List<ProductEntity>>

    /** Upsert (no REPLACE): actualizar no debe borrar en cascada el carrito. */
    @Upsert
    abstract suspend fun upsert(product: ProductEntity)

    @Upsert
    abstract suspend fun upsertAll(products: List<ProductEntity>)

    @Query("DELETE FROM products WHERE id NOT IN (:ids)")
    abstract suspend fun deleteAllExcept(ids: List<Long>)

    @Query("DELETE FROM products WHERE id = :id")
    abstract suspend fun deleteById(id: Long)

    /** Deja la tabla igual a la respuesta del servidor. */
    @Transaction
    open suspend fun replaceAll(products: List<ProductEntity>) {
        deleteAllExcept(products.map { it.id })
        upsertAll(products)
    }
}

@Dao
interface CartDao {
    @Query(
        """
        SELECT c.id AS cartId, p.id AS productId, p.title AS title,
               p.price AS price, p.partnerName AS partnerName
        FROM cart_items c
        INNER JOIN products p ON p.id = c.productId
        ORDER BY c.addedAt ASC
        """
    )
    fun observeLines(): Flow<List<CartLineView>>

    /** -1 si la prenda ya estaba en el carrito (índice único + IGNORE). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: CartItemEntity): Long

    @Query("DELETE FROM cart_items WHERE id = :cartId")
    suspend fun deleteById(cartId: Long)

}

@Dao
interface AnnouncementDao {
    @Query("SELECT * FROM announcements ORDER BY id ASC")
    fun observeAll(): Flow<List<AnnouncementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AnnouncementEntity>)

    /** Registra la postulación y descuenta un cupo. Devuelve 0 si no se aplicó. */
    @Query(
        """
        UPDATE announcements
        SET applied = 1, availableSpots = availableSpots - 1, applicationMotivation = :motivation
        WHERE id = :id AND applied = 0 AND availableSpots > 0
        """
    )
    suspend fun markApplied(id: Long, motivation: String): Int

    @Query("SELECT COUNT(*) FROM announcements")
    suspend fun count(): Int
}

@Dao
abstract class ChatDao {
    @Query("SELECT * FROM chats ORDER BY id ASC")
    abstract fun observeChats(): Flow<List<ChatEntity>>

    @Query("SELECT COALESCE(SUM(unreadCount), 0) FROM chats")
    abstract fun observeTotalUnread(): Flow<Int>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC, id ASC")
    abstract fun observeMessages(chatId: Long): Flow<List<MessageEntity>>

    @Query("SELECT id FROM chats WHERE productTitle = :productTitle LIMIT 1")
    abstract suspend fun findIdByProductTitle(productTitle: String): Long?

    @Query("SELECT id FROM chats ORDER BY id ASC LIMIT 1")
    abstract suspend fun firstId(): Long?

    @Insert
    abstract suspend fun insertChat(chat: ChatEntity): Long

    @Insert
    abstract suspend fun insertMessage(message: MessageEntity): Long

    @Insert
    abstract suspend fun insertMessages(messages: List<MessageEntity>)

    @Query("UPDATE chats SET lastMessage = :text, time = :time WHERE id = :chatId")
    abstract suspend fun updateLastMessage(chatId: Long, text: String, time: String)

    @Query("UPDATE chats SET unreadCount = unreadCount + 1 WHERE id = :chatId")
    abstract suspend fun incrementUnread(chatId: Long)

    @Query("SELECT * FROM chats WHERE id = :chatId")
    abstract suspend fun findById(chatId: Long): ChatEntity?

    /** Mensaje entrante: suma un no leído. */
    @Transaction
    open suspend fun receiveMessage(message: MessageEntity) {
        insertMessage(message)
        updateLastMessage(message.chatId, message.text, message.time)
        incrementUnread(message.chatId)
    }

    @Query("UPDATE chats SET unreadCount = 0 WHERE id = :chatId")
    abstract suspend fun markAsRead(chatId: Long)

    @Query("SELECT COUNT(*) FROM chats")
    abstract suspend fun count(): Int

    @Transaction
    open suspend fun sendMessage(message: MessageEntity) {
        insertMessage(message)
        updateLastMessage(message.chatId, message.text, message.time)
    }

    @Transaction
    open suspend fun insertChatWithMessages(chat: ChatEntity, messages: List<MessageEntity>) {
        val chatId = insertChat(chat)
        insertMessages(messages.map { it.copy(chatId = chatId) })
    }
}

/** Caché de la socia con sesión iniciada (la fuente es usuarios-service). */
@Dao
abstract class PartnerDao {
    @Query("SELECT * FROM partners WHERE id = :id")
    abstract fun observeById(id: Long): Flow<PartnerEntity?>

    @Upsert
    abstract suspend fun upsert(partner: PartnerEntity)

    /** Filas antiguas con el mismo correo o RUT romperían los índices únicos. */
    @Query("DELETE FROM partners WHERE (email = :email OR rut = :rut) AND id != :id")
    abstract suspend fun deleteConflicts(id: Long, email: String, rut: String)

    @Transaction
    open suspend fun cache(partner: PartnerEntity) {
        deleteConflicts(partner.id, partner.email, partner.rut)
        upsert(partner)
    }
}

@Dao
abstract class OrderDao {
    @Insert
    abstract suspend fun insert(order: OrderEntity): Long

    @Query("DELETE FROM cart_items")
    abstract suspend fun clearCart()


    /** Pedido y vaciado del carrito en una transacción. */
    @Transaction
    open suspend fun placeOrder(order: OrderEntity): Long {
        val id = insert(order)
        clearCart()
        return id
    }
}
