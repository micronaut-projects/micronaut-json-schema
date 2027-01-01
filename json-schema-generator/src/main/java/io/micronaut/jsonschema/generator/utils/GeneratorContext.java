/*
 * Copyright 2017-2024 original authors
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
package io.micronaut.jsonschema.generator.utils;

import io.micronaut.core.annotation.Internal;
import io.micronaut.jsonschema.generator.aggregator.AnnotationsAggregator;
import io.micronaut.jsonschema.model.Schema;
import io.micronaut.sourcegen.model.ClassTypeDef;
import io.micronaut.sourcegen.model.TypeDef;
import org.jspecify.annotations.Nullable;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static io.micronaut.jsonschema.generator.SourceGenerator.getInputFileName;
import static io.micronaut.jsonschema.generator.SourceGenerator.isKotlin;
import static io.micronaut.jsonschema.generator.aggregator.TypeAggregator.annotate;
import static io.micronaut.jsonschema.generator.aggregator.TypeAggregator.getClassName;
import static io.micronaut.jsonschema.generator.aggregator.TypeAggregator.getTypeDefFromJson;
import static io.micronaut.jsonschema.generator.aggregator.TypeAggregator.isNullable;
import static io.micronaut.jsonschema.generator.aggregator.TypeAggregator.makeNullable;
import static io.micronaut.jsonschema.model.Schema.DEF_SCHEMA_REF_PREFIX;
import static io.micronaut.jsonschema.model.Schema.ONE_OF_SCHEMA_REF_PREFIX;

/**
 * An aggregator for storing and accessing definitions and oneOf relations from json schema.
 * Saves a map of definition reference to TypeDef, Boolean (boolean value is true if the type is a class/interface object).
 * Saves a map of oneOf objects to keep in track on inheriting objects.
 *
 * @author Elif Kurtay
 * @since 1.3
 */
@Internal
public final class GeneratorContext {
    private final HashMap<String, Map.Entry<TypeDef, Boolean>> DEFINITIONS = new HashMap<>();
    private final HashMap<String, LinkedList<String>> TEMP_DEFINITIONS = new HashMap<>();
    private final HashMap<String, @Nullable Schema> ONE_OF_SET = new HashMap<>();
    private final Map<String, String> definitionClassNames = new HashMap<>();
    private final Set<String> nullableDefinitions = new HashSet<>();
    private final List<Warning> warnings = new LinkedList<>();
    private boolean addGeneratedJsonSchemaAnnotation;
    private boolean jsonSchemaRecordsProfile;
    private @Nullable SourceGeneratorConfig configuration;

    public boolean isDefinitionClass(String key) {
        return getDefinition(key).getValue();
    }

    public TypeDef getDefinitionType(String key) {
        return getDefinition(key).getKey();
    }

    /**
     * Get the type of a value that refers to a definition.
     *
     * @param key The key of the definition
     * @return The type, which is nullable in Kotlin when the definition accepts null
     */
    public TypeDef getReferenceType(String key) {
        TypeDef type = getDefinitionType(key);
        return nullableDefinitions.contains(unifyKey(key)) ? makeNullable(type) : type;
    }

    /**
     * Set the name of the class that is generated for a definition, when it differs from the name of the definition.
     *
     * @param key The key of the definition
     * @param className The simple name of the class
     */
    public void setDefinitionClassName(String key, String className) {
        definitionClassNames.put(unifyKey(key), className);
    }

    /**
     * @param key The key of a definition
     * @return The simple name of the class that is generated for the definition
     */
    public String getDefinitionClassName(String key) {
        String unifiedKey = unifyKey(key);
        String className = definitionClassNames.get(unifiedKey);
        return className != null ? className : getClassName(unifiedKey.substring(unifiedKey.lastIndexOf('/') + 1));
    }

    private Map.Entry<TypeDef, Boolean> getDefinition(String key) {
        String defKey = unifyKey(key);
        Map.Entry<TypeDef, Boolean> definition = DEFINITIONS.get(defKey);
        if (definition != null) {
            return definition;
        }
        throw new IllegalArgumentException("Definition not found: " + key);
    }

    public List<Map.Entry<String, Schema>> getOneOfsToGenerate() {
        List<Map.Entry<String, Schema>> oneOfsToGenerate = new ArrayList<>();
        for (Map.Entry<String, @Nullable Schema> entry : ONE_OF_SET.entrySet()) {
            Schema schema = entry.getValue();
            if (schema != null) {
                oneOfsToGenerate.add(new AbstractMap.SimpleEntry<>(entry.getKey(), schema));
            }
        }
        return oneOfsToGenerate;
    }

    public boolean hasDefinition(String key) {
        return DEFINITIONS.containsKey(unifyKey(key));
    }

    public boolean isInheriting(String className) {
        String key = getInputFileName() + ONE_OF_SCHEMA_REF_PREFIX + className;
        String keyRef = getInputFileName() + DEF_SCHEMA_REF_PREFIX + className;
        return ONE_OF_SET.containsKey(key) || ONE_OF_SET.containsKey(keyRef);
    }

    public void addDefinition(String key, Schema definition) {
        String unifiedKey = unifyKey(key);
        if (definition.hasOneOf()) {
            // inner oneOf's are treated as objects
            // assuming single inheritance at the top level, skips any other oneOf
            addDefinition(unifiedKey, TypeDef.OBJECT, definition.hasProperties());
        } else if (definition.has$ref()) {
            var referredKey = unifyKey(getInputFileName() + definition.get$ref());
            if (!hasDefinition(referredKey)) {
                addTempDefinition(unifiedKey, referredKey);
            } else {
                var entry = getDefinition(referredKey);
                if (nullableDefinitions.contains(referredKey)) {
                    nullableDefinitions.add(unifiedKey);
                }
                addDefinition(unifiedKey, entry.getKey(), entry.getValue());
            }
        } else {
            var typeDef = getTypeDefFromJson(definition, this);
            assert typeDef != null;
            // other types, such as UUID for a string with that format, exist already
            boolean isClass = typeDef.equals(TypeDef.OBJECT);
            if (isClass) {
                // classes get generated later
                typeDef = ClassTypeDef.of(getDefinitionClassName(unifiedKey));
            } else if (typeDef.equals(TypeDef.of(List.class))) {
                typeDef = getListTypeDef(definition, typeDef);
            }
            var annotations = AnnotationsAggregator.getAnnotations(definition, typeDef, false);
            if (isKotlin() && isNullable(definition, true)) {
                // kept apart from the type, because the type also names the class itself
                nullableDefinitions.add(unifiedKey);
            }
            if (!annotations.isEmpty()) {
                typeDef = typeDef.annotated(annotations);
            }
            addDefinition(unifiedKey, typeDef, isClass);
        }
    }

    private TypeDef getListTypeDef(Schema definition, TypeDef typeDef) {
        Schema items = definition.getItems() != null ? definition.getItems() : definition.getContains();
        TypeDef innerType;
        if (items == null) {
            if (!jsonSchemaRecordsProfile) {
                return TypeDef.OBJECT;
            }
            return TypeDef.parameterized(
                (definition.isUniqueItems() != null && definition.isUniqueItems()) ? Set.class : List.class,
                TypeDef.OBJECT);
        } else {
            innerType = getTypeDefFromJson(items, this);
            if (innerType instanceof TypeDef.Primitive primitive) {
                innerType = primitive.wrapperType();
            } else if (innerType.equals(TypeDef.of(List.class))) {
                innerType = getListTypeDef(items, innerType);
            }
        }
        var annotations = AnnotationsAggregator.getAnnotations(items, innerType, false);
        if (isKotlin() && isNullable(items, true)) {
            innerType = makeNullable(innerType);
        }
        if (!annotations.isEmpty()) {
            innerType = annotate(innerType, annotations);
        }
        typeDef = TypeDef.parameterized(
            (definition.isUniqueItems() != null && definition.isUniqueItems()) ? Set.class : List.class,
            innerType);
        return typeDef;
    }

    public void addDefinition(String key, TypeDef classDef, boolean isClass) {
        AbstractMap.SimpleEntry<TypeDef, Boolean> newDef = new AbstractMap.SimpleEntry<>(classDef, isClass);
        String defKey = unifyKey(key);
        if (!hasDefinition(defKey)) {
            DEFINITIONS.put(defKey, newDef);
        } else {
            DEFINITIONS.replace(defKey, newDef);
        }
        // update previous definitions that pointed to the current reference
        LinkedList<String> tempDefinitions = TEMP_DEFINITIONS.get(defKey);
        if (tempDefinitions != null) {
            tempDefinitions.forEach(ref -> {
                DEFINITIONS.put(ref, newDef);
                if (nullableDefinitions.contains(defKey)) {
                    nullableDefinitions.add(ref);
                }
            });
        }
    }

    public void addTempDefinition(String referringDef, String ref) {
        String referringKey = unifyKey(referringDef);
        String referredKey = unifyKey(ref);
        LinkedList<String> tempList = TEMP_DEFINITIONS.get(referredKey);
        if (tempList != null) {
            tempList.add(referringKey);
            TEMP_DEFINITIONS.replace(referredKey, tempList);
        } else {
            TEMP_DEFINITIONS.put(referredKey, new LinkedList<>(List.of(referringKey)));
        }
    }

    public void addOneOf(String key) {
        ONE_OF_SET.put(unifyKey(key), null);
    }

    public void addOneOf(Schema oneOf) {
        String fileName = getInputFileName();
        String title = oneOf.getTitle();
        String className = title != null ? getClassName(title) : "Option" + ONE_OF_SET.size();

        ONE_OF_SET.put(fileName + ONE_OF_SCHEMA_REF_PREFIX + className, oneOf);
        addDefinition(fileName + ONE_OF_SCHEMA_REF_PREFIX + className, ClassTypeDef.of(getClassName(className)), true);
    }

    public void clearAll() {
        DEFINITIONS.clear();
        ONE_OF_SET.clear();
        TEMP_DEFINITIONS.clear();
        definitionClassNames.clear();
        nullableDefinitions.clear();
        warnings.clear();
    }

    /**
     * Enable generation behavior used by the JSON schema records pipeline.
     *
     * <p>The records profile keeps the default generator path intact, but opts into pipeline-specific
     * behavior such as generated {@code @JsonSchema} annotations, stricter diagnostics for
     * unsupported discovered-schema constructs, record-safe nullability/boxing, local-reference
     * fallbacks, and Oracle provider metadata handling.</p>
     */
    public void enableJsonSchemaRecordsProfile() {
        addGeneratedJsonSchemaAnnotation = true;
        jsonSchemaRecordsProfile = true;
    }

    private String unifyKey(String key) {
        if (!key.contains("#/definitions/")) {
            return key;
        }
        return key.replace("#/definitions/", DEF_SCHEMA_REF_PREFIX);
    }

    /**
     * Set the current configuration.
     * @param configuration The configuration
     */
    public void setConfiguration(SourceGeneratorConfig configuration) {
        this.configuration = configuration;
    }

    /**
     * Get the current configuration.
     * @return The configuration
     */
    public SourceGeneratorConfig getConfiguration() {
        return Objects.requireNonNull(configuration);
    }

    /**
     * Record a non-fatal generation warning.
     * @param code The machine-readable warning code
     * @param message The warning message
     */
    public void warn(String code, String message) {
        warnings.add(new Warning(code, message));
    }

    /**
     * Get recorded warnings.
     * @return The warnings
     */
    public List<Warning> getWarnings() {
        return List.copyOf(warnings);
    }

    /**
     * @return Whether generated types should be annotated with {@code @JsonSchema}
     */
    public boolean isAddGeneratedJsonSchemaAnnotation() {
        return addGeneratedJsonSchemaAnnotation;
    }

    /**
     * @return Whether record-generation profile behavior is enabled for unsupported/discovered-schema
     * handling. This is not a general JSON Schema mode flag; it is set by
     * {@link #enableJsonSchemaRecordsProfile()} and scopes compatibility-sensitive behavior to the
     * records pipeline.
     */
    public boolean isJsonSchemaRecordsProfile() {
        return jsonSchemaRecordsProfile;
    }

    /**
     * A recorded generation warning.
     * @param code The machine-readable warning code
     * @param message The warning message
     */
    public record Warning(String code, String message) {
    }
}
