import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Test } from "java:org.junit.jupiter.api";
import { ConfigurationErrorsExample } from "./ConfigurationErrorsExample";

@MicronautTest({ startApplication: false })
export class ConfigurationErrorsExampleTest {

    constructor(private readonly example: ConfigurationErrorsExample) {
    }

    @Test
    logConfigurationErrors(): void {
        this.example.logConfigurationErrors();
    }
}
