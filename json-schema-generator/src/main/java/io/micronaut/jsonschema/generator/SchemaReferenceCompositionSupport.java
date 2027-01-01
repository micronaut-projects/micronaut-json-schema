/*
 * Copyright 2017-2026 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.jsonschema.generator;

import io.micronaut.core.annotation.Internal;
import io.micronaut.jsonschema.model.Schema;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Shared support for same-document JSON Schema references and composition that changes Java type shape.
 *
 * @since 2.2.0
 */
@Internal
public final class SchemaReferenceCompositionSupport {

    private static final String DEFINITIONS_REF_PREFIX = "#/definitions/";

    private SchemaReferenceCompositionSupport() {
    }

    /**
     * Prepare a schema tree for the record-generation path by materializing supported local
     * references before the schema is handed to {@link SourceGenerator}.
     *
     * <p>This method mutates the supplied schema. It resolves same-document definition
     * references ({@code #/$defs/...} and {@code #/definitions/...}) when they appear as root
     * references or inside compatible {@code allOf} branches, then flattens object-compatible
     * {@code allOf} branches into the composed schema. Definitions are prepared as well because
     * they can be emitted as generated Java types.</p>
     *
     * <p>This is deliberately not a general JSON Schema resolver. It does not fetch remote
     * references, resolve arbitrary JSON Pointers, canonicalize schemas, or sort Java members.
     * Unsupported or ambiguous composition is left detectable by {@link #hasUnsupportedAllOf(Schema)}
     * so the record-generation pipeline can fail, skip, or fall back according to context.</p>
     *
     * @param schema The schema to prepare
     */
    public static void prepareLocalCompositionReferences(Schema schema) {
        // Track by instance identity because schemas can be mutable and structurally equal while
        // still representing different nodes.
        Set<Schema> path = Collections.newSetFromMap(new IdentityHashMap<>());
        prepareDefinitions(schema, schema, path);
        flattenLocalAllOfReferences(schema, schema, path);
        flattenRootReference(schema, schema, path);
    }

    /**
     * Add the members of the local definitions that an {@code allOf} refers to to the schema with the
     * {@code allOf}, when a reference alone cannot represent it: the schema has properties of its own,
     * requires more properties or refers to more than one definition.
     *
     * <p>Unlike {@link #prepareLocalCompositionReferences(Schema)}, this keeps every other reference, so that an
     * {@code allOf} that only wraps a reference, for example to add a description, still has the type of the
     * definition. The definitions are not changed. A schema whose {@code allOf} refers to something else than a
     * local object definition is left as it is.</p>
     *
     * @param schema The root schema, which is changed
     * @since 2.5.1
     */
    public static void composeLocalAllOfReferences(Schema schema) {
        Set<Schema> composed = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Schema> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        if (schema.has$defs()) {
            for (Schema definition : schema.get$defs().values()) {
                composeAllOf(definition, schema, composed);
                if (definition.getItems() == null && definition.getContains() == null) {
                    // no types are generated for the items of a definition
                    composeMembers(definition, schema, composed, visited);
                }
            }
        }
        composeAllOf(schema, schema, composed);
        composeMembers(schema, schema, composed, visited);
    }

    private static void composeMembers(Schema schema, Schema documentRoot, Set<Schema> composed, Set<Schema> visited) {
        if (!visited.add(schema)) {
            return;
        }
        List<Schema> members = new ArrayList<>();
        if (schema.hasProperties()) {
            members.addAll(schema.getProperties().values());
        } else if (schema.getAdditionalProperties() != null) {
            // additional values next to properties have no generated type
            members.add(schema.getAdditionalProperties());
        }
        if (schema.getItems() != null) {
            members.add(schema.getItems());
        }
        if (schema.getContains() != null) {
            members.add(schema.getContains());
        }
        if (schema.hasOneOf()) {
            members.addAll(schema.getOneOf());
        }
        for (Schema member : members) {
            composeAllOf(member, documentRoot, composed);
            composeMembers(member, documentRoot, composed, visited);
        }
    }

    private static void composeAllOf(Schema schema, Schema documentRoot, Set<Schema> composed) {
        if (!composed.add(schema) || !schema.hasAllOf()) {
            return;
        }
        List<Schema> definitions = new ArrayList<>();
        // Collect everything that is included before adding it, because definitions can include each other.
        List<Schema> included = new ArrayList<>();
        if (!collectDefinitions(schema, documentRoot, definitions)
            || !definitions.stream().allMatch(definition -> collectIncluded(definition, documentRoot, included))) {
            return;
        }
        if (definitions.size() == 1 && !schema.hasProperties() && !requiresMore(schema, included)) {
            return;
        }
        if (!definitions.isEmpty()) {
            // loading the schema merged the reference of a branch into the schema
            schema.set$ref(null);
        }
        for (Schema branch : schema.getAllOf()) {
            addObjectMembers(schema, branch);
        }
        included.stream()
            .filter(definition -> definition != schema)
            .forEach(definition -> addObjectMembers(schema, definition));
    }

    /**
     * Collect the definitions that the {@code allOf} of a schema refers to.
     *
     * @return False when it refers to something else than a local object definition
     */
    private static boolean collectDefinitions(Schema schema, Schema documentRoot, List<Schema> definitions) {
        for (Schema branch : schema.getAllOf()) {
            if (branch.has$ref()) {
                Schema definition = resolveObjectDefinition(branch, documentRoot);
                if (definition == null) {
                    return false;
                }
                if (definition != schema && !containsInstance(definitions, definition)) {
                    definitions.add(definition);
                }
            }
        }
        return true;
    }

    private static boolean requiresMore(Schema schema, List<Schema> included) {
        return schema.hasRequired() && !schema.getRequired().stream().allMatch(name ->
            included.stream().anyMatch(other -> other.hasRequired() && other.getRequired().contains(name)));
    }

    /**
     * Collect a definition and the definitions that it includes.
     *
     * @return False when it includes something else than a local object definition
     */
    private static boolean collectIncluded(Schema definition, Schema documentRoot, List<Schema> included) {
        if (containsInstance(included, definition)) {
            return true;
        }
        included.add(definition);
        List<Schema> references = new ArrayList<>();
        references.add(definition);
        if (definition.hasAllOf()) {
            references.addAll(definition.getAllOf());
        }
        for (Schema reference : references) {
            if (reference.has$ref()) {
                Schema other = resolveObjectDefinition(reference, documentRoot);
                if (other == null || !collectIncluded(other, documentRoot, included)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean containsInstance(List<Schema> schemas, Schema schema) {
        return schemas.stream().anyMatch(other -> other == schema);
    }

    /**
     * Follow references, including those wrapped in an {@code allOf}, to a definition with properties or requirements.
     */
    private static Schema resolveObjectDefinition(Schema schema, Schema documentRoot) {
        Set<Schema> path = Collections.newSetFromMap(new IdentityHashMap<>());
        Schema resolved = schema;
        while (resolved != null && resolved.has$ref() && (resolved == schema || !resolved.hasProperties() && !resolved.hasRequired())) {
            if (!path.add(resolved)) {
                return null;
            }
            long references = resolved.hasAllOf() ? resolved.getAllOf().stream().filter(Schema::has$ref).count() : 0;
            if (references > 1) {
                // a composition of its own
                break;
            }
            resolved = resolveLocalDefinition(documentRoot, resolved.get$ref());
        }
        return resolved == null || resolved.isEnum() || hasUnsupportedBranchType(resolved) ? null : resolved;
    }

    private static void addObjectMembers(Schema schema, Schema definition) {
        if (definition.hasType() && !schema.hasType()) {
            schema.setType(new ArrayList<>(definition.getType()));
        }
        if (definition.hasProperties()) {
            Map<String, Schema> properties = new LinkedHashMap<>();
            if (schema.hasProperties()) {
                properties.putAll(schema.getProperties());
            }
            definition.getProperties().forEach((name, property) ->
                properties.merge(name, property, SchemaReferenceCompositionSupport::refineProperty));
            schema.setProperties(properties);
        }
        if (definition.hasRequired()) {
            Set<String> required = new LinkedHashSet<>();
            if (schema.hasRequired()) {
                required.addAll(schema.getRequired());
            }
            required.addAll(definition.getRequired());
            schema.setRequired(new ArrayList<>(required));
        }
        if (schema.getAdditionalProperties() == null) {
            schema.setAdditionalProperties(definition.getAdditionalProperties());
        }
    }

    /**
     * Combine the keywords of two schemas of a property in a new schema.
     * Where both have a limit, the stricter one applies. Otherwise, the keyword of the refining schema applies.
     */
    private static Schema refineProperty(Schema refining, Schema base) {
        if (refining == base) {
            return base;
        }
        Schema property = new Schema().merge(base);
        // Schema.merge would combine these, and change the nested schemas of the base
        if (refining.hasType()) {
            property.setType(null);
        }
        if (refining.isEnum()) {
            property.setEnumValues(null);
        }
        if (refining.getItems() != null) {
            property.setItems(null);
        }
        if (refining.getContains() != null) {
            property.setContains(null);
        }
        if (refining.getAdditionalProperties() != null) {
            property.setAdditionalProperties(null);
        }
        if (refining.hasOneOf()) {
            property.setOneOf(null);
        }
        if (refining.hasAnyOf()) {
            property.setAnyOf(null);
        }
        if (refining.getNot() != null) {
            property.setNot(null);
        }
        property.merge(refining);
        property.setMinLength(stricter(base.getMinLength(), refining.getMinLength(), true));
        property.setMaxLength(stricter(base.getMaxLength(), refining.getMaxLength(), false));
        property.setMinItems(stricter(base.getMinItems(), refining.getMinItems(), true));
        property.setMaxItems(stricter(base.getMaxItems(), refining.getMaxItems(), false));
        property.setMinContains(stricter(base.getMinContains(), refining.getMinContains(), true));
        property.setMaxContains(stricter(base.getMaxContains(), refining.getMaxContains(), false));
        property.setMinimum(stricter(base.getMinimum(), refining.getMinimum(), true));
        property.setMaximum(stricter(base.getMaximum(), refining.getMaximum(), false));
        property.setExclusiveMinimum(stricter(base.getExclusiveMinimum(), refining.getExclusiveMinimum(), true));
        property.setExclusiveMaximum(stricter(base.getExclusiveMaximum(), refining.getExclusiveMaximum(), false));
        return property;
    }

    /**
     * @return The higher of two lower limits or the lower of two upper limits
     */
    private static <T> @Nullable T stricter(@Nullable T base, @Nullable T refining, boolean lowerLimit) {
        if (base instanceof Number && refining instanceof Number) {
            int comparison = new BigDecimal(base.toString()).compareTo(new BigDecimal(refining.toString()));
            return comparison > 0 == lowerLimit ? base : refining;
        }
        return refining != null ? refining : base;
    }

    /**
     * Check whether a schema has unsupported or ambiguous {@code allOf} composition after
     * supported local references have been prepared.
     *
     * <p>The check accepts only object-compatible branches that can be represented as one Java
     * type. It rejects unresolved references, union-style branches, non-object typed branches,
     * incompatible duplicate properties, and contradictory {@code additionalProperties} rules.</p>
     *
     * @param schema The schema
     * @return True when {@code allOf} cannot be flattened deterministically
     */
    public static boolean hasUnsupportedAllOf(Schema schema) {
        if (schema == null || !schema.hasAllOf()) {
            return false;
        }
        Map<String, Schema> properties = new LinkedHashMap<>();
        Schema additionalProperties = null;
        for (Schema branch : schema.getAllOf()) {
            if (branch == null) {
                continue;
            }
            if (branch.hasOneOf() || branch.hasAnyOf()) {
                // Union-style branches cannot be flattened into one deterministic object shape.
                return true;
            }
            if (branch.hasAllOf() && hasUnsupportedAllOf(branch)) {
                // Nested allOf is acceptable only if the nested composition is also flattenable.
                return true;
            }
            if (hasUnsupportedBranchType(branch)) {
                // allOf flattening is limited to object-compatible branches.
                return true;
            }
            if (branch.has$ref()) {
                // Local refs should have been resolved before this check; unresolved refs are ambiguous here.
                return true;
            }
            if (branch.hasProperties()) {
                for (Map.Entry<String, Schema> property : branch.getProperties().entrySet()) {
                    Schema previous = properties.putIfAbsent(property.getKey(), property.getValue());
                    if (previous != null && !isCompatibleProperty(previous, property.getValue())) {
                        // The same property may appear in multiple branches only when the schemas agree.
                        return true;
                    }
                }
            }
            if (branch.getAdditionalProperties() != null) {
                if (additionalProperties != null && !isCompatibleAdditionalProperties(additionalProperties, branch.getAdditionalProperties())) {
                    // Contradictory open/closed object policies cannot be represented by one generated type.
                    return true;
                }
                additionalProperties = branch.getAdditionalProperties();
            }
        }
        return false;
    }

    /**
     * Check whether a reference points outside the current schema document.
     *
     * <p>External references are not resolved by this support class or by the record-generation
     * pipeline.</p>
     *
     * @param ref The reference value
     * @return True for external references
     */
    public static boolean isExternalRef(String ref) {
        return ref != null && !isLocalRef(ref);
    }

    /**
     * Check whether a reference points to a supported local target.
     *
     * <p>The supported local targets are the current document ({@code #}) and definitions under
     * {@code #/$defs/...} or legacy {@code #/definitions/...}. Other same-document JSON Pointers
     * are intentionally unsupported here.</p>
     *
     * @param ref The reference value
     * @return True for supported local references
     */
    public static boolean isSupportedLocalRef(String ref) {
        return Schema.THIS_SCHEMA_REF.equals(ref) || localDefinitionName(ref) != null;
    }

    private static void flattenLocalAllOfReferences(Schema schema, Schema documentRoot, Set<Schema> path) {
        if (schema == null || !path.add(schema)) {
            return;
        }
        try {
            if (schema.hasAllOf()) {
                boolean hasResolvedRefBranch = false;
                for (Schema branch : schema.getAllOf()) {
                    if (branch == null) {
                        continue;
                    }
                    Schema referenced = resolveLocalDefinition(documentRoot, branch.get$ref());
                    if (referenced != null && !path.contains(referenced)) {
                        flattenLocalAllOfReferences(referenced, documentRoot, path);
                        if (flattenRootReference(referenced, documentRoot, path)) {
                            // Replace supported local ref branches with their resolved shape so
                            // allOf can be checked as a single object.
                            branch.set$ref(null);
                            mergeForComposition(branch, referenced);
                            hasResolvedRefBranch = true;
                        }
                    }
                    flattenLocalAllOfReferences(branch, documentRoot, path);
                }
                mergeResolvedAllOfBranches(schema);
                if (hasResolvedRefBranch && resolveLocalDefinition(documentRoot, schema.get$ref()) != null) {
                    // Once all local allOf refs have been materialized, keeping the wrapper ref
                    // would regenerate the same shape twice.
                    schema.set$ref(null);
                }
            }
            if (schema.hasProperties()) {
                schema.getProperties().values().forEach(property -> flattenLocalAllOfReferences(property, documentRoot, path));
            }
            if (schema.getItems() != null) {
                flattenLocalAllOfReferences(schema.getItems(), documentRoot, path);
            }
            if (schema.getContains() != null) {
                flattenLocalAllOfReferences(schema.getContains(), documentRoot, path);
            }
            if (schema.getAdditionalProperties() != null) {
                flattenLocalAllOfReferences(schema.getAdditionalProperties(), documentRoot, path);
            }
        } finally {
            path.remove(schema);
        }
    }

    private static boolean flattenRootReference(Schema schema, Schema documentRoot, Set<Schema> path) {
        Schema referenced = resolveLocalDefinition(documentRoot, schema.get$ref());
        if (referenced == null) {
            return true;
        }
        if (referenced == schema || path.contains(schema) || path.contains(referenced)) {
            return false;
        }
        path.add(schema);
        try {
            // A referenced definition may itself be a ref or contain allOf refs, so prepare the
            // target shape before merging it here.
            flattenLocalAllOfReferences(referenced, documentRoot, path);
            if (!flattenRootReference(referenced, documentRoot, path)) {
                return false;
            }
            String title = schema.getTitle();
            boolean hasTitle = schema.hasTitle();
            schema.set$ref(null);
            mergeForComposition(schema, referenced);
            if (hasTitle) {
                // Local schema names should keep winning over referenced titles; they drive generated type names.
                schema.setTitle(title);
            }
            return true;
        } finally {
            path.remove(schema);
        }
    }

    private static void prepareDefinitions(Schema schema, Schema documentRoot, Set<Schema> path) {
        if (schema == null || !schema.has$defs()) {
            return;
        }
        schema.get$defs().values().forEach(definition -> {
            // Definitions are generation candidates too, so prepare their internal refs before
            // later compatibility checks.
            flattenLocalAllOfReferences(definition, documentRoot, path);
            flattenRootReference(definition, documentRoot, path);
        });
    }

    private static void mergeResolvedAllOfBranches(Schema schema) {
        for (Schema branch : List.copyOf(schema.getAllOf())) {
            if (branch != null && !branch.has$ref()) {
                mergeResolvedAllOfBranch(schema, branch);
            }
        }
    }

    private static void mergeResolvedAllOfBranch(Schema schema, Schema branch) {
        String title = schema.getTitle();
        boolean hasTitle = schema.hasTitle();
        mergeForComposition(schema, branch);
        if (hasTitle) {
            // Merged allOf branches contribute structure, but should not rename the composed schema.
            schema.setTitle(title);
        }
    }

    private static void mergeForComposition(Schema target, Schema source) {
        Map<String, Schema> mergedProperties = mergeDuplicateProperties(target, source);
        target.merge(source);
        mergedProperties.forEach(target::putProperty);
    }

    private static Map<String, Schema> mergeDuplicateProperties(Schema target, Schema source) {
        Map<String, Schema> targetProperties = target.getProperties();
        Map<String, Schema> sourceProperties = source.getProperties();
        if (targetProperties == null || sourceProperties == null) {
            return Map.of();
        }
        Map<String, Schema> mergedProperties = new LinkedHashMap<>();
        sourceProperties.forEach((name, sourceProperty) -> {
            Schema targetProperty = targetProperties.get(name);
            if (targetProperty != null) {
                mergeForComposition(targetProperty, sourceProperty);
                mergedProperties.put(name, targetProperty);
            }
        });
        return mergedProperties;
    }

    private static Schema resolveLocalDefinition(Schema documentRoot, String ref) {
        String definitionName = localDefinitionName(ref);
        if (definitionName == null || documentRoot == null || !documentRoot.has$defs()) {
            return null;
        }
        return documentRoot.get$defs().get(definitionName);
    }

    static @Nullable String localDefinitionName(String ref) {
        if (ref == null) {
            return null;
        }
        if (ref.startsWith(Schema.DEF_SCHEMA_REF_PREFIX)) {
            return ref.substring(Schema.DEF_SCHEMA_REF_PREFIX.length());
        }
        if (ref.startsWith(DEFINITIONS_REF_PREFIX)) {
            return ref.substring(DEFINITIONS_REF_PREFIX.length());
        }
        return null;
    }

    private static boolean isLocalRef(String ref) {
        return ref != null && ref.startsWith("#");
    }

    private static boolean hasUnsupportedBranchType(Schema branch) {
        if (!branch.hasType()) {
            return false;
        }
        var nonNullTypes = branch.getType().stream()
            .filter(type -> !Schema.Type.NULL.equals(type))
            .distinct()
            .toList();
        // allOf can be flattened only when every typed branch still describes exactly one object shape.
        return nonNullTypes.size() > 1
            || nonNullTypes.stream().anyMatch(type -> !Schema.Type.OBJECT.equals(type));
    }

    private static boolean isCompatibleProperty(Schema first, Schema second) {
        if (first == null || second == null) {
            return true;
        }
        if (first.hasOneOf() || first.hasAnyOf() || second.hasOneOf() || second.hasAnyOf()) {
            return false;
        }
        if ((first.hasAllOf() && hasUnsupportedAllOf(first)) || (second.hasAllOf() && hasUnsupportedAllOf(second))) {
            return false;
        }
        if (first.has$ref() || second.has$ref()) {
            // Different refs may still resolve to compatible shapes, but that requires resolver-aware equivalence.
            return Objects.equals(first.get$ref(), second.get$ref());
        }
        if (first.hasType() && second.hasType()) {
            var firstTypes = nonNullTypeSignature(first);
            var secondTypes = nonNullTypeSignature(second);
            if (firstTypes.size() > 1 || secondTypes.size() > 1) {
                // Multi-type properties need union semantics that the record generator does not model.
                return false;
            }
            return firstTypes.isEmpty() || secondTypes.isEmpty() || Objects.equals(firstTypes, secondTypes);
        }
        return true;
    }

    private static boolean isCompatibleAdditionalProperties(Schema first, Schema second) {
        if (Schema.FALSE.equals(first) || Schema.FALSE.equals(second)) {
            // A closed object policy must agree exactly; otherwise one branch permits fields the other rejects.
            return Schema.FALSE.equals(first) && Schema.FALSE.equals(second);
        }
        if (Schema.TRUE.equals(first) || Schema.TRUE.equals(second)) {
            // The permissive schema does not add a constraint, so the other branch can define the effective value type.
            return true;
        }
        return isCompatibleProperty(first, second);
    }

    private static List<Schema.Type> nonNullTypeSignature(Schema schema) {
        return schema.getType().stream()
            .filter(type -> !Schema.Type.NULL.equals(type))
            .distinct()
            .collect(Collectors.toList());
    }
}
