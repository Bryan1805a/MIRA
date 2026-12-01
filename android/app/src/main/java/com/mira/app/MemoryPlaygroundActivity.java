package com.mira.app;

import android.app.Application;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.tabs.TabLayout;
import com.mira.app.data.ApiCallback;
import com.mira.app.data.MemoryRepository;
import com.mira.app.data.model.PlaygroundComparison;
import com.mira.app.databinding.ActivityMemoryPlaygroundBinding;
import com.mira.app.ui.MarkdownText;
import com.mira.app.ui.RichText;
import com.mira.app.util.MiraTheme;
import com.mira.app.util.WindowInsetsHelper;

public class MemoryPlaygroundActivity extends AppCompatActivity {
    private static final String STATE_TAB = "comparison_tab";
    private ActivityMemoryPlaygroundBinding binding;
    private PlaygroundModel model;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        MiraTheme.apply(this);
        binding = ActivityMemoryPlaygroundBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        WindowInsetsHelper.apply(binding.getRoot());

        model = new ViewModelProvider(this).get(PlaygroundModel.class);
        binding.playgroundToolbar.setNavigationOnClickListener(view -> finish());
        binding.standardResult.resultTitle.setText(R.string.playground_standard);
        binding.standardResult.resultCaption.setText(R.string.playground_standard_caption);
        binding.personalizedResult.resultTitle.setText(R.string.playground_personalized);
        binding.personalizedResult.resultTitle.setTextColor(
                com.google.android.material.color.MaterialColors.getColor(
                        binding.personalizedResult.resultTitle,
                        androidx.appcompat.R.attr.colorPrimary));
        binding.personalizedResult.resultCaption.setText(R.string.playground_personalized_caption);
        binding.useExample.setOnClickListener(view -> {
            binding.playgroundPrompt.setText(R.string.playground_example_prompt);
            binding.playgroundPrompt.setSelection(binding.playgroundPrompt.length());
            binding.promptLayout.setError(null);
        });
        binding.runComparison.setOnClickListener(view -> runComparison());
        if (state != null) {
            binding.comparisonTabs.selectTab(
                    binding.comparisonTabs.getTabAt(state.getInt(STATE_TAB)));
        } else {
            binding.comparisonTabs.selectTab(binding.comparisonTabs.getTabAt(2));
        }
        binding.comparisonTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showSelectedResult(model.state.getValue());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        model.state.observe(this, this::render);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, binding.comparisonTabs.getSelectedTabPosition());
    }

    private void runComparison() {
        String prompt = binding.playgroundPrompt.getText() == null ? ""
                : binding.playgroundPrompt.getText().toString().trim();
        if (prompt.isEmpty()) {
            binding.promptLayout.setError(getString(R.string.playground_missing_prompt));
            return;
        }
        binding.promptLayout.setError(null);
        InputMethodManager keyboard = getSystemService(InputMethodManager.class);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(binding.playgroundPrompt.getWindowToken(), 0);
        }
        binding.playgroundPrompt.clearFocus();
        model.compare(prompt);
    }

    private void render(Result state) {
        binding.runComparison.setEnabled(!state.loading);
        binding.useExample.setEnabled(!state.loading);
        binding.playgroundPrompt.setEnabled(!state.loading);
        binding.comparisonProgress.setVisibility(state.loading ? View.VISIBLE : View.GONE);
        binding.comparisonStatus.setVisibility(state.comparison == null ? View.VISIBLE : View.GONE);
        if (state.loading) {
            binding.comparisonStatus.setText(R.string.playground_running);
        } else if (state.errorResource != 0) {
            binding.comparisonStatus.setText(state.errorResource);
        } else {
            binding.comparisonStatus.setText(R.string.playground_idle);
        }
        binding.comparedPrompt.setVisibility(state.comparison == null ? View.GONE : View.VISIBLE);
        if (state.comparison != null) {
            binding.comparedPrompt.setText(getString(R.string.playground_result_prompt, state.prompt));
            String standard = state.comparison.getStandard();
            String personalized = state.comparison.getPersonalized();
            binding.standardResult.resultText.setText(RichText.render(this, standard));
            binding.personalizedResult.resultText.setText(RichText.render(this, personalized));
            binding.comparisonSummary.setText(getString(R.string.playground_response_lengths,
                    characterCount(standard), characterCount(personalized)));
        }
        showSelectedResult(state);
    }

    private void showSelectedResult(Result state) {
        int tab = binding.comparisonTabs.getSelectedTabPosition();
        boolean hasResult = state != null && state.comparison != null;
        binding.standardResult.getRoot().setVisibility(hasResult && tab != 1 ? View.VISIBLE : View.GONE);
        binding.personalizedResult.getRoot().setVisibility(hasResult && tab != 0 ? View.VISIBLE : View.GONE);
        binding.comparisonSummary.setVisibility(hasResult && tab == 2 ? View.VISIBLE : View.GONE);
    }

    private int characterCount(String answer) {
        String text = MarkdownText.toPlainText(answer);
        return text.codePointCount(0, text.length());
    }

    private static final class Result {
        final boolean loading;
        final String prompt;
        final PlaygroundComparison comparison;
        final int errorResource;

        Result(boolean loading, String prompt, PlaygroundComparison comparison, int errorResource) {
            this.loading = loading;
            this.prompt = prompt;
            this.comparison = comparison;
            this.errorResource = errorResource;
        }
    }

    public static class PlaygroundModel extends AndroidViewModel {
        private final MemoryRepository repository;
        private final MutableLiveData<Result> state =
                new MutableLiveData<>(new Result(false, null, null, 0));

        public PlaygroundModel(Application app) {
            super(app);
            repository = new MemoryRepository(app);
        }

        void compare(String prompt) {
            Result current = state.getValue();
            if (current != null && current.loading) {
                return;
            }
            state.setValue(new Result(true, prompt, null, 0));
            repository.compare(prompt, new ApiCallback<PlaygroundComparison>() {
                @Override
                public void onSuccess(PlaygroundComparison result) {
                    if (result == null || result.getStandard() == null || result.getPersonalized() == null) {
                        onError(null, 502);
                        return;
                    }
                    state.setValue(new Result(false, prompt, result, 0));
                }

                @Override
                public void onError(String message, int statusCode) {
                    state.setValue(new Result(false, prompt, null, errorFor(statusCode)));
                }
            });
        }

        private int errorFor(int statusCode) {
            switch (statusCode) {
                case 0:
                    return R.string.error_unreachable;
                case 400:
                    return R.string.playground_setup_required;
                case 401:
                    return R.string.error_session_expired;
                case 429:
                    return R.string.error_rate_limited;
                default:
                    return R.string.playground_unavailable;
            }
        }
    }
}
