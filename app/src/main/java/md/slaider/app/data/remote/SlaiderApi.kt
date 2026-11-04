package md.slaider.app.data.remote

import md.slaider.app.data.remote.dto.CategoryDto
import md.slaider.app.data.remote.dto.ProductDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface SlaiderApi {

    @GET("api/categories")
    suspend fun getCategories(): List<CategoryDto>

    @GET("api/categories/{categoryId}/products")
    suspend fun getCategoryProducts(@Path("categoryId") categoryId: String): List<ProductDto>

    @GET("api/products/{productId}")
    suspend fun getProduct(@Path("productId") productId: String): ProductDto

    @GET("api/search")
    suspend fun search(@Query("q") query: String): List<ProductDto>
}
