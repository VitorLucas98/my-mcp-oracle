package com.vdev.mcp_oracle.adapter.in.web.setup;

import com.vdev.mcp_oracle.adapter.in.web.setup.model.LlmSetupForm;
import com.vdev.mcp_oracle.adapter.out.llm.ProviderDefinitionRegistry;
import com.vdev.mcp_oracle.application.port.in.setup.SaveLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.TestLlmProviderUseCase;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.LlmProviderProfile;
import com.vdev.mcp_oracle.domain.model.LlmTestOutcome;
import com.vdev.mcp_oracle.domain.model.ProviderDefinition;
import com.vdev.mcp_oracle.domain.model.Secret;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Objects;
import java.util.Optional;

/**
 * Controller handling Step 2 of the configuration wizard (LLM Provider Setup & Testing).
 */
@Controller
@RequestMapping("/setup/llm")
public class LlmSetupController {

    private final SaveLlmProviderUseCase saveLlmProviderUseCase;
    private final TestLlmProviderUseCase testLlmProviderUseCase;
    private final SetupStateRepositoryPort setupStateRepository;
    private final ProviderDefinitionRegistry providerDefinitionRegistry;

    public LlmSetupController(SaveLlmProviderUseCase saveLlmProviderUseCase,
                              TestLlmProviderUseCase testLlmProviderUseCase,
                              SetupStateRepositoryPort setupStateRepository,
                              ProviderDefinitionRegistry providerDefinitionRegistry) {
        this.saveLlmProviderUseCase = Objects.requireNonNull(saveLlmProviderUseCase, "saveLlmProviderUseCase must not be null");
        this.testLlmProviderUseCase = Objects.requireNonNull(testLlmProviderUseCase, "testLlmProviderUseCase must not be null");
        this.setupStateRepository = Objects.requireNonNull(setupStateRepository, "setupStateRepository must not be null");
        this.providerDefinitionRegistry = Objects.requireNonNull(providerDefinitionRegistry, "providerDefinitionRegistry must not be null");
    }

    @GetMapping
    public String showLlmForm(Model model) {
        if (!model.containsAttribute("llmForm")) {
            Optional<LlmProviderProfile> activeProfile = setupStateRepository.getActiveLlmProfile();
            LlmSetupForm form = activeProfile.map(LlmSetupForm::fromDomainProfile)
                    .orElseGet(LlmSetupForm::new);
            model.addAttribute("llmForm", form);
        }

        populateModelAttributes(model);
        return "setup/llm";
    }

    @PostMapping("/test")
    public String testLlmProvider(@ModelAttribute("llmForm") LlmSetupForm form,
                                  Model model) {
        Optional<Secret> existingApiKey = setupStateRepository.getActiveLlmApiKey();
        Secret resolvedApiKey = form.toSecretApiKey(existingApiKey.orElse(null));

        LlmProviderProfile candidateProfile = form.toDomainProfile("candidate-test");
        LlmTestOutcome outcome = testLlmProviderUseCase.testLlmProvider(candidateProfile, resolvedApiKey);

        model.addAttribute("llmForm", form);
        model.addAttribute("testOutcome", outcome);
        populateModelAttributes(model);
        return "setup/llm";
    }

    @PostMapping("/save")
    public String saveLlmProvider(@Valid @ModelAttribute("llmForm") LlmSetupForm form,
                                  BindingResult bindingResult,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        validateLlmParameters(form, bindingResult);

        if (bindingResult.hasErrors()) {
            populateModelAttributes(model);
            return "setup/llm";
        }

        Optional<LlmProviderProfile> existingProfile = setupStateRepository.getActiveLlmProfile();
        String profileId = existingProfile.map(LlmProviderProfile::id).orElse("llm-default");
        Optional<Secret> existingApiKey = setupStateRepository.getActiveLlmApiKey();
        Secret resolvedApiKey = form.toSecretApiKey(existingApiKey.orElse(null));

        LlmProviderProfile profile = form.toDomainProfile(profileId);
        saveLlmProviderUseCase.saveLlmProvider(profile, resolvedApiKey);

        redirectAttributes.addFlashAttribute("successMessage", "LLM provider configuration saved successfully.");
        return "redirect:/setup/complete";
    }

    private void validateLlmParameters(LlmSetupForm form, BindingResult bindingResult) {
        if (form.getProviderType() == null) {
            bindingResult.rejectValue("providerType", "NotNull", "Provider type is required");
            return;
        }

        Optional<ProviderDefinition> defOpt = providerDefinitionRegistry.getDefinition(form.getProviderType());
        if (defOpt.isEmpty()) {
            return;
        }

        ProviderDefinition def = defOpt.get();

        if (def.requiresApiKey()) {
            Optional<Secret> existingApiKey = setupStateRepository.getActiveLlmApiKey();
            boolean hasExistingKey = existingApiKey.isPresent() && !existingApiKey.get().isEmpty();
            if ((form.getApiKey() == null || form.getApiKey().isBlank()) && !hasExistingKey) {
                bindingResult.rejectValue("apiKey", "NotEmpty", "API key is required for " + def.displayName());
            }
        }

        if (def.requiresBaseUrl()) {
            if (form.getBaseUrl() == null || form.getBaseUrl().isBlank()) {
                bindingResult.rejectValue("baseUrl", "NotEmpty", "Base URL is required for " + def.displayName());
            } else {
                String trimmedUrl = form.getBaseUrl().trim().toLowerCase();
                if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
                    bindingResult.rejectValue("baseUrl", "Pattern", "Base URL must start with http:// or https://");
                }
            }
        }

        if (def.requiresModel()) {
            if (form.getModelName() == null || form.getModelName().isBlank()) {
                bindingResult.rejectValue("modelName", "NotEmpty", "Model name is required for " + def.displayName());
            }
        }
    }

    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

    private void populateModelAttributes(Model model) {
        model.addAttribute("setupState", setupStateRepository.getSetupState());
        model.addAttribute("providerDefinitions", providerDefinitionRegistry.getAllDefinitions());
        try {
            model.addAttribute("providerDefinitionsJson", objectMapper.writeValueAsString(providerDefinitionRegistry.getAllDefinitions()));
        } catch (Exception e) {
            model.addAttribute("providerDefinitionsJson", "[]");
        }
        model.addAttribute("currentStep", 2);
    }
}
