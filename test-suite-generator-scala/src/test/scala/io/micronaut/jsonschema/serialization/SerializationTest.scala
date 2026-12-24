package io.micronaut.jsonschema.serialization

import io.micronaut.jsonschema.generator.animals.{Animal, Cat, Dog}
import io.micronaut.jsonschema.generator.ref.Achievement
import io.micronaut.serde.ObjectMapper
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.{assertEquals, assertInstanceOf}
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper

@MicronautTest
class SerializationTest(objectMapper: ObjectMapper):

  private val jsonMapper = JsonMapper()

  @Test
  def testSerializeGeneratedCat(): Unit =
    // put const fields at last
    val inputData = """
      {
        "resourceType": "Cat",
        "id": "0x",
        "birthdate": "2000-01-01",
        "name": "Micronaut",
        "hasMate": true
      }
      """.replaceAll("\\s", "")
    val cat = assertInstanceOf(classOf[Cat], jsonMapper.readValue(inputData, classOf[Animal]))

    assertEquals(inputData, objectMapper.writeValueAsString(cat))

  @Test
  def testSerializeGeneratedInnerEnum(): Unit =
    val inputData = """
      {
        "Type": "award",
        "Title": "This is title",
        "Date": "2000-01-01",
        "Website": "www.website.com",
        "Summary": "Summary of something"
      }
      """
    val achievement = jsonMapper.readValue(inputData, classOf[Achievement])

    assertEquals(jsonMapper.readTree(inputData), jsonMapper.readTree(objectMapper.writeValueAsString(achievement)))

  // tag::serialization[]
  @Test
  def testSerializeGeneratedAdditionalProperty(): Unit =
    val inputData = """
      {
        "resourceType": "Dog",
        "id": "0x",
        "birthdate": "2000-01-01",
        "name": "Micronaut",
        "nickname": "Goodie",
        "enemies": [
        {
            "resourceType": "Cat",
            "id": "1x",
            "birthdate": "2000-01-01",
            "name": "Pegasus",
            "hasMate": false
        }, {
            "resourceType": "Cat",
            "id": "2x",
            "birthdate": "2000-01-01",
            "name": "Micro-Pego",
            "hasMate": false
        }],
        "hasMate": true,
        "ownerName": "Owner"
      }
      """.replaceAll("\\s", "")
    val dog = jsonMapper.readValue(inputData, classOf[Dog])

    val result = objectMapper.writeValueAsString(dog)
    assertEquals(inputData, result)
  // end::serialization[]
