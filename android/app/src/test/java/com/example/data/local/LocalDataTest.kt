package com.example.data.local

import com.example.data.SampleData
import com.example.data.local.dao.AnnouncementDao
import com.example.data.local.dao.ChatDao
import com.example.data.local.entity.PartnerEntity
import com.example.domain.model.Announcement
import com.example.domain.model.Chat
import com.example.domain.model.ChatMessage
import com.example.domain.model.ProductCategories
import com.example.testutil.partner
import com.example.testutil.productEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalDataTest {

    @Test
    fun `mapeos de entidades conservan los datos`() {
        val product = productEntity(id = 3).toDomain()
        assertEquals(3L, product.id)
        assertEquals("Chaqueta Denim", product.title)

        val announcement = Announcement(1, "Feria", "Dic", "Ñuñoa", "Feria", "Desc", "Req", 10, true, applied = true)
        assertEquals(announcement, announcement.toEntity().toDomain())

        val chat = Chat(1, "Laura", "l@c.cl", "Hola", "10:00", "Chaqueta", 2)
        assertEquals(chat, chat.toEntity().toDomain())

        val message = ChatMessage(1, 1, "Laura", true, "Hola", "10:00")
        assertEquals(message, message.toEntity(createdAt = 1).toDomain())

        val partnerEntity = PartnerEntity(1, "Valentina Silva", "11111111-1", "valentina@textilcircular.cl",
            "+56912345678", "Conchalí", "Taller Manos del Telar", memberCode = "TC-001")
        assertEquals(partner(1).copy(memberCode = "TC-001"), partnerEntity.toDomain())
    }

    @Test
    fun `datos de la socia para el perfil`() {
        val partner = partner(id = 7)
        assertEquals("VS", partner.initials)
        // El código lo asigna el servidor; si aún no llega, no se inventa
        assertNull(partner.memberCode)
        assertEquals("Todas", ProductCategories.withAll.first())
    }

    @Test
    fun `el seeder carga anuncios y chats solo si estan vacios`() = runTest {
        val announcementDao = mockk<AnnouncementDao>(relaxUnitFun = true)
        val chatDao = mockk<ChatDao>(relaxUnitFun = true)
        val db = mockk<AppDatabase> {
            every { announcementDao() } returns announcementDao
            every { chatDao() } returns chatDao
        }
        coEvery { announcementDao.count() } returns 0
        coEvery { chatDao.count() } returns 0

        DatabaseSeeder(db).seedIfEmpty()

        coVerify { announcementDao.insertAll(match { it.size == SampleData.sampleAnnouncements.size }) }
        coVerify(exactly = SampleData.sampleChats.size) { chatDao.insertChatWithMessages(any(), any()) }
    }

    @Test
    fun `el seeder no duplica datos`() = runTest {
        val announcementDao = mockk<AnnouncementDao>(relaxUnitFun = true)
        val chatDao = mockk<ChatDao>(relaxUnitFun = true)
        val db = mockk<AppDatabase> {
            every { announcementDao() } returns announcementDao
            every { chatDao() } returns chatDao
        }
        coEvery { announcementDao.count() } returns 3
        coEvery { chatDao.count() } returns 2

        DatabaseSeeder(db).seedIfEmpty()

        coVerify(exactly = 0) { announcementDao.insertAll(any()) }
        coVerify(exactly = 0) { chatDao.insertChatWithMessages(any(), any()) }
    }
}
