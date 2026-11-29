package com.example.data.remote

import com.example.data.remote.dto.IndicadoresDto
import com.example.data.remote.dto.LoginRequest
import com.example.data.remote.dto.PartnerDto
import com.example.data.remote.dto.ProductDto
import com.example.data.remote.dto.ProductRequest
import com.example.data.remote.dto.RegisterRequest
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path

/** usuarios-service, a través del API Gateway (/api/usuarios). */
interface UsuariosApi {

    @POST("api/usuarios/registro")
    suspend fun register(@Body body: RegisterRequest): Response<PartnerDto>

    @POST("api/usuarios/login")
    suspend fun login(@Body body: LoginRequest): Response<PartnerDto>

    @GET("api/usuarios/{id}")
    suspend fun getPartner(@Path("id") id: Long): Response<PartnerDto>
}

/** catalogo-service, a través del API Gateway (/api/productos). */
interface CatalogoApi {

    @GET("api/productos")
    suspend fun getProducts(): Response<List<ProductDto>>

    @POST("api/productos")
    suspend fun createProduct(@Body body: ProductRequest): Response<ProductDto>

    @PUT("api/productos/{id}")
    suspend fun updateProduct(@Path("id") id: Long, @Body body: ProductRequest): Response<ProductDto>

    @DELETE("api/productos/{id}")
    suspend fun deleteProduct(@Path("id") id: Long): Response<Unit>

    @Multipart
    @POST("api/productos/{id}/imagen")
    suspend fun uploadImage(@Path("id") id: Long, @Part image: MultipartBody.Part): Response<ProductDto>
}

/** API externa: indicadores económicos de Chile (https://mindicador.cl). */
interface MindicadorApi {

    @GET("api")
    suspend fun getIndicadores(): Response<IndicadoresDto>
}
