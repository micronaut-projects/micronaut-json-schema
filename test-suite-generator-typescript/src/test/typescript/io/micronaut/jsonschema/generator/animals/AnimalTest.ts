import { Animal, Cat, Dog, Fish, Human } from "java:io.micronaut.jsonschema.generator.animals";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { JsonMapper } from "java:tools.jackson.databind.json";

@MicronautTest({ startApplication: false })
export class AnimalTest {

    private readonly jsonMapper = new JsonMapper();

    @Test
    mapAnimal(): void {
        const animal = this.jsonMapper.readValue(`
            {
              "id": "0x",
              "birthdate": "2000-01-01",
              "name": "Micronaut",
              "resourceType": "Animal"
            }
            `, Animal);
        Assertions.assertFalse(animal instanceof Cat || animal instanceof Dog || animal instanceof Fish || animal instanceof Human);
        Assertions.assertEquals("0x", animal.getId());
        Assertions.assertEquals("2000-01-01", animal.getBirthdate());
        Assertions.assertEquals("Micronaut", animal.getName());
    }

    // tag::mapp[]
    @Test
    mapCat(): void {
        const animal = this.jsonMapper.readValue(`
            {
              "id": "0x",
              "birthdate": "2000-01-01",
              "name": "Micronaut",
              "resourceType": "Cat",
              "hasMate": true
            }
            `, Animal);
        Assertions.assertInstanceOf(Cat, animal);
        const cat = animal as Cat;

        Assertions.assertEquals("0x", cat.getId());
        Assertions.assertEquals("2000-01-01", cat.getBirthdate());
        Assertions.assertEquals("Micronaut", cat.getName());
        Assertions.assertEquals(true, cat.getHasMate());
        Assertions.assertEquals("Cat", cat.resourceType);
    }
    // end::mapp[]

    @Test
    mapDog(): void {
        const animal = this.jsonMapper.readValue(`
            {
              "id": "0x",
              "birthdate": "2000-01-01",
              "name": "Micronaut",
              "resourceType": "Dog",
              "hasMate": true,
              "nickname": "Goodie",
              "ownerName": "Owner",
              "enemies": [
              {
                  "id": "1x",
                  "birthdate": "2000-01-01",
                  "name": "Pegasus",
                  "resourceType": "Cat"
              }, {
                  "id": "2x",
                  "birthdate": "2000-01-01",
                  "name": "Micro-Pego",
                  "resourceType": "Cat"
              }]
            }
            `, Animal);
        Assertions.assertInstanceOf(Dog, animal);
        const dog = animal as Dog;

        Assertions.assertEquals("0x", dog.getId());
        Assertions.assertEquals("2000-01-01", dog.getBirthdate());
        Assertions.assertEquals("Micronaut", dog.getName());
        Assertions.assertEquals(true, dog.getHasMate());
        Assertions.assertEquals("Dog", dog.resourceType);
        Assertions.assertEquals("Goodie", dog.getNickname());
        Assertions.assertEquals("Owner", dog.getUnknownFields().getOrDefault("ownerName", ""));
        Assertions.assertEquals(2, dog.getEnemies().size());
    }

    @Test
    mapFish(): void {
        const animal = this.jsonMapper.readValue(`
            {
              "id": "0x",
              "birthdate": "2000-01-01",
              "name": "Micronaut",
              "resourceType": "Fish",
              "ownerName": "Owner",
              "friends": [
              {
                  "id": "1x",
                  "birthdate": "2000-01-01",
                  "name": "Pegasus",
                  "resourceType": "Fish",
                  "ownerName": "Owner"
              }, {
                  "id": "2x",
                  "birthdate": "2000-01-01",
                  "name": "Micro-Pego",
                  "resourceType": "Fish",
                  "ownerName": "Owner"
              }]
            }
            `, Animal);
        Assertions.assertInstanceOf(Fish, animal);
        const fish = animal as Fish;

        Assertions.assertEquals("0x", fish.getId());
        Assertions.assertEquals("2000-01-01", fish.getBirthdate());
        Assertions.assertEquals("Micronaut", fish.getName());
        Assertions.assertEquals("Fish", fish.resourceType);
        Assertions.assertEquals("Owner", fish.getUnknownFields().get("ownerName"));
        Assertions.assertEquals(2, fish.getFriends().size());
    }

    @Test
    mapHuman(): void {
        const animal = this.jsonMapper.readValue(`
            {
              "id": "N-XN",
              "birthdate": "2000-01-01",
              "name": "ABCDEFGHIJKLMNOPQRSTUVW",
              "resourceType": "Human",
              "firstName": "ABCDEFGHIJKLMNO",
              "lastName": "ABCD",
              "sport": "ABCDE"
            }
            `, Animal);
        Assertions.assertInstanceOf(Human, animal);
        const human = animal as Human;
        Assertions.assertEquals("N-XN", human.getId());
        Assertions.assertEquals("2000-01-01", human.getBirthdate());
        Assertions.assertEquals("Human", human.resourceType);
        Assertions.assertEquals("ABCDEFGHIJKLMNO", human.getFirstName());
    }
}
