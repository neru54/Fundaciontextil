package com.example.di

import android.content.Context
import com.example.BuildConfig
import com.example.data.local.AppDatabase
import com.example.data.local.DatabaseSeeder
import com.example.data.local.ImageStorage
import com.example.data.local.SessionDataStore
import com.example.data.remote.ApiClient
import com.example.data.repository.AnnouncementRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CartRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.OrderRepository
import com.example.data.repository.ProductRepository

/** Inyección de dependencias manual. */
class AppContainer(context: Context) {

    private val database = AppDatabase.getInstance(context)

    // Microservicios propios (vía API Gateway)
    val productRepository = ProductRepository(
        dao = database.productDao(),
        api = ApiClient.catalogoApi,
        baseUrl = BuildConfig.API_BASE_URL
    )
    val authRepository = AuthRepository(
        partnerDao = database.partnerDao(),
        session = SessionDataStore(context.applicationContext),
        api = ApiClient.usuariosApi,
        tokenHolder = ApiClient.session
    )

    // API externa
    val exchangeRateRepository = ExchangeRateRepository(ApiClient.mindicadorApi)

    // Solo locales
    val cartRepository = CartRepository(database.cartDao())
    val announcementRepository = AnnouncementRepository(database.announcementDao())
    val chatRepository = ChatRepository(database.chatDao())
    val orderRepository = OrderRepository(database.orderDao())
    val imageStorage = ImageStorage(context.applicationContext)

    val databaseSeeder = DatabaseSeeder(database)
}
