package com.mira.app.data;

import android.content.Context;

import com.mira.app.R;
import com.mira.app.data.model.MessagePageResponse;
import com.mira.app.data.model.RegenerateResponse;
import com.mira.app.data.model.RetryResponse;
import com.mira.app.data.model.SendMessageRequest;
import com.mira.app.data.model.SendMessageResponse;
import com.mira.app.data.remote.ApiClient;
import com.mira.app.data.remote.MiraApi;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MessageRepository {

    private static final int PAGE_SIZE = 50;

    private final MiraApi api;
    private final Context context;

    public MessageRepository(Context context) {
        this.context = context;
        this.api = ApiClient.api(context);
    }

    public void list(
            String conversationId,
            String cursor,
            ApiCallback<MessagePageResponse> callback
    ) {
        api.messages(conversationId, PAGE_SIZE, cursor)
                .enqueue(new Callback<MessagePageResponse>() {
                    @Override
                    public void onResponse(
                            Call<MessagePageResponse> call,
                            Response<MessagePageResponse> response
                    ) {
                        MessagePageResponse page = response.body();

                        if (response.isSuccessful() && page != null) {
                            callback.onSuccess(page);
                            return;
                        }

                        callback.onError(
                                ApiErrors.message(context, response),
                                response.code()
                        );
                    }

                    @Override
                    public void onFailure(
                            Call<MessagePageResponse> call,
                            Throwable throwable
                    ) {
                        callback.onError(
                                context.getString(R.string.error_unreachable),
                                0
                        );
                    }
                });
    }

    public void send(
            String conversationId,
            String content,
            String idempotencyKey,
            byte[] photo,
            ApiCallback<SendMessageResponse> callback
    ) {
        Call<SendMessageResponse> request = photo == null
                ? api.sendMessage(conversationId, idempotencyKey, new SendMessageRequest(content))
                : api.sendImageMessage(conversationId, idempotencyKey,
                        RequestBody.create(content, MediaType.get("text/plain; charset=utf-8")),
                        MultipartBody.Part.createFormData("image", "photo.jpg",
                                RequestBody.create(photo, MediaType.get("image/jpeg"))));
        request.enqueue(new Callback<SendMessageResponse>() {
                    @Override
                    public void onResponse(
                            Call<SendMessageResponse> call,
                            Response<SendMessageResponse> response
                    ) {
                        SendMessageResponse body = response.body();

                        if (response.isSuccessful() && body != null) {
                            callback.onSuccess(body);
                            return;
                        }

                        callback.onError(
                                ApiErrors.message(context, response),
                                response.code()
                        );
                    }

                    @Override
                    public void onFailure(
                            Call<SendMessageResponse> call,
                            Throwable throwable
                    ) {
                        callback.onError(
                                context.getString(R.string.error_unreachable),
                                0
                        );
                    }
                });
    }

    public void retry(
            String conversationId,
            String responseId,
            String idempotencyKey,
            ApiCallback<RetryResponse> callback
    ) {
        api.retryMessage(
                        conversationId,
                        responseId,
                        idempotencyKey
                )
                .enqueue(new Callback<RetryResponse>() {
                    @Override
                    public void onResponse(
                            Call<RetryResponse> call,
                            Response<RetryResponse> response
                    ) {
                        RetryResponse body = response.body();

                        if (response.isSuccessful() && body != null) {
                            callback.onSuccess(body);
                            return;
                        }

                        callback.onError(
                                ApiErrors.message(context, response),
                                response.code()
                        );
                    }

                    @Override
                    public void onFailure(
                            Call<RetryResponse> call,
                            Throwable throwable
                    ) {
                        callback.onError(
                                context.getString(R.string.error_unreachable),
                                0
                        );
                    }
                });
    }

    public void regenerate(
            String conversationId,
            String responseId,
            String idempotencyKey,
            ApiCallback<RegenerateResponse> callback
    ) {
        api.regenerateMessage(
                        conversationId,
                        responseId,
                        idempotencyKey
                )
                .enqueue(new Callback<RegenerateResponse>() {
                    @Override
                    public void onResponse(
                            Call<RegenerateResponse> call,
                            Response<RegenerateResponse> response
                    ) {
                        RegenerateResponse body = response.body();

                        if (response.isSuccessful() && body != null) {
                            callback.onSuccess(body);
                            return;
                        }

                        callback.onError(
                                ApiErrors.message(context, response),
                                response.code()
                        );
                    }

                    @Override
                    public void onFailure(
                            Call<RegenerateResponse> call,
                            Throwable throwable
                    ) {
                        callback.onError(
                                context.getString(R.string.error_unreachable),
                                0
                        );
                    }
                });
    }
}
