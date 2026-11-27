package com.vertexbank.app.data.remote

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * Retrofit description of the Vertex Bank web backend JSON routes.
 * Each route is the JSON twin of an existing servlet of the web app and accepts the
 * SAME form parameter names (e.g. /login -> /api/login with "email" and "pass").
 * The server code for these routes lives in /backend-api of this repository.
 */
interface VertexApi {

    @FormUrlEncoded
    @POST("api/login")
    suspend fun login(
        @Field("email") email: String,
        @Field("pass") password: String
    ): UserResponse

    @FormUrlEncoded
    @POST("api/signup")
    suspend fun signup(
        @Field("username") username: String,
        @Field("email") email: String,
        @Field("name") fullName: String,
        @Field("pass") password: String,
        @Field("tel") phone: String
    ): BasicResponse

    @POST("api/logout")
    suspend fun logout(): BasicResponse

    /** Everything the signed-in customer owns, used to refresh the Room cache. */
    @GET("api/sync")
    suspend fun sync(): SyncResponse

    @FormUrlEncoded
    @POST("api/open-account")
    suspend fun openAccount(
        @Field("account_type") accountType: String,
        @Field("currency") currency: String,
        @Field("initial_deposit") initialDeposit: String,
        @Field("full_name") fullName: String,
        @Field("phone") phone: String,
        @Field("dob") dob: String,
        @Field("nationality") nationality: String,
        @Field("passport_number") passportNumber: String,
        @Field("id_number") idNumber: String,
        @Field("address") address: String,
        @Field("monthly_income") monthlyIncome: String
    ): BasicResponse

    /** action = "update" (accountType, currency) or "close". */
    @FormUrlEncoded
    @POST("api/accounts")
    suspend fun accounts(
        @Field("action") action: String,
        @Field("accountId") accountId: Long,
        @Field("accountType") accountType: String? = null,
        @Field("currency") currency: String? = null
    ): BasicResponse

    @FormUrlEncoded
    @POST("api/deposit")
    suspend fun deposit(
        @Field("account_id") accountId: Long,
        @Field("deposit_method") method: String,
        @Field("amount") amount: String,
        @Field("atm_location") atmLocation: String? = null,
        @Field("paypal_email") paypalEmail: String? = null
    ): BasicResponse

    /** transfer_type = OWN_ACCOUNT | BENEFICIARY | OTHER_BANK (same as TransferServlet). */
    @FormUrlEncoded
    @POST("api/transfer")
    suspend fun transfer(
        @Field("transfer_type") type: String,
        @Field("from_account_id") fromAccountId: Long,
        @Field("amount") amount: String,
        @Field("description") description: String,
        @Field("to_own_account_id") toOwnAccountId: Long? = null,
        @Field("beneficiary_id") beneficiaryId: Long? = null,
        @Field("recipient_account_number") recipientAccountNumber: String? = null,
        @Field("recipient_name") recipientName: String? = null
    ): BasicResponse

    /** action = add | update | delete. */
    @FormUrlEncoded
    @POST("api/beneficiaries")
    suspend fun beneficiaries(
        @Field("action") action: String,
        @Field("beneficiary_id") beneficiaryId: Long? = null,
        @Field("beneficiary_name") name: String? = null,
        @Field("account_number") accountNumber: String? = null,
        @Field("bank_name") bankName: String? = null
    ): BasicResponse

    /** action = apply | block | activate | cancel. */
    @FormUrlEncoded
    @POST("api/cards")
    suspend fun cards(
        @Field("action") action: String,
        @Field("account_id") accountId: Long? = null,
        @Field("card_type") cardType: String? = null,
        @Field("card_id") cardId: Long? = null,
        @Field("application_id") applicationId: Long? = null
    ): BasicResponse

    /** action = contact | password (same as UserProfileServlet). */
    @FormUrlEncoded
    @POST("api/profile")
    suspend fun profile(
        @Field("action") action: String,
        @Field("fullName") fullName: String? = null,
        @Field("email") email: String? = null,
        @Field("phone") phone: String? = null,
        @Field("address") address: String? = null,
        @Field("currentPassword") currentPassword: String? = null,
        @Field("newPassword") newPassword: String? = null,
        @Field("confirmPassword") confirmPassword: String? = null
    ): BasicResponse
}
