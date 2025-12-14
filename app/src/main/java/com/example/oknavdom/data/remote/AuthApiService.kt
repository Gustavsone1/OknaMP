package com.example.oknavdom.data.remote

import com.example.oknavdom.domain.model.LoginRequest
import com.example.oknavdom.domain.model.LoginResponse
import com.example.oknavdom.domain.model.SpecificationRequest
import com.example.oknavdom.domain.model.EndDeliveryRequest
import com.example.oknavdom.domain.model.EndDeliveryBackRequest
import com.example.oknavdom.domain.model.SetFileRequest
import com.example.oknavdom.domain.model.UpdateOrderStatusRequest
import com.example.oknavdom.domain.model.GetServiceListRequest
import com.example.oknavdom.domain.model.AddServiceRequest
import com.example.oknavdom.domain.model.AddServiceResponse
import com.example.oknavdom.domain.model.DeleteServiceRequest
import com.example.oknavdom.domain.model.DeleteServiceResponse
import com.example.oknavdom.domain.model.GetUserListRequest
import com.example.oknavdom.domain.model.CrewMemberResponse
import com.example.oknavdom.domain.model.SaveUsersRequest
import com.example.oknavdom.domain.model.SaveUsersResponse
import com.example.oknavdom.domain.model.SetTimeOutRequest
import com.example.oknavdom.domain.model.SetTimeInRequest
import com.example.oknavdom.domain.model.SetTimeResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import okhttp3.ResponseBody

interface AuthApiService {
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun getSpecification(@Body request: SpecificationRequest): Response<ResponseBody>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun endDelivery(@Body request: EndDeliveryRequest): Response<ResponseBody>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun updateOrderStatus(@Body request: UpdateOrderStatusRequest): Response<ResponseBody>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun endDeliveryBack(@Body request: EndDeliveryBackRequest): Response<ResponseBody>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun setFile(@Body request: SetFileRequest): Response<ResponseBody>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun getServiceList(@Body request: GetServiceListRequest): Response<List<String>>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun addService(@Body request: AddServiceRequest): Response<AddServiceResponse>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun deleteService(@Body request: DeleteServiceRequest): Response<DeleteServiceResponse>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun getUserList(@Body request: GetUserListRequest): Response<List<CrewMemberResponse>>
    
    // Резервный вызов для сырых ответов 1С, если контракт меняется
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun getUserListRaw(@Body request: GetUserListRequest): Response<ResponseBody>

    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun saveUsers(@Body request: SaveUsersRequest): Response<SaveUsersResponse>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun setTimeOut(@Body request: SetTimeOutRequest): Response<SetTimeResponse>
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun setTimeIn(@Body request: SetTimeInRequest): Response<SetTimeResponse>
    
    @POST("auth/logout")
    suspend fun logout(): Response<Unit>
}
