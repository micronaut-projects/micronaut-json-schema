import { ConfigurationErrors } from "java:io.micronaut.jsonschema.configuration.validator";
import { Singleton } from "java:jakarta.inject";

@Singleton
export class ConfigurationErrorsExample {

    constructor(private readonly configurationErrors: ConfigurationErrors) {
    }

    // tag::runtime-api[]
    logConfigurationErrors(): void {
        for (const error of this.configurationErrors.getCurrentErrors()) {
            console.log(error.toString());
        }
    }
    // end::runtime-api[]
}
