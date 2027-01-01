import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";

@MicronautTest
export class ServingSchemasTest {

    @Inject
    @Client("/")
    private client!: HttpClient;

    @Test
    async getSchemas(): Promise<void> {
        const llama = await this.client.retrieve("/schemas/llama.schema.json");
        Assertions.assertTrue(llama!.includes("A llama."));

        const blackbird = await this.client.retrieve("/schemas/red-winged-blackbird.schema.json");
        Assertions.assertTrue(blackbird!.includes("A species of blackbird with red wings"));
    }
}
