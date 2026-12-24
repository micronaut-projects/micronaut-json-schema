import { JsonInclude } from "java:com.fasterxml.jackson.annotation";
import { JsonSchema } from "java:io.micronaut.jsonschema";
import { Serdeable } from "java:io.micronaut.serde.annotation";
import { NotBlank, PositiveOrZero } from "java:jakarta.validation.constraints";
import type { int } from "micronaut";

/**
 * A llama. <4>
 */
@JsonSchema // <1>
@Serdeable // <2>
export class Llama {
    constructor(
        /** The name */
        @NotBlank // <3>
        @JsonInclude(JsonInclude.Include.NON_NULL)
        readonly name: string,
        /** The age */
        @PositiveOrZero // <3>
        readonly age: int | null = null
    ) {
    }
}
