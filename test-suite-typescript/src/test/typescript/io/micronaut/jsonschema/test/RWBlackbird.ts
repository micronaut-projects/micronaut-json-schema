import { JsonSchema } from "java:io.micronaut.jsonschema";
import { Serdeable } from "java:io.micronaut.serde.annotation";

// tag::clazz[]
/**
 * A red-winged blackbird.
 */
@JsonSchema({
    title: "RedWingedBlackbird", // <1>
    description: "A species of blackbird with red wings",
    uri: "/red-winged-blackbird" // <2>
})
@Serdeable
export class RWBlackbird {
    constructor(
        /** The name */
        readonly name: string | null = null,
        /** The wing span of the bird */
        readonly wingSpan: number | null = null
    ) {
    }
}
// end::clazz[]
