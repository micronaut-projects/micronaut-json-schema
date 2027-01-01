package io.micronaut.jsonschema.test

import io.micronaut.jsonschema.validation.{JsonSchemaValidator, ValidationMessage}
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.{assertEquals, assertTrue}
import org.junit.jupiter.api.Test

import java.util
import scala.jdk.CollectionConverters.*

@MicronautTest(startApplication = false)
class JsonSchemaValidationExampleTest(validator: JsonSchemaValidator):

  @Test
  def validateAgainstGeneratedSchema(): Unit =
    // tag::validate-type[]
    val messages = validator.validate(Llama("", -1), classOf[Llama]) // <1>
    messages.forEach: message =>
      println(message.getMessage) // <2>
      println(s"${message.getInstanceLocation} ${message.getKeyword}") // <3>
    // end::validate-type[]
    assertEquals(
      Set("/name: must be at least 1 characters long", "/age: must have a minimum value of 0"),
      texts(messages)
    )

  @Test
  def validateAgainstSchema(): Unit =
    // tag::validate-schema[]
    val schema = util.Map.of[String, Object](
      "type", "object",
      "required", util.List.of("city"),
      "properties", util.Map.of("zip", util.Map.of("type", "string", "pattern", "^[0-9]{5}$"))
    )
    val messages = validator.validate(Map("zip" -> "1234"), schema) // <1>
    // end::validate-schema[]
    assertEquals(
      Set(": required property 'city' not found", "/zip: does not match the regex pattern ^[0-9]{5}$"),
      texts(messages)
    )
    assertTrue(validator.validate("""{"city":"Paris","zip":"75001"}""", schema).isEmpty)

  @Test
  def relativeReferencesResolveAgainstTheBaseUri(): Unit =
    // the base URI of this test suite is configured without a trailing slash
    val schema = util.Map.of[String, Object]("$ref", "llama.schema.json")
    assertTrue(validator.validate(Llama("John", 3), schema).isEmpty)
    assertEquals(
      Set("/name: must be at least 1 characters long"),
      texts(validator.validate(Llama("", 3), schema))
    )

  private def texts(messages: util.Set[? <: ValidationMessage]): Set[String] =
    messages.asScala.map(_.getMessage).toSet
