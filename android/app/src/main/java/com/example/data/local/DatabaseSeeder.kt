package com.example.data.local

import com.example.data.SampleData

/**
 * Carga los datos de ejemplo de las tablas que solo existen en el teléfono.
 * Las prendas y las socias vienen de los microservicios.
 */
class DatabaseSeeder(private val db: AppDatabase) {

    suspend fun seedIfEmpty() {
        val announcementDao = db.announcementDao()
        if (announcementDao.count() == 0) {
            announcementDao.insertAll(SampleData.sampleAnnouncements.map { it.toEntity() })
        }

        val chatDao = db.chatDao()
        if (chatDao.count() == 0) {
            SampleData.sampleChats.forEach { (chat, messages) ->
                val entities = messages.mapIndexed { index, msg -> msg.toEntity(createdAt = index.toLong()) }
                chatDao.insertChatWithMessages(chat.toEntity(), entities)
            }
        }
    }
}
