package md.slaider.app.data.remote

import md.slaider.app.data.remote.dto.CartItemOutDto
import md.slaider.app.data.remote.dto.CartSetQuantityRequestDto
import md.slaider.app.data.remote.dto.CategoryDto
import md.slaider.app.data.remote.dto.LoginRequestDto
import md.slaider.app.data.remote.dto.OrderCreateRequestDto
import md.slaider.app.data.remote.dto.OrderOutDto
import md.slaider.app.data.remote.dto.ProductDto
import md.slaider.app.data.remote.dto.ProfileUpdateRequestDto
import md.slaider.app.data.remote.dto.RegisterRequestDto
import md.slaider.app.data.remote.dto.TokenResponseDto
import md.slaider.app.data.remote.dto.UserDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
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

    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequestDto): TokenResponseDto

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequestDto): TokenResponseDto

    @GET("api/auth/me")
    suspend fun getMe(): UserDto

    @PUT("api/auth/me")
    suspend fun updateProfile(@Body request: ProfileUpdateRequestDto): UserDto

    @DELETE("api/auth/me")
    suspend fun deactivateAccount()

    @GET("api/wishlist")
    suspend fun getWishlist(): List<ProductDto>

    @POST("api/wishlist/{productId}")
    suspend fun addToWishlist(@Path("productId") productId: String)

    @DELETE("api/wishlist/{productId}")
    suspend fun removeFromWishlist(@Path("productId") productId: String)

    @POST("api/orders")
    suspend fun createOrder(@Body request: OrderCreateRequestDto): OrderOutDto

    @GET("api/orders")
    suspend fun getOrders(): List<OrderOutDto>

    @GET("api/orders/{orderId}")
    suspend fun getOrder(@Path("orderId") orderId: Int): OrderOutDto

    @GET("api/cart")
    suspend fun getCart(): List<CartItemOutDto>

    @PUT("api/cart/{productId}")
    suspend fun setCartItemQuantity(
        @Path("productId") productId: String,
        @Body request: CartSetQuantityRequestDto,
    ): List<CartItemOutDto>

    @DELETE("api/cart")
    suspend fun clearCart()
}
