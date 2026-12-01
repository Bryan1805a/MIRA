package com.mira.app;

import android.app.Activity;
import android.content.Intent;

import androidx.core.view.ViewCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.mira.app.data.model.ConversationResponse;

final class WorkspaceNavigation {
    static final String EXTRA_DESTINATION = "workspace_destination";

    private WorkspaceNavigation() {
    }

    static void bind(Activity host, BottomNavigationView nav, int selected) {
        // The workspace root already applies the system-bar padding.
        ViewCompat.setOnApplyWindowInsetsListener(nav, (view, insets) -> insets);
        nav.setSelectedItemId(selected);
        nav.setOnItemSelectedListener(item -> {
            int destination = item.getItemId();
            if (destination != selected) {
                if (host instanceof HomeActivity) {
                    openDestination(host, destination);
                } else {
                    host.startActivity(new Intent(host, HomeActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            .putExtra(EXTRA_DESTINATION, destination));
                }
            }
            return destination == selected;
        });
    }

    static void openDestination(Activity host, int destination) {
        if (destination == R.id.nav_chats) {
            host.startActivity(new Intent(host, ChatsActivity.class));
        } else if (destination == R.id.nav_memory) {
            host.startActivity(new Intent(host, MemoryActivity.class));
        } else if (destination == R.id.nav_settings) {
            host.startActivity(new Intent(host, SettingsActivity.class));
        }
    }

    static void openConversation(Activity host, ConversationResponse conversation) {
        host.startActivity(new Intent(host, ChatActivity.class)
                .putExtra(ChatActivity.EXTRA_CONVERSATION_ID, conversation.getId())
                .putExtra(ChatActivity.EXTRA_CONVERSATION_TITLE, conversation.getTitle()));
    }

    static void newConversation(Activity host, boolean images, String draft) {
        host.startActivity(new Intent(host, ChatActivity.class)
                .putExtra(ChatActivity.EXTRA_IMAGES_MODE, images)
                .putExtra(ChatActivity.EXTRA_DRAFT_PROMPT, draft));
    }
}
