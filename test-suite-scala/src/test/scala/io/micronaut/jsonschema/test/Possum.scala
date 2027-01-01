package io.micronaut.jsonschema.test

import com.fasterxml.jackson.annotation.JsonInclude
import io.micronaut.jsonschema.JsonSchema
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.constraints.{NotBlank, Size}
import org.jspecify.annotations.Nullable

import java.util

/** A possum. */
@JsonSchema
@Serdeable
case class Possum(
    @NotBlank
    @JsonInclude(JsonInclude.Include.NON_NULL)
    name: String,
    @Nullable children: util.List[Possum] = null,
    @Nullable environment: Possum.Environment = null
)

object Possum:

  /** The environment. */
  @JsonSchema
  @Serdeable
  case class Environment(@Size(min = 2) name: String)
