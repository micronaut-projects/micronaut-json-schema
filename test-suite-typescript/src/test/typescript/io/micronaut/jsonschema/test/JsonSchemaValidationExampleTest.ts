import { JsonSchemaValidator } from "java:io.micronaut.jsonschema.validation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Llama } from "./Llama";

@MicronautTest({ startApplication: false })
export class JsonSchemaValidationExampleTest {

    constructor(private readonly validator: JsonSchemaValidator) {
    }

    @Test
    validateAgainstGeneratedSchema(): void {
        const validator = this.validator;
        // tag::validate-type[]
        const messages = validator.validate(new Llama("", -1), Llama); // <1>
        for (const message of messages) {
            console.log(message.getMessage()); // <2>
            console.log(`${message.getInstanceLocation()} ${message.getKeyword()}`); // <3>
        }
        // end::validate-type[]
        Assertions.assertEquals(
            "/age: must have a minimum value of 0;/name: must be at least 1 characters long",
            Array.from(messages, message => message.getMessage()).sort().join(";"));
    }

    @Test
    validateAgainstSchema(): void {
        const validator = this.validator;
        // tag::validate-schema[]
        const schema = {
            type: "object",
            required: ["city"],
            properties: { zip: { type: "string", pattern: "^[0-9]{5}$" } }
        };
        const messages = validator.validate({ zip: "1234" }, schema); // <1>
        // end::validate-schema[]
        Assertions.assertEquals(
            "/zip: does not match the regex pattern ^[0-9]{5}$;: required property 'city' not found",
            Array.from(messages, message => message.getMessage()).sort().join(";"));
        Assertions.assertTrue(validator.validate('{"city":"Paris","zip":"75001"}', schema).isEmpty());
    }

    @Test
    relativeReferencesResolveAgainstTheBaseUri(): void {
        // the base URI of this test suite is configured without a trailing slash
        const schema = { $ref: "llama.schema.json" };
        Assertions.assertTrue(this.validator.validate(new Llama("John", 3), schema).isEmpty());
        Assertions.assertEquals(
            "/name: must be at least 1 characters long",
            Array.from(this.validator.validate(new Llama("", 3), schema), message => message.getMessage()).join(";"));
    }
}
