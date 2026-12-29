package io.micronaut.jsonschema.test

import io.micronaut.core.io.ResourceLoader
import io.micronaut.json.JsonMapper
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.{assertEquals, assertTrue}
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@MicronautTest(startApplication = false)
class SchemaGenerationTest(resourceLoader: ResourceLoader, jsonMapper: JsonMapper):

  @ParameterizedTest
  @ValueSource(strings = Array("llama", "possum", "possum-environment", "red-winged-blackbird", "salamander"))
  def buildJsonSchema(name: String): Unit =
    assertTrue(resourceLoader.getResource(s"META-INF/schemas/$name.schema.json").isPresent)

  @Test
  def llamaSchema(): Unit =
    assertEquals(readJson("expected-llama.schema.json"), readJson("META-INF/schemas/llama.schema.json"))

  @Test
  def blackbirdSchema(): Unit =
    assertEquals(
      readJson("expected-rwblackbird.schema.json"),
      readJson("META-INF/schemas/red-winged-blackbird.schema.json")
    )

  private def readJson(resource: String): java.util.Map[?, ?] =
    val stream = resourceLoader.getResourceAsStream(resource).orElseThrow()
    try jsonMapper.readValue(stream, classOf[java.util.Map[?, ?]])
    finally stream.close()
