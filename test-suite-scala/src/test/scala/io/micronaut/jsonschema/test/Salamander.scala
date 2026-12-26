package io.micronaut.jsonschema.test

import com.fasterxml.jackson.annotation.JsonInclude
import io.micronaut.jsonschema.JsonSchema
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.constraints.*

import java.lang
import java.util

/** A salamander. */
@JsonSchema
@Serdeable
case class Salamander(
    @NotEmpty
    @JsonInclude(JsonInclude.Include.NON_NULL)
    colors: util.List[String] = null,
    @Size(min = 2, max = 10)
    environments: util.List[String @Size(min = 3)] = null,
    @NotBlank
    @JsonInclude(JsonInclude.Include.NON_NULL)
    skinColor: String = null,
    @Size(min = 3, max = 20)
    @Pattern(regexp = "^[a-zA-Z \\-]+$")
    species: String = null,
    @PositiveOrZero
    age: Integer = null,
    @Negative
    negative: Integer = null,
    @Min(value = 10)
    @Max(value = 100)
    integer: lang.Long = null,
    @DecimalMin(value = "10", inclusive = false)
    @DecimalMax(value = "100.5")
    number: lang.Double = null
)
