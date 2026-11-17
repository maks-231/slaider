package md.slaider.app.data.cart

import androidx.room.Database
import androidx.room.RoomDatabase
import md.slaider.app.data.local.catalog.CatalogDao
import md.slaider.app.data.local.catalog.CategoryEntity
import md.slaider.app.data.local.catalog.ProductEntity

@Database(
    entities = [CartItemEntity::class, CategoryEntity::class, ProductEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cartDao(): CartDao
    abstract fun catalogDao(): CatalogDao
}
