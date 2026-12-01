package com.mira.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mira.app.data.ApiCallback;
import com.mira.app.data.ConversationRepository;
import com.mira.app.data.MemoryRepository;
import com.mira.app.data.model.ConversationPageResponse;
import com.mira.app.data.model.ConversationResponse;
import com.mira.app.data.model.MemoryCandidateListResponse;
import com.mira.app.data.model.StyleProfileResponse;
import com.mira.app.data.session.TokenStore;
import com.mira.app.databinding.ActivityHomeBinding;
import com.mira.app.databinding.ItemConversationBinding;
import com.mira.app.util.DateFormats;
import com.mira.app.util.MiraTheme;
import com.mira.app.util.WindowInsetsHelper;

import java.util.Calendar;
import java.util.List;

public class HomeActivity extends AppCompatActivity {
    private ActivityHomeBinding binding;
    private MemoryRepository memory;
    private ConversationRepository conversations;
    private int discoveryCount;
    private boolean discoveriesLoaded;
    private boolean dynamicColor;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        dynamicColor = MiraTheme.apply(this);
        binding = ActivityHomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        WindowInsetsHelper.apply(binding.getRoot());

        memory = new MemoryRepository(this);
        conversations = new ConversationRepository(this);
        WorkspaceNavigation.bind(this, binding.workspaceNav.getRoot(), R.id.nav_home);
        binding.accountButton.setOnClickListener(view -> open(R.id.nav_settings));
        binding.homeMemoryStatus.setOnClickListener(view -> open(R.id.nav_memory));
        binding.homeAllChats.setOnClickListener(view -> open(R.id.nav_chats));
        binding.homeNewConversation.setOnClickListener(view ->
                WorkspaceNavigation.newConversation(this, false, null));
        binding.homeImages.setOnClickListener(view ->
                WorkspaceNavigation.newConversation(this, true, null));
        binding.homeLearn.setOnClickListener(view -> quickAction(R.string.workspace_learn_prompt));
        binding.homeCode.setOnClickListener(view -> quickAction(R.string.workspace_code_prompt));
        binding.homeBrainstorm.setOnClickListener(view ->
                quickAction(R.string.workspace_brainstorm_prompt));
        binding.homeAnalyze.setOnClickListener(view -> quickAction(R.string.workspace_analyze_prompt));
        binding.notificationButton.setOnClickListener(view -> refreshDiscoveries(true));
        if (state == null && TokenStore.get(this).hasSession()) {
            open(getIntent().getIntExtra(WorkspaceNavigation.EXTRA_DESTINATION, R.id.nav_home));
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        open(intent.getIntExtra(WorkspaceNavigation.EXTRA_DESTINATION, R.id.nav_home));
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
        renderGreeting();
        refreshWorkspace();
    }

    private void renderGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int greeting = hour < 12 ? R.string.workspace_morning
                : hour < 18 ? R.string.workspace_afternoon : R.string.workspace_evening;
        String name = getSharedPreferences(MiraApplication.PREFS, MODE_PRIVATE)
                .getString(MiraApplication.PREF_DISPLAY_NAME, "");
        binding.homeGreeting.setText(name == null || name.isBlank()
                ? getString(greeting)
                : getString(R.string.workspace_greeting_named, getString(greeting), name.trim()));
    }

    private void refreshWorkspace() {
        memory.getStyle(new ApiCallback<StyleProfileResponse>() {
            @Override
            public void onSuccess(StyleProfileResponse profile) {
                if (isFinishing() || isDestroyed() || profile == null) {
                    return;
                }
                int status = R.string.workspace_memory_active;
                if (!profile.isEnabled()) {
                    status = R.string.workspace_memory_paused;
                } else if (!profile.hasPreferences()) {
                    status = R.string.workspace_memory_ready;
                }
                binding.homeMemoryStatus.setText(status);
            }

            @Override
            public void onError(String message, int statusCode) {
                // The memory shortcut remains available if the status could not load.
            }
        });
        refreshDiscoveries(false);
        conversations.list(null, new ApiCallback<ConversationPageResponse>() {
            @Override
            public void onSuccess(ConversationPageResponse value) {
                if (!isFinishing() && !isDestroyed()) {
                    renderRecent(value.getItems());
                }
            }

            @Override
            public void onError(String message, int statusCode) {
                if (!isFinishing() && !isDestroyed() && binding.homeRecent.getChildCount() == 0) {
                    binding.homeRecentStatus.setText(R.string.workspace_chats_error);
                }
            }
        });
    }

    private void refreshDiscoveries(boolean openOnResult) {
        if (openOnResult) {
            binding.notificationButton.setEnabled(false);
        }
        memory.listCandidates(new ApiCallback<MemoryCandidateListResponse>() {
            @Override
            public void onSuccess(MemoryCandidateListResponse value) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                discoveriesLoaded = value != null;
                discoveryCount = value == null || value.getItems() == null
                        ? 0 : value.getItems().size();
                updateBell();
            }

            @Override
            public void onError(String message, int statusCode) {
                if (!isFinishing() && !isDestroyed()) {
                    discoveriesLoaded = false;
                    discoveryCount = 0;
                    updateBell();
                }
            }

            private void updateBell() {
                binding.notificationDot.setVisibility(discoveryCount > 0 ? View.VISIBLE : View.GONE);
                binding.notificationButton.setContentDescription(discoveryCount > 0
                        ? getString(R.string.workspace_notifications_count, discoveryCount)
                        : getString(R.string.workspace_notifications));
                if (openOnResult) {
                    binding.notificationButton.setEnabled(true);
                    if (hasWindowFocus()) {
                        showNotifications();
                    }
                }
            }
        });
    }

    private void renderRecent(List<ConversationResponse> items) {
        binding.homeRecent.removeAllViews();
        boolean empty = items == null || items.isEmpty();
        binding.homeRecentStatus.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.homeRecentStatus.setText(R.string.drawer_no_chats);
        if (empty) {
            return;
        }

        for (ConversationResponse conversation : items.subList(0, Math.min(3, items.size()))) {
            ItemConversationBinding row = ItemConversationBinding.inflate(
                    getLayoutInflater(), binding.homeRecent, false);
            String title = conversation.getTitle();
            row.titleText.setText(title == null || title.isBlank()
                    ? getString(R.string.untitled_conversation) : title);
            String date = DateFormats.shortDateTime(this, conversation.getUpdatedAt());
            row.updatedText.setText(date);
            row.updatedText.setVisibility(date.isEmpty() ? View.GONE : View.VISIBLE);
            row.getRoot().setOnClickListener(view ->
                    WorkspaceNavigation.openConversation(this, conversation));
            binding.homeRecent.addView(row.getRoot());
        }
    }

    private void showNotifications() {
        if (discoveryCount > 0 && discoveriesLoaded) {
            startActivity(new Intent(this, MemoryActivity.class)
                    .putExtra(MemoryActivity.EXTRA_REVIEW_DISCOVERIES, true));
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.workspace_notifications)
                .setMessage(discoveriesLoaded ? R.string.workspace_notifications_empty
                        : R.string.workspace_notifications_unavailable)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void open(int destination) {
        WorkspaceNavigation.openDestination(this, destination);
    }

    private void quickAction(int prompt) {
        WorkspaceNavigation.newConversation(this, false, getString(prompt).trim() + " ");
    }
}
