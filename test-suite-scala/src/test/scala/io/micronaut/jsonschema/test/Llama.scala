package io.micronaut.jsonschema.test

import com.fasterxml.jackson.annotation.{JsonInclude, JsonPropertyDescription}
import io.micronaut.jsonschema.JsonSchema
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.constraints.{NotBlank, PositiveOrZero}

/** A llama. */ // <4>
@JsonSchema // <1>
@Serdeable // <2>
case class Llama(
    @JsonPropertyDescription("The name")
    @NotBlank // <3>
    @JsonInclude(JsonInclude.Include.NON_NULL)
    name: String,
    @JsonPropertyDescription("The age")
    @PositiveOrZero // <3>
    age: Integer
)
