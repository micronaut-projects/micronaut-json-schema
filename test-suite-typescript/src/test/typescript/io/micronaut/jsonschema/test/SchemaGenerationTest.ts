import { ResourceLoader } from "java:io.micronaut.core.io";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { ParameterizedTest } from "java:org.junit.jupiter.params";
import { ValueSource } from "java:org.junit.jupiter.params.provider";
import { JsonMapper } from "java:io.micronaut.json";
import { Map as JavaMap } from "java:java.util";

@MicronautTest({ startApplication: false })
export class SchemaGenerationTest {

    constructor(private readonly resourceLoader: ResourceLoader, private readonly jsonMapper: JsonMapper) {
    }

    @ParameterizedTest
    @ValueSource({ strings: ["llama", "red-winged-blackbird"] })
    buildJsonSchema(name: string): void {
        Assertions.assertTrue(this.resourceLoader.getResource(`META-INF/schemas/${name}.schema.json`).isPresent());
    }

    @Test
    llamaSchema(): void {
        Assertions.assertEquals(
            this.read("expected-llama.schema.json"),
            this.read("META-INF/schemas/llama.schema.json"));
    }

    private read(path: string): JavaMap<any, any> {
        const stream = this.resourceLoader.getResourceAsStream(path);
        Assertions.assertTrue(stream.isPresent());
        return this.jsonMapper.readValue(stream.get(), JavaMap)!;
    }
}
