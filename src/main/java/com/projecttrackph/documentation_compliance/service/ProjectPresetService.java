package com.projecttrackph.documentation_compliance.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.function.Predicate;

@Service
public class ProjectPresetService {
    private static final List<RequirementBundle> REQUIREMENT_BUNDLES = List.of(
            new RequirementBundle("BND-01", "Identity & government registration", "Worker identity and government registration",
                    r -> categoryIs(r, "Identity", "Government registration")),
            new RequirementBundle("BND-02", "Clearance & employment records", "Employment and background records",
                    r -> categoryIs(r, "Clearance", "Employment")),
            new RequirementBundle("BND-03", "Medical & fitness clearance", "Health and fitness records",
                    r -> categoryIs(r, "Health", "Medical")),
            new RequirementBundle("BND-04", "Safety training & protective equipment", "Safety, training and PPE records",
                    r -> categoryIs(r, "Safety", "Training", "PPE")),
            new RequirementBundle("BND-05", "Project permits & site access", "Project-specific and role-specific requirements",
                    r -> true));
    private final List<ProjectPreset> presets;

    public ProjectPresetService(ObjectMapper objectMapper) {
        try (InputStream input = getClass().getResourceAsStream("/presets/worker-compliance-standard.json")) {
            if (input == null) throw new IllegalStateException("Worker compliance preset data was not found.");
            presets = objectMapper.readValue(input, new TypeReference<>() {});
        } catch (IOException e) {
            throw new IllegalStateException("Worker compliance preset data could not be loaded.", e);
        }
    }

    public List<ProjectPreset> all() {
        return presets;
    }

    public Optional<ProjectPreset> findById(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        return presets.stream().filter(preset -> preset.id().equals(id)).findFirst();
    }

    public List<PresetRequirement> majorRequirements(ProjectPreset preset) {
        if (preset == null || preset.requirements() == null) return List.of();
        Map<String, List<PresetRequirement>> grouped = preset.requirements().stream()
                .collect(java.util.stream.Collectors.groupingBy(this::bundleCode));
        return REQUIREMENT_BUNDLES.stream()
                .map(bundle -> toBundleRequirement(bundle, grouped.getOrDefault(bundle.code(), List.of())))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private String bundleCode(PresetRequirement requirement) {
        return REQUIREMENT_BUNDLES.stream().filter(bundle -> bundle.matches().test(requirement))
                .findFirst().map(RequirementBundle::code).orElse("BND-05");
    }

    private PresetRequirement toBundleRequirement(RequirementBundle bundle, List<PresetRequirement> items) {
        if (items.isEmpty()) return null;
        String included = items.stream().map(item -> item.code() + " " + item.name())
                .collect(java.util.stream.Collectors.joining("; "));
        if (included.length() > 850) included = included.substring(0, 847) + "...";
        boolean mandatory = items.stream().anyMatch(item -> "Mandatory".equalsIgnoreCase(item.level()));
        String appliesTo = bundle.code().equals("BND-05") ? "Project-specific" : "All workers";
        return new PresetRequirement(bundle.code(), appliesTo, bundle.category(), bundle.name(),
                "Combined PDF or DOCX bundle", mandatory ? "Mandatory" : "Conditional", "See included items", included);
    }

    private static boolean categoryIs(PresetRequirement requirement, String... categories) {
        for (String category : categories) if (category.equalsIgnoreCase(requirement.category())) return true;
        return false;
    }

    private record RequirementBundle(String code, String name, String category, Predicate<PresetRequirement> matches) {}

    public record ProjectPreset(String id, String name, String category, String description, int roleCount,
                                List<PresetRequirement> requirements) {}

    public record PresetRequirement(String code, String appliesTo, String category, String name,
                                    String acceptedDocuments, String level, String validity, String verification) {}
}
