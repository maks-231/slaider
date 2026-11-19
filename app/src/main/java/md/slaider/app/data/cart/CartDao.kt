package md.slaider.app.data.cart

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CartDao {

    @Query("SELECT * FROM cart_items ORDER BY productId")
    fun observeAll(): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items WHERE productId = :productId LIMIT 1")
    suspend fun find(productId: String): CartItemEntity?

    @Upsert
    suspend fun upsert(item: CartItemEntity)

    @Delete
    suspend fun delete(item: CartItemEntity)

    @Query("DELETE FROM cart_items WHERE productId = :productId")
    suspend fun deleteById(productId: String)

    @Query("DELETE FROM cart_items")
    suspend fun clear()

    // Used to make the local cache exactly mirror a server response in one
    // write — e.g. after a login merge or a mutate-then-refetch sync.
    @Transaction
    suspend fun replaceAll(items: List<CartItemEntity>) {
        clear()
        items.forEach { upsert(it) }
    }
}
