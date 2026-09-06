package com.vdev.mcp_oracle.adapter.in.web.setup;

import com.vdev.mcp_oracle.application.port.in.setup.CompleteSetupUseCase;
import com.vdev.mcp_oracle.application.port.in.setup.GetSetupStatusUseCase;
import com.vdev.mcp_oracle.domain.model.SetupState;
import com.vdev.mcp_oracle.domain.model.SetupSummary;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Objects;

/**
 * Controller handling root navigation redirects, the setup completion dashboard,
 * and final setup activation into the READY state.
 */
@Controller
public class SetupCompletionController {

    private final GetSetupStatusUseCase getSetupStatusUseCase;
    private final CompleteSetupUseCase completeSetupUseCase;

    public SetupCompletionController(GetSetupStatusUseCase getSetupStatusUseCase,
                                     CompleteSetupUseCase completeSetupUseCase) {
        this.getSetupStatusUseCase = Objects.requireNonNull(getSetupStatusUseCase, "getSetupStatusUseCase must not be null");
        this.completeSetupUseCase = Objects.requireNonNull(completeSetupUseCase, "completeSetupUseCase must not be null");
    }

    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/setup";
    }

    @GetMapping("/setup")
    public String setupEntry() {
        SetupState state = getSetupStatusUseCase.getSetupState();
        return switch (state) {
            case NOT_CONFIGURED -> "redirect:/setup/database";
            case DATABASE_CONFIGURED -> "redirect:/setup/llm";
            case LLM_CONFIGURED, READY -> "redirect:/setup/complete";
        };
    }

    @GetMapping("/setup/complete")
    public String setupComplete(Model model,
                                @RequestParam(value = "finished", required = false, defaultValue = "false") boolean finished) {
        SetupSummary summary = getSetupStatusUseCase.getSetupSummary();
        SetupState state = getSetupStatusUseCase.getSetupState();

        model.addAttribute("summary", summary);
        model.addAttribute("setupState", state);
        model.addAttribute("finished", finished);

        return "setup/complete";
    }

    @PostMapping("/setup/finish")
    public String finishSetup() {
        completeSetupUseCase.completeSetup();
        return "redirect:/setup/complete?finished=true";
    }
}
