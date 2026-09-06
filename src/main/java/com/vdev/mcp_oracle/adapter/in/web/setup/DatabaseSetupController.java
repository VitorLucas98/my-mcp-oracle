package com.vdev.mcp_oracle.adapter.in.web.setup;

import com.vdev.mcp_oracle.adapter.in.web.setup.model.OracleSetupForm;
import com.vdev.mcp_oracle.application.port.in.setup.SaveOracleConnectionUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.TestOracleConnectionUseCase;
import com.vdev.mcp_oracle.application.port.out.setup.SetupStateRepositoryPort;
import com.vdev.mcp_oracle.domain.model.ConnectionTestOutcome;
import com.vdev.mcp_oracle.domain.model.OracleConnectionProfile;
import com.vdev.mcp_oracle.domain.model.OracleConnectionType;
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
 * Controller handling Step 1 of the configuration wizard (Oracle Database Setup & Testing).
 */
@Controller
@RequestMapping("/setup/database")
public class DatabaseSetupController {

    private final SaveOracleConnectionUseCase saveOracleConnectionUseCase;
    private final TestOracleConnectionUseCase testOracleConnectionUseCase;
    private final SetupStateRepositoryPort setupStateRepository;

    public DatabaseSetupController(SaveOracleConnectionUseCase saveOracleConnectionUseCase,
                                   TestOracleConnectionUseCase testOracleConnectionUseCase,
                                   SetupStateRepositoryPort setupStateRepository) {
        this.saveOracleConnectionUseCase = Objects.requireNonNull(saveOracleConnectionUseCase, "saveOracleConnectionUseCase must not be null");
        this.testOracleConnectionUseCase = Objects.requireNonNull(testOracleConnectionUseCase, "testOracleConnectionUseCase must not be null");
        this.setupStateRepository = Objects.requireNonNull(setupStateRepository, "setupStateRepository must not be null");
    }

    @GetMapping
    public String showDatabaseForm(Model model) {
        if (!model.containsAttribute("oracleForm")) {
            Optional<OracleConnectionProfile> activeProfile = setupStateRepository.getActiveOracleProfile();
            OracleSetupForm form = activeProfile.map(OracleSetupForm::fromDomainProfile)
                    .orElseGet(OracleSetupForm::new);
            model.addAttribute("oracleForm", form);
        }

        populateModelAttributes(model);
        return "setup/database";
    }

    @PostMapping("/test")
    public String testConnection(@ModelAttribute("oracleForm") OracleSetupForm form,
                                 Model model) {
        Optional<OracleConnectionProfile> existingProfile = setupStateRepository.getActiveOracleProfile();
        Secret existingPassword = existingProfile.map(OracleConnectionProfile::password).orElse(null);

        OracleConnectionProfile candidateProfile = form.toDomainProfile("candidate-test", existingPassword);
        ConnectionTestOutcome outcome = testOracleConnectionUseCase.testConnection(candidateProfile);

        model.addAttribute("oracleForm", form);
        model.addAttribute("testOutcome", outcome);
        populateModelAttributes(model);
        return "setup/database";
    }

    @PostMapping("/save")
    public String saveConnection(@Valid @ModelAttribute("oracleForm") OracleSetupForm form,
                                 BindingResult bindingResult,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        validateConnectionParameters(form, bindingResult);

        if (bindingResult.hasErrors()) {
            populateModelAttributes(model);
            return "setup/database";
        }

        Optional<OracleConnectionProfile> existingProfile = setupStateRepository.getActiveOracleProfile();
        String profileId = existingProfile.map(OracleConnectionProfile::profileId).orElse("oracle-default");
        Secret existingPassword = existingProfile.map(OracleConnectionProfile::password).orElse(null);

        OracleConnectionProfile profile = form.toDomainProfile(profileId, existingPassword);
        saveOracleConnectionUseCase.saveOracleConnection(profile);

        redirectAttributes.addFlashAttribute("successMessage", "Oracle database configuration saved successfully.");
        return "redirect:/setup/llm";
    }

    private void validateConnectionParameters(OracleSetupForm form, BindingResult bindingResult) {
        if (form.getConnectionType() == OracleConnectionType.SERVICE_NAME) {
            if (form.getServiceName() == null || form.getServiceName().isBlank()) {
                bindingResult.rejectValue("serviceName", "NotEmpty", "Service name is required when using Service Name");
            }
        } else if (form.getConnectionType() == OracleConnectionType.SID) {
            if (form.getSid() == null || form.getSid().isBlank()) {
                bindingResult.rejectValue("sid", "NotEmpty", "SID is required when using SID");
            }
        } else if (form.getConnectionType() == OracleConnectionType.DIRECT_URL) {
            if (form.getCustomJdbcUrl() == null || form.getCustomJdbcUrl().isBlank()) {
                bindingResult.rejectValue("customJdbcUrl", "NotEmpty", "Custom JDBC URL is required");
            } else if (!form.getCustomJdbcUrl().trim().startsWith("jdbc:oracle:")) {
                bindingResult.rejectValue("customJdbcUrl", "Pattern", "Custom JDBC URL must start with jdbc:oracle:");
            }
        }

        Optional<OracleConnectionProfile> existingProfile = setupStateRepository.getActiveOracleProfile();
        boolean hasExistingPassword = existingProfile.map(p -> p.password() != null && !p.password().isEmpty()).orElse(false);
        if ((form.getPassword() == null || form.getPassword().isBlank()) && !hasExistingPassword) {
            bindingResult.rejectValue("password", "NotEmpty", "Password is required");
        }
    }

    private void populateModelAttributes(Model model) {
        model.addAttribute("setupState", setupStateRepository.getSetupState());
        model.addAttribute("currentStep", 1);
    }
}
