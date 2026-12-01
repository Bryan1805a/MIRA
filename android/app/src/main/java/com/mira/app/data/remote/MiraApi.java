package com.mira.app.data.remote;

import com.mira.app.data.model.CurrentUserResponse;
import com.mira.app.data.model.LoginRequest;
import com.mira.app.data.model.LogoutRequest;
import com.mira.app.data.model.RefreshRequest;
import com.mira.app.data.model.RegisterRequest;
import com.mira.app.data.model.RegisterResponse;
import com.mira.app.data.model.SessionResponse;
import com.mira.app.data.model.ConversationPageResponse;
import com.mira.app.data.model.ConversationResponse;
import com.mira.app.data.model.CreateConversationRequest;
import com.mira.app.data.model.MessagePageResponse;
import com.mira.app.data.model.RegenerateResponse;
import com.mira.app.data.model.RetryResponse;
import com.mira.app.data.model.SendMessageRequest;
import com.mira.app.data.model.SendMessageResponse;
import com.mira.app.data.model.MemoryCandidateListResponse;
import com.mira.app.data.model.MemorySettingsResponse;
import com.mira.app.data.model.MemoryEvent;
import com.mira.app.data.model.PlaygroundComparison;
import com.mira.app.data.model.StyleProfileResponse;
import com.mira.app.data.model.UpdateMemorySettingsRequest;
import com.mira.app.data.model.UpdateStyleProfileRequest;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.http.Header;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.PUT;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.Part;
import retrofit2.http.POST;
import retrofit2.http.PATCH;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface MiraApi {

    @POST("api/v1/auth/register")
    Call<RegisterResponse> register(@Body RegisterRequest request);

    @POST("api/v1/auth/login")
    Call<SessionResponse> login(@Body LoginRequest request);

    @POST("api/v1/auth/refresh")
    Call<SessionResponse> refresh(@Body RefreshRequest request);

    @POST("api/v1/auth/logout")
    Call<Void> logout(@Body LogoutRequest request);

    @GET("api/v1/me")
    Call<CurrentUserResponse> me();

    @GET("api/v1/conversations")
    Call<ConversationPageResponse> conversations(
            @Query("limit") int limit,
            @Query("cursor") String cursor
    );

    @POST("api/v1/conversations")
    Call<ConversationResponse> createConversation(
            @Body CreateConversationRequest request
    );

    @DELETE("api/v1/conversations/{conversationId}")
    Call<Void> deleteConversation(
            @Path("conversationId") String conversationId
    );

        @GET("api/v1/conversations/{conversationId}/messages")
    Call<MessagePageResponse> messages(
            @Path("conversationId") String conversationId,
            @Query("limit") int limit,
            @Query("cursor") String cursor
    );

    @POST("api/v1/conversations/{conversationId}/messages")
    Call<SendMessageResponse> sendMessage(
            @Path("conversationId") String conversationId,
            @Header("Idempotency-Key") String idempotencyKey,
            @Body SendMessageRequest request
    );

    @Multipart
    @POST("api/v1/conversations/{conversationId}/messages")
    Call<SendMessageResponse> sendImageMessage(
            @Path("conversationId") String conversationId,
            @Header("Idempotency-Key") String idempotencyKey,
            @Part("content") RequestBody content,
            @Part MultipartBody.Part image
    );

    @POST("api/v1/conversations/{conversationId}/responses/{responseId}/retry")
    Call<RetryResponse> retryMessage(
            @Path("conversationId") String conversationId,
            @Path("responseId") String responseId,
            @Header("Idempotency-Key") String idempotencyKey
    );

    @POST("api/v1/conversations/{conversationId}/responses/{responseId}/regenerate")
    Call<RegenerateResponse> regenerateMessage(
            @Path("conversationId") String conversationId,
            @Path("responseId") String responseId,
            @Header("Idempotency-Key") String idempotencyKey
    );

    @GET("api/v1/memory/style")
    Call<StyleProfileResponse> getStyleProfile();

    @GET("api/v1/memory/timeline")
    Call<List<MemoryEvent>> memoryTimeline();

    @POST("api/v1/memory/playground")
    Call<PlaygroundComparison> compareMemory(@Body Map<String, String> request);

    @PUT("api/v1/memory/style")
    Call<StyleProfileResponse> replaceStyleProfile(
            @Body UpdateStyleProfileRequest request
    );

    @PATCH("api/v1/memory/style/settings")
    Call<MemorySettingsResponse> updateMemorySettings(
            @Body UpdateMemorySettingsRequest request
    );

    @DELETE("api/v1/memory/style")
    Call<Void> purgeStyleProfile();

    @GET("api/v1/memory/candidates")
    Call<MemoryCandidateListResponse> listMemoryCandidates();

    @POST("api/v1/memory/candidates/{candidateId}/accept")
    Call<StyleProfileResponse> acceptMemoryCandidate(
            @Path("candidateId") String candidateId
    );

    @POST("api/v1/memory/candidates/{candidateId}/reject")
    Call<Void> rejectMemoryCandidate(
            @Path("candidateId") String candidateId
    );
}
