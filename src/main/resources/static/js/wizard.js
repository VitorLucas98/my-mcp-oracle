/**
 * Oracle MCP Server Configuration Wizard Client Scripts
 */
document.addEventListener('DOMContentLoaded', () => {
    initConnectionTypeToggles();
    initLlmProviderToggles();
});

/**
 * Step 1: Database Connection Type Switcher
 */
function initConnectionTypeToggles() {
    const radioInputs = document.querySelectorAll('input[name="connectionType"]');
    if (!radioInputs || radioInputs.length === 0) {
        return;
    }

    const hostPortGroup = document.getElementById('group-host-port');
    const serviceNameGroup = document.getElementById('group-service-name');
    const sidGroup = document.getElementById('group-sid');
    const customUrlGroup = document.getElementById('group-custom-url');

    function updateFields(selectedType) {
        if (!selectedType) return;

        if (selectedType === 'DIRECT_URL') {
            if (hostPortGroup) hostPortGroup.style.display = 'none';
            if (serviceNameGroup) serviceNameGroup.style.display = 'none';
            if (sidGroup) sidGroup.style.display = 'none';
            if (customUrlGroup) customUrlGroup.style.display = 'block';
        } else if (selectedType === 'SID') {
            if (hostPortGroup) hostPortGroup.style.display = 'grid';
            if (serviceNameGroup) serviceNameGroup.style.display = 'none';
            if (sidGroup) sidGroup.style.display = 'block';
            if (customUrlGroup) customUrlGroup.style.display = 'none';
        } else {
            // Default: SERVICE_NAME
            if (hostPortGroup) hostPortGroup.style.display = 'grid';
            if (serviceNameGroup) serviceNameGroup.style.display = 'block';
            if (sidGroup) sidGroup.style.display = 'none';
            if (customUrlGroup) customUrlGroup.style.display = 'none';
        }
    }

    radioInputs.forEach(input => {
        input.addEventListener('change', (e) => {
            updateFields(e.target.value);
        });
        if (input.checked) {
            updateFields(input.value);
        }
    });
}

/**
 * Step 2: Dynamic LLM Provider Form Switcher & Model Suggestion Pills
 */
function initLlmProviderToggles() {
    const providerRadios = document.querySelectorAll('input[name="providerType"]');
    const providerSelect = document.getElementById('providerType');
    const apiKeyGroup = document.getElementById('group-api-key');
    const apiKeyInput = document.getElementById('apiKey');
    const baseUrlGroup = document.getElementById('group-base-url');
    const baseUrlInput = document.getElementById('baseUrl');
    const modelNameInput = document.getElementById('modelName');
    const helperTextContainer = document.getElementById('provider-helper-text');
    const suggestionsContainer = document.getElementById('model-suggestions');

    // Read metadata script tag if present
    let providerMetadata = {};
    const metadataElement = document.getElementById('provider-metadata-json');
    if (metadataElement) {
        try {
            const parsed = JSON.parse(metadataElement.textContent);
            parsed.forEach(def => {
                providerMetadata[def.providerType] = def;
            });
        } catch (e) {
            console.warn('Failed to parse provider metadata JSON:', e);
        }
    }

    function updateLlmFields(selectedType) {
        if (!selectedType) return;

        const def = providerMetadata[selectedType] || {};

        // 1. API Key Visibility & Required indicator
        if (apiKeyGroup) {
            const isKeyRequired = def.requiresApiKey !== false;
            const optionalBadge = apiKeyGroup.querySelector('.form-label-optional');
            if (optionalBadge) {
                optionalBadge.textContent = isKeyRequired ? '' : '(Optional for this provider)';
            }
            if (apiKeyInput) {
                apiKeyInput.placeholder = isKeyRequired ? '••••••••••••••••••••••••' : 'Optional API key or token';
            }
        }

        // 2. Base URL Visibility & Default Placeholder
        if (baseUrlGroup) {
            const isUrlRequired = !!def.requiresBaseUrl;
            if (baseUrlInput) {
                if (def.defaultBaseUrl) {
                    baseUrlInput.placeholder = def.defaultBaseUrl;
                    if (!baseUrlInput.value || baseUrlInput.dataset.autoFilled === 'true') {
                        baseUrlInput.value = def.defaultBaseUrl;
                        baseUrlInput.dataset.autoFilled = 'true';
                    }
                } else {
                    baseUrlInput.placeholder = 'https://api.example.com/v1';
                    if (baseUrlInput.dataset.autoFilled === 'true') {
                        baseUrlInput.value = '';
                        baseUrlInput.dataset.autoFilled = 'false';
                    }
                }
            }
        }

        // 3. Helper Text
        if (helperTextContainer) {
            if (def.helperText) {
                helperTextContainer.textContent = def.helperText;
                helperTextContainer.style.display = 'block';
            } else {
                helperTextContainer.style.display = 'none';
            }
        }

        // 4. Model Suggestions
        if (suggestionsContainer) {
            suggestionsContainer.innerHTML = '';
            const models = def.suggestedModels || [];
            if (models.length > 0) {
                const label = document.createElement('span');
                label.className = 'form-hint';
                label.style.width = '100%';
                label.textContent = 'Suggested models:';
                suggestionsContainer.appendChild(label);

                models.forEach(modelName => {
                    const pill = document.createElement('button');
                    pill.type = 'button';
                    pill.className = 'model-pill';
                    pill.textContent = modelName;
                    pill.addEventListener('click', () => {
                        if (modelNameInput) {
                            modelNameInput.value = modelName;
                            modelNameInput.focus();
                        }
                    });
                    suggestionsContainer.appendChild(pill);
                });
            }
        }
    }

    if (providerRadios && providerRadios.length > 0) {
        providerRadios.forEach(radio => {
            radio.addEventListener('change', (e) => {
                updateLlmFields(e.target.value);
            });
            if (radio.checked) {
                updateLlmFields(radio.value);
            }
        });
    } else if (providerSelect) {
        providerSelect.addEventListener('change', (e) => {
            updateLlmFields(e.target.value);
        });
        if (providerSelect.value) {
            updateLlmFields(providerSelect.value);
        }
    }
}
