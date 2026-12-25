import { Animal, Cat, Dog } from "java:io.micronaut.jsonschema.generator.animals";
import { Achievement } from "java:io.micronaut.jsonschema.generator.ref";
import { ObjectMapper } from "java:io.micronaut.serde";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { JsonMapper } from "java:tools.jackson.databind.json";

@MicronautTest
export class SerializationTest {

    @Inject
    private objectMapper!: ObjectMapper;

    private readonly jsonMapper = new JsonMapper();

    @Test
    serializeGeneratedCat(): void {
        // put const fields at last
        const inputData = JSON.stringify({
            resourceType: "Cat",
            id: "0x",
            birthdate: "2000-01-01",
            name: "Micronaut",
            hasMate: true
        });
        const animal = this.jsonMapper.readValue(inputData, Animal);
        Assertions.assertInstanceOf(Cat, animal);
        const result = this.objectMapper.writeValueAsString(animal);
        Assertions.assertEquals(inputData, result);
    }

    @Test
    serializeGeneratedInnerEnum(): void {
        const inputData = JSON.stringify({
            Type: "award",
            Title: "This is title",
            Date: "2000-01-01",
            Website: "www.website.com",
            Summary: "Summary of something"
        });
        const obj = this.jsonMapper.readValue(inputData, Achievement);

        const result = this.objectMapper.writeValueAsString(obj);
        Assertions.assertEquals(inputData, result);
    }

    // tag::serialization[]
    @Test
    serializeGeneratedAdditionalProperty(): void {
        const inputData = JSON.stringify({
            resourceType: "Dog",
            id: "0x",
            birthdate: "2000-01-01",
            name: "Micronaut",
            nickname: "Goodie",
            enemies: [{
                resourceType: "Cat",
                id: "1x",
                birthdate: "2000-01-01",
                name: "Pegasus",
                hasMate: false
            }, {
                resourceType: "Cat",
                id: "2x",
                birthdate: "2000-01-01",
                name: "Micro-Pego",
                hasMate: false
            }],
            hasMate: true,
            ownerName: "Owner"
        });
        const dog = this.jsonMapper.readValue(inputData, Dog);

        const result = this.objectMapper.writeValueAsString(dog);
        Assertions.assertEquals(inputData, result);
    }
    // end::serialization[]
}
