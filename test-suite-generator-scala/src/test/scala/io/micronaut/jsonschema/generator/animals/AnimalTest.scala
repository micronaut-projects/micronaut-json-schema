package io.micronaut.jsonschema.generator.animals

import org.junit.jupiter.api.Assertions.{assertEquals, assertInstanceOf}
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper

class AnimalTest:

  private val jsonMapper = JsonMapper()

  @Test
  def mapAnimal(): Unit =
    val animal = jsonMapper.readValue(
      """
      {
        "id": "0x",
        "birthdate": "2000-01-01",
        "name": "Micronaut",
        "resourceType": "Animal"
      }
      """,
      classOf[Animal]
    )
    assertEquals(classOf[Animal], animal.getClass)
    assertEquals("0x", animal.getId)
    assertEquals("2000-01-01", animal.getBirthdate)
    assertEquals("Micronaut", animal.getName)

  // tag::mapp[]
  @Test
  def mapCat(): Unit =
    val animal = jsonMapper.readValue(
      """
      {
        "id": "0x",
        "birthdate": "2000-01-01",
        "name": "Micronaut",
        "resourceType": "Cat",
        "hasMate": true
      }
      """,
      classOf[Animal]
    )
    val cat = assertInstanceOf(classOf[Cat], animal)

    assertEquals("0x", cat.getId)
    assertEquals("2000-01-01", cat.getBirthdate)
    assertEquals("Micronaut", cat.getName)
    assertEquals(true, cat.getHasMate)
    assertEquals("Cat", cat.resourceType)
  // end::mapp[]

  @Test
  def mapDog(): Unit =
    val animal = jsonMapper.readValue(
      """
      {
        "id": "0x",
        "birthdate": "2000-01-01",
        "name": "Micronaut",
        "resourceType": "Dog",
        "hasMate": true,
        "nickname": "Goodie",
        "ownerName": "Owner",
        "enemies": [
          {"id": "1x", "birthdate": "2000-01-01", "name": "Pegasus", "resourceType": "Cat"},
          {"id": "2x", "birthdate": "2000-01-01", "name": "Micro-Pego", "resourceType": "Cat"}
        ]
      }
      """,
      classOf[Animal]
    )
    val dog = assertInstanceOf(classOf[Dog], animal)

    assertEquals("0x", dog.getId)
    assertEquals("2000-01-01", dog.getBirthdate)
    assertEquals("Micronaut", dog.getName)
    assertEquals(true, dog.getHasMate)
    assertEquals("Dog", dog.resourceType)
    assertEquals("Goodie", dog.getNickname)
    assertEquals("Owner", dog.getUnknownFields.get("ownerName"))
    assertEquals(2, dog.getEnemies.size)

  @Test
  def mapFish(): Unit =
    val animal = jsonMapper.readValue(
      """
      {
        "id": "0x",
        "birthdate": "2000-01-01",
        "name": "Micronaut",
        "resourceType": "Fish",
        "ownerName": "Owner",
        "friends": [
          {"id": "1x", "birthdate": "2000-01-01", "name": "Pegasus", "resourceType": "Fish", "ownerName": "Owner"},
          {"id": "2x", "birthdate": "2000-01-01", "name": "Micro-Pego", "resourceType": "Fish", "ownerName": "Owner"}
        ]
      }
      """,
      classOf[Animal]
    )
    val fish = assertInstanceOf(classOf[Fish], animal)

    assertEquals("0x", fish.getId)
    assertEquals("2000-01-01", fish.getBirthdate)
    assertEquals("Micronaut", fish.getName)
    assertEquals("Fish", fish.resourceType)
    assertEquals("Owner", fish.getUnknownFields.get("ownerName"))
    assertEquals(2, fish.getFriends.size)

  @Test
  def mapHuman(): Unit =
    val animal = jsonMapper.readValue(
      """
      {
        "id": "N-XN",
        "birthdate": "2000-01-01",
        "name": "ABCDEFGHIJKLMNOPQRSTUVW",
        "resourceType": "Human",
        "firstName": "ABCDEFGHIJKLMNO",
        "lastName": "ABCD",
        "sport": "ABCDE"
      }
      """,
      classOf[Animal]
    )
    val human = assertInstanceOf(classOf[Human], animal)

    assertEquals("N-XN", human.getId)
    assertEquals("2000-01-01", human.getBirthdate)
    assertEquals("Human", human.resourceType)
    assertEquals("ABCDEFGHIJKLMNO", human.getFirstName)
