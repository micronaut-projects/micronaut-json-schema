package io.micronaut.jsonschema.test

import com.fasterxml.jackson.annotation.{JsonSubTypes, JsonTypeInfo, JsonTypeName}
import io.micronaut.jsonschema.JsonSchema
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.constraints.{Min, Positive}

/** A bird. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME)
@JsonSubTypes(
  Array(
    new JsonSubTypes.Type(value = classOf[Bird.Ostrich], name = "ostrich-bird"),
    new JsonSubTypes.Type(value = classOf[Bird.Eagle])
  )
)
@Serdeable
@JsonSchema
trait Bird

object Bird:

  /** An ostrich.
    *
    * @param name The name
    * @param runSpeed The run speed
    */
  @Serdeable
  case class Ostrich(name: String, @Positive runSpeed: java.lang.Float) extends Bird

  /** The eagle.
    *
    * @param name The name
    * @param flySpeed The fly speed
    */
  @JsonTypeName("eagle-bird")
  @Serdeable
  case class Eagle(name: String, @Min(value = 1) flySpeed: java.lang.Float) extends Bird
