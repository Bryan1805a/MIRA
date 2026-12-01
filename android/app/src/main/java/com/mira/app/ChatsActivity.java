package com.mira.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mira.app.data.ApiCallback;
import com.mira.app.data.ConversationRepository;
import com.mira.app.data.model.ConversationPageResponse;
import com.mira.app.data.model.ConversationResponse;
import com.mira.app.data.session.TokenStore;
import com.mira.app.databinding.ActivityChatsBinding;
import com.mira.app.ui.ConversationAdapter;
import com.mira.app.util.MiraTheme;
import com.mira.app.util.WindowInsetsHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ChatsActivity extends AppCompatActivity {
    private final List<ConversationResponse> conversations = new ArrayList<>();
    private ActivityChatsBinding binding;
    private ConversationRepository repository;
    private ConversationAdapter adapter;
    private String nextCursor;
    private String failedCursor;
    private boolean loading;
    private boolean loadFailed;
    private boolean dynamicColor;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        dynamicColor = MiraTheme.apply(this);
        binding = ActivityChatsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        WindowInsetsHelper.apply(binding.getRoot());
        WorkspaceNavigation.bind(this, binding.workspaceNav.getRoot(), R.id.nav_chats);

        repository = new ConversationRepository(this);
        adapter = new ConversationAdapter(new ConversationAdapter.Listener() {
            @Override
            public void onOpen(ConversationResponse conversation) {
                WorkspaceNavigation.openConversation(ChatsActivity.this, conversation);
            }

            @Override
            public void onDelete(ConversationResponse conversation) {
                confirmDelete(conversation);
            }
        });
        binding.chatsList.setLayoutManager(new LinearLayoutManager(this));
        binding.chatsList.setAdapter(adapter);
        binding.chatsNew.setOnClickListener(view ->
                WorkspaceNavigation.newConversation(this, false, null));
        binding.chatsMore.setOnClickListener(view -> load(loadFailed ? failedCursor : nextCursor));
        binding.chatsSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                render();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (dynamicColor != MiraTheme.usesDynamicColor(this)) {
            recreate();
            return;
        }
        if (!TokenStore.get(this).hasSession()) {
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        load(null);
    }

    private void load(String cursor) {
        if (loading) {
            return;
        }
        loading = true;
        loadFailed = false;
        render();
        repository.list(cursor, new ApiCallback<ConversationPageResponse>() {
            @Override
            public void onSuccess(ConversationPageResponse page) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (cursor == null) {
                    conversations.clear();
                }
                if (page.getItems() != null) {
                    for (ConversationResponse conversation : page.getItems()) {
                        if (conversations.stream().noneMatch(item ->
                                item.getId().equals(conversation.getId()))) {
                            conversations.add(conversation);
                        }
                    }
                }
                nextCursor = page.getNextCursor();
                loading = false;
                render();
            }

            @Override
            public void onError(String message, int statusCode) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                loading = false;
                loadFailed = true;
                failedCursor = cursor;
                render();
            }
        });
    }

    private void render() {
        Editable value = binding.chatsSearch.getText();
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        String query = value == null ? "" : value.toString().trim().toLowerCase(locale);
        List<ConversationResponse> visible = new ArrayList<>();
        for (ConversationResponse conversation : conversations) {
            String title = conversation.getTitle();
            if (query.isEmpty() || (title != null && title.toLowerCase(locale).contains(query))) {
                visible.add(conversation);
            }
        }
        adapter.submitList(visible);
        binding.chatsStatus.setVisibility(visible.isEmpty() || loadFailed ? View.VISIBLE : View.GONE);
        int status = query.isEmpty() ? R.string.drawer_no_chats : R.string.drawer_no_matches;
        if (loading) {
            status = R.string.loading;
        } else if (loadFailed) {
            status = R.string.workspace_chats_error;
        }
        binding.chatsStatus.setText(status);
        binding.chatsMore.setVisibility(loadFailed || nextCursor != null ? View.VISIBLE : View.GONE);
        binding.chatsMore.setText(loadFailed ? R.string.retry : R.string.workspace_load_more);
        binding.chatsMore.setEnabled(!loading);
    }

    private void confirmDelete(ConversationResponse conversation) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_conversation)
                .setMessage(R.string.delete_conversation_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, choice) ->
                        repository.delete(conversation.getId(), new ApiCallback<Void>() {
                            @Override
                            public void onSuccess(Void value) {
                                if (!isFinishing() && !isDestroyed()) {
                                    conversations.removeIf(item ->
                                            item.getId().equals(conversation.getId()));
                                    render();
                                }
                            }

                            @Override
                            public void onError(String message, int statusCode) {
                                if (!isFinishing() && !isDestroyed()) {
                                    new MaterialAlertDialogBuilder(ChatsActivity.this)
                                            .setMessage(message)
                                            .setPositiveButton(android.R.string.ok, null)
                                            .show();
                                }
                            }
                        }))
                .show();
    }
}
