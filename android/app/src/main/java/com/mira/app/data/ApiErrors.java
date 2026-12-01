package com.mira.app.data;

import android.content.Context;

import com.google.gson.Gson;
import com.mira.app.R;
import com.mira.app.data.model.ApiError;

import okhttp3.ResponseBody;
import retrofit2.Response;

public final class ApiErrors {

    private static final Gson GSON = new Gson();

    private ApiErrors() {
    }

    public static String message(Response<?> response) {
        ApiError error = read(response);
        if (error != null && error.getMessage() != null
                && !error.getMessage().isBlank()) {
            return error.getMessage();
        }
        return "Request failed (" + response.code() + ").";
    }

    public static String message(Context context, Response<?> response) {
        if (!"vi".equals(context.getResources().getConfiguration()
                .getLocales().get(0).getLanguage())) {
            return message(response);
        }

        ApiError error = read(response);
        String code = error == null || error.getError() == null
                ? "" : error.getError();

        switch (code) {
            case "invalid_request":
            case "invalid_registration":
            case "malformed_request":
                return context.getString(R.string.error_invalid_request);
            case "invalid_credentials":
                return context.getString(R.string.error_invalid_credentials);
            case "authentication_required":
                return context.getString(R.string.error_session_expired);
            case "email_already_registered":
                return context.getString(R.string.error_email_taken);
            case "resource_not_found":
                return context.getString(R.string.error_not_found);
            case "rate_limited":
                return context.getString(R.string.error_rate_limited);
            case "version_conflict":
            case "idempotency_conflict":
                return context.getString(R.string.error_conflict);
            default:
                return context.getString(R.string.error_request_failed, response.code());
        }
    }

    private static ApiError read(Response<?> response) {
        try (ResponseBody body = response.errorBody()) {
            if (body != null) {
                return GSON.fromJson(body.charStream(), ApiError.class);
            }
        } catch (Exception ignored) {
            // Fall through to the generic message.
        }
        return null;
    }
}
