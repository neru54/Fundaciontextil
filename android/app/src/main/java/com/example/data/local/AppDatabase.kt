package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AnnouncementDao
import com.example.data.local.dao.CartDao
import com.example.data.local.dao.ChatDao
import com.example.data.local.dao.OrderDao
import com.example.data.local.dao.PartnerDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.entity.AnnouncementEntity
import com.example.data.local.entity.CartItemEntity
import com.example.data.local.entity.ChatEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.OrderEntity
import com.example.data.local.entity.PartnerEntity
import com.example.data.local.entity.ProductEntity

@Database(
    entities = [
        ProductEntity::class,
        CartItemEntity::class,
        AnnouncementEntity::class,
        ChatEntity::class,
        MessageEntity::class,
        PartnerEntity::class,
        OrderEntity::class
    ],
    version = 5,
    // El esquema de cada versión queda en app/schemas (JSON) y se prueba en androidTest/MigrationTest
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun cartDao(): CartDao
    abstract fun announcementDao(): AnnouncementDao
    abstract fun chatDao(): ChatDao
    abstract fun partnerDao(): PartnerDao
    abstract fun orderDao(): OrderDao

    companion object {
        private const val DB_NAME = "textil_circular.db"

        /** v1 → v2: socias, pedidos y motivo de postulación, sin perder datos. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `partners` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `rut` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `comuna` TEXT NOT NULL,
                        `workshopName` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `passwordSalt` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_partners_email` ON `partners` (`email`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_partners_rut` ON `partners` (`rut`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `orders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `buyerName` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `comuna` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `total` INTEGER NOT NULL,
                        `itemCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `announcements` ADD COLUMN `applicationMotivation` TEXT")
            }
        }

        /** v2 → v3: id de la socia en cada prenda (sincronización con catalogo-service). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `partnerId` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v3 → v4: una prenda solo puede estar una vez en el carrito.
         * Antes de crear el índice único se borran los duplicados (se conserva el primero agregado).
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "DELETE FROM `cart_items` WHERE `id` NOT IN " +
                        "(SELECT MIN(`id`) FROM `cart_items` GROUP BY `productId`)"
                )
                db.execSQL("DROP INDEX IF EXISTS `index_cart_items_productId`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_cart_items_productId` ON `cart_items` (`productId`)")
            }
        }

        /**
         * v4 → v5: la caché de la socia guarda el código que asigna el servidor (memberCode) y deja de tener
         * las columnas passwordHash/passwordSalt (restos del login local de la v1, siempre vacías).
         * SQLite antes de 3.35 (Android < 14) no tiene DROP COLUMN: se recrea la tabla y se copian los datos.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `partners_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `rut` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `comuna` TEXT NOT NULL,
                        `workshopName` TEXT NOT NULL,
                        `memberCode` TEXT,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT INTO `partners_new` (`id`, `name`, `rut`, `email`, `phone`, `comuna`, `workshopName`, `createdAt`) " +
                        "SELECT `id`, `name`, `rut`, `email`, `phone`, `comuna`, `workshopName`, `createdAt` FROM `partners`"
                )
                db.execSQL("DROP TABLE `partners`")
                db.execSQL("ALTER TABLE `partners_new` RENAME TO `partners`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_partners_email` ON `partners` (`email`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_partners_rut` ON `partners` (`rut`)")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
    }
}
