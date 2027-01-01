package io.micronaut.jsonschema.test

import io.micronaut.jsonschema.validation.JsonSchemaValidator
import io.micronaut.serde.ObjectMapper
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

import java.util
import scala.jdk.CollectionConverters.*
import scala.reflect.ClassTag

@MicronautTest(startApplication = false)
class ObjectsValidationTest(validator: JsonSchemaValidator, mapper: ObjectMapper):

  @Test
  def caseClass(): Unit =
    assertMessages[Llama](Llama("John", 12))
    assertMessages[Llama](Llama("", 12), "/name: must be at least 1 characters long")
    assertMessages[Llama]("""{"name":null,"age":1}""", "/name: null found, string expected")
    assertMessages[Llama](Llama("John", -12), "/age: must have a minimum value of 0")

  @Test
  def validObject(): Unit =
    assertMessages[Salamander](
      Salamander(
        colors = util.List.of("green", "red"),
        environments = util.List.of("pond", "river"),
        skinColor = "green",
        species = "Pond Salamander",
        age = 1,
        negative = -12,
        integer = 15L,
        number = 20.25
      )
    )

  @Test
  def invalidObject(): Unit =
    val cases = Seq(
      Salamander(colors = util.List.of()) -> "/colors: must have at least 1 items but found 0",
      Salamander(environments = util.List.of("pond")) -> "/environments: must have at least 2 items but found 1",
      Salamander(environments = util.List.of("pond", "a")) -> "/environments/1: must be at least 3 characters long",
      Salamander(skinColor = "") -> "/skinColor: must be at least 1 characters long",
      Salamander(species = "a-very-long-species-name") -> "/species: must be at most 20 characters long",
      Salamander(species = "invalidChar$") -> "/species: does not match the regex pattern ^[a-zA-Z \\-]+$",
      Salamander(age = -12) -> "/age: must have a minimum value of 0",
      Salamander(negative = 12) -> "/negative: must have an exclusive maximum value of 0",
      Salamander(integer = 1L) -> "/integer: must have a minimum value of 10",
      Salamander(integer = 120L) -> "/integer: must have a maximum value of 100",
      Salamander(number = 10.0) -> "/number: must have an exclusive minimum value of 10",
      Salamander(number = 100.6) -> "/number: must have a maximum value of 100.5"
    )
    for (salamander, message) <- cases do assertMessages[Salamander](salamander, message)

  @Test
  def objectWithInheritance(): Unit =
    for bird <- Seq[Bird](Bird.Ostrich("Bob", 10.5f), Bird.Eagle("Blob", 31.2f)) do
      assertMessages[Bird](bird)
      assertEquals(bird, mapper.readValue(mapper.writeValueAsString(bird), classOf[Bird]))

  @Test
  def invalidObjectWithInheritance(): Unit =
    val noMatch = ": must be valid to one and only one schema, but 0 are valid"
    val notAnOstrich = "/@type: must be the constant value 'ostrich-bird'"
    val notAnEagle = "/@type: must be the constant value 'eagle-bird'"
    assertMessages[Bird]("""{"@type":"unknown-bird"}""", noMatch, notAnOstrich, notAnEagle)
    assertMessages[Bird](
      Bird.Ostrich("Glob", -12f),
      noMatch,
      "/runSpeed: must have an exclusive minimum value of 0",
      notAnEagle
    )
    assertMessages[Bird](Bird.Eagle("Blob", 0.5f), noMatch, notAnOstrich, "/flySpeed: must have a minimum value of 1")

  @Test
  def objectWithReferences(): Unit =
    val alice = Possum("Alice", environment = Possum.Environment("field"))
    assertMessages[Possum](Possum("Bob", util.List.of(alice), Possum.Environment("marshland")))
    assertMessages[Possum](Possum(""), "/name: must be at least 1 characters long")
    assertMessages[Possum](
      Possum("Bob", environment = Possum.Environment("f")),
      "/environment/name: must be at least 2 characters long"
    )
    assertMessages[Possum](
      Possum("Bob", util.List.of(Possum(""))),
      "/children/0/name: must be at least 1 characters long"
    )
    assertMessages[Possum](
      Possum("Bob", util.List.of(Possum("Alice", environment = Possum.Environment("f")))),
      "/children/0/environment/name: must be at least 2 characters long"
    )

  @Test
  def objectWithChangedPath(): Unit =
    assertMessages[RWBlackbird](RWBlackbird("Clara", 1.2))
    assertMessages[RWBlackbird]("""{"name":12}""", "/name: integer found, string expected")

  private def assertMessages[T](value: Any, expected: String*)(using schemaType: ClassTag[T]): Unit =
    val messages = validator.validate(value, schemaType.runtimeClass)
    assertEquals(expected.sorted, messages.asScala.map(_.getMessage).toSeq.sorted)
